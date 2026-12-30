import BackgroundTasks
import OSLog
import Shared
import UIKit
import UserNotifications
import WidgetKit

/// The host owns authorization and delivery. The shared planner owns the selected city's dates, text and sounds.
@MainActor
final class LocalReminders: NSObject, @preconcurrency ReminderHost, UNUserNotificationCenterDelegate {
    static let shared = LocalReminders()
    static let refreshID = (Bundle.main.bundleIdentifier ?? "") + ".reminders"

    private let settingsKey = "reminders.settings"
    private let center = UNUserNotificationCenter.current()
    private var update: Task<Void, Never>?
    private var requesting = false
    private var requestingAlarms = false

    func start() {
        center.delegate = self
        if #available(iOS 26.0, *) {
            // Until the first pass has the system's answer. A switch turned on before that asks for the access itself.
            Reminders.shared.alarms.report(access: .notAsked)
        } else {
            Reminders.shared.alarms.report(access: .unsupported)
        }
        if #available(iOS 17.0, *) {
            WorshipActions.refill = { await Self.shared.refresh().value }
        }
        Reminders.shared.attach(host: self, json: UserDefaults.standard.string(forKey: settingsKey) ?? "")
        Reminders.shared.location.attach(finder: DeviceLocation.shared)
        Task { await registerWirdAnswers() }
    }

    /// The buttons of the reminder of «وردي», for every list of answers one of its notifications offers: the reminder
    /// with and without «قرأت من مصحفي» (`PortionAlerts`), and the replies after reading and after a pause.
    private func registerWirdAnswers() async {
        let wird = WirdAccess.shared.center()
        let answers: [CoreWirdAnswer] = [.read, .pause, .week, .undo]
        var titles = [String: String]()
        for answer in answers {
            do {
                titles[answer.id] = try await wird.label(answer: answer)
            } catch {
                reminderLog.error("Could not read the label of an answer: \(error)")
            }
        }
        let offers: [[CoreWirdAnswer]] = [[.read, .pause], [.pause], [.undo], [.week, .undo]]
        center.setNotificationCategories(WirdActions.categories(offers.map { $0.map(\.id) }, titles: titles))
    }

    func save(json: String) {
        UserDefaults.standard.set(json, forKey: settingsKey)
        refresh()
    }

    func requestPermission() {
        guard !requesting else { return }
        requesting = true
        Task {
            defer { requesting = false }
            let status = await center.notificationSettings().authorizationStatus
            if status == .notDetermined {
                do {
                    _ = try await center.requestAuthorization(options: [.alert, .sound])
                } catch {
                    reminderLog.error("Could not request notification authorization: \(error)")
                }
            } else if let url = URL(string: UIApplication.openNotificationSettingsURLString) {
                await UIApplication.shared.open(url)
            }
            refresh()
        }
    }

    func openBackgroundSettings() {
        if let url = URL(string: UIApplication.openSettingsURLString) {
            UIApplication.shared.open(url)
        }
    }

    func requestExactAlarms() {
        // Exact alarm access is Android-only.
    }

    private var alarmAccess: AlarmAccess {
        if #available(iOS 26.0, *) { AdhanAlarms.access } else { .unsupported }
    }

    func requestAlarmAccess() {
        guard #available(iOS 26.0, *), !requestingAlarms else { return }
        // iOS asks once. After a refusal only Settings can allow alarms; the next refresh reports the outcome.
        guard alarmAccess != .denied else { return openBackgroundSettings() }
        requestingAlarms = true
        Task {
            defer { requestingAlarms = false }
            let access = await AdhanAlarms.requestAccess()
            Reminders.shared.alarms.report(access: access)
        }
    }

    func incrementTasbih() {
        TasbihStore.increment(from: .app)
        let count = TasbihStore.total(from: .app)
        Reminders.shared.tasbih.update(total: Int32(clamping: count))
        WidgetCenter.shared.reloadTimelines(ofKind: TasbihStore.kind)
    }

    func showTasbih(visible: Bool) {
        guard #available(iOS 17.0, *) else { return }
        Task { await WorshipActivities.showTasbih(visible) }
    }

    func preview(sound: String, kind: CoreReminderKind, overSilent: Bool) {
        let body = "تجربة الإشعار"
        let delivery = ReminderDelivery(sound: sound, kind: kind, overSilent: overSilent)
        Task {
            if #available(iOS 26.0, *), delivery == .alarm,
               await AdhanAlarms.preview(title: body, sound: sound) { return }
            let content = ReminderAlert.content(title: "آي وبيان", body: body, sound: sound, delivery: delivery)
            let request = UNNotificationRequest(identifier: "reminders.preview", content: content, trigger: nil)
            do {
                try await center.add(request)
            } catch {
                reminderLog.error("Could not preview notification: \(error)")
            }
        }
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        // An answered reminder of the wird takes the place of the one answered, without a banner or a sound.
        WirdActions.isQuiet(notification.request.content.userInfo) ? [.list] : [.banner, .sound, .list]
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        let request = response.notification.request
        let info = request.content.userInfo
        let link = info["link"] as? String
        let action = response.actionIdentifier
        if let mark = WirdActions.mark(of: request.content), action != UNNotificationDefaultActionIdentifier,
           action != UNNotificationDismissActionIdentifier {
            return await answerWird(action, to: mark, replacing: request.identifier, link: link)
        }
        await MainActor.run {
            guard let link else { return Reminders.shared.open() }
            _ = AppShortcuts.shared.open(id: link)
        }
    }

    /// A button of a notification of «وردي», maybe in a process the system started for it alone. Everything is awaited:
    /// the system may end the process once this returns.
    private func answerWird(
        _ id: String,
        to mark: WirdActions.Mark,
        replacing identifier: String,
        link: String?
    ) async {
        AppStart.run()
        do {
            let reply = try await WirdAccess.shared.center().answer(
                id: id, day: Int32(mark.day), undo: mark.undo, part: mark.part
            )
            if let reply {
                let content = WirdActions.reply(title: reply.title, body: reply.body, .init(
                    day: Int(reply.day), part: mark.part, answers: reply.answers.map(\.id), undo: reply.undo
                ))
                // A tap on the reply opens «وردي» as one on the reminder did.
                if let link { content.userInfo["link"] = link }
                // The same identifier: the reply takes the place of the notification it answers.
                try await center.add(UNNotificationRequest(identifier: identifier, content: content, trigger: nil))
            } else {
                center.removeDeliveredNotifications(withIdentifiers: [identifier])
            }
        } catch {
            reminderLog.error("Could not answer the reminder of the wird: \(error)")
        }
        // The answer saved the settings, which plans the reminders again (`save`).
        await settled()
    }

    /// Serialise changes across permission dialogs, foreground and background refresh, and rapid edits.
    /// A cancelled request already handed to iOS finishes before the next pass reads the pending list.
    @discardableResult
    func refresh() -> Task<Void, Never> {
        Reminders.shared.tasbih.update(total: Int32(clamping: TasbihStore.total(from: .app)))
        update?.cancel()
        let task = Task { [update] in
            // Before anything can end this pass early.
            await reportAccess()
            await update?.value
            guard !Task.isCancelled else { return }
            let status = await center.notificationSettings().authorizationStatus
            guard !Task.isCancelled else { return }
            let allowed = status == .authorized || status == .provisional || status == .ephemeral
            let available = UIApplication.shared.backgroundRefreshStatus == .available
            Reminders.shared.permission(allowed: allowed, background: available ? .available : .restricted)
            // Settling may save the settings, which starts the next pass and cancels this one.
            await settleWird()
            guard !Task.isCancelled else { return }
            let enabled = allowed && Reminders.shared.enabled
            let plan = await ReminderPlan.make(enabled: enabled)
            guard !Task.isCancelled else { return }
            if let data = plan.widgetData {
                do {
                    try AppGroup.save(data, to: WidgetDay.file)
                    WidgetCenter.shared.reloadAllTimelines()
                } catch {
                    reminderLog.error("Could not update widget schedule: \(error)")
                }
            }
            var expiry: Date?
            if #available(iOS 26.0, *) { expiry = await WorshipActivities.replace(with: plan.prayers) }
            if #available(iOS 17.0, *) { WorshipActivities.report() }
            guard !Task.isCancelled else { return }
            await schedule(plan.alerts, expiry: expiry)
        }
        update = task
        return task
    }

    func refreshInBackground() async {
        refresh()
        await withTaskCancellationHandler {
            await settled()
        } onCancel: {
            Task { @MainActor in Self.shared.update?.cancel() }
        }
    }

    /// Waits for the pass under way and for those it started, as one that saved the settings does.
    func settled() async {
        while let task = update {
            await task.value
            if task == update { return }
        }
    }

    private func schedule(_ alerts: [ReminderAlert], expiry: Date?) async {
        let pending = await center.pendingNotificationRequests()
        guard !Task.isCancelled else { return }
        let today = Int32(LocalDay.number(of: .now))
        DroppedReminders.settle(plan: Reminders.shared.plannedApartFrom(day: today), planned: alerts.compactMap(\.wird))
        let own = pending.filter { $0.identifier.hasPrefix(ReminderAlert.prefix) }
        let upcoming = alerts.prefix(ReminderAlert.room(within: ReminderPlan.limit, pending: pending.map(\.identifier)))
        // Settle the alarms first. An adhan that rings gets no notification, and one that cannot ring keeps its own.
        // Drop the replaced notifications even if this pass was cancelled meanwhile, so no adhan arrives twice.
        var ringing = Set<String>()
        if #available(iOS 26.0, *) {
            ringing = await AdhanAlarms.replace(with: upcoming.filter { $0.delivery == .alarm })
        }
        let notified = upcoming.filter { !ringing.contains($0.identifier) }
        let identifiers = Set(notified.map(\.identifier))
        let stale = own.map(\.identifier).filter { !identifiers.contains($0) }
        if !stale.isEmpty { center.removePendingNotificationRequests(withIdentifiers: stale) }

        await requestRefill(last: upcoming.last?.date, expiry: expiry)
        for alert in notified {
            guard !Task.isCancelled else { return }
            guard alert.date > .now, !own.contains(where: alert.matches) else { continue }
            do {
                try await center.add(alert.request)
            } catch {
                reminderLog.error("Could not schedule a reminder: \(error)")
            }
        }
        #if DEBUG
        let count = await center.pendingNotificationRequests().filter { $0.identifier.hasPrefix(ReminderAlert.prefix) }
        reminderLog.notice("Pending scheduled reminders: \(count.count, privacy: .public)")
        #endif
    }

    // A refresh is best effort. If iOS declines it, the next foreground transition replenishes the queue.
    // The same refresh removes the card of a prayer that is over.
    private func requestRefill(last: Date?, expiry: Date?) async {
        let refill = last.map { Date(timeIntervalSinceNow: max(6 * 3600, $0.timeIntervalSinceNow / 2)) }
        guard let next = [refill, expiry].compactMap(\.self).min() else {
            BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: Self.refreshID)
            return
        }
        let request = BGAppRefreshTaskRequest(identifier: Self.refreshID)
        request.earliestBeginDate = next
        do {
            if #available(iOS 27.0, *) {
                try await BGTaskScheduler.shared.submitTaskRequest(request)
            } else {
                try BGTaskScheduler.shared.submit(request)
            }
        } catch {
            reminderLog.info("Background refresh unavailable: \(error)")
        }
    }
}

private extension LocalReminders {
    /// Takes in what the widget of «وردي» counted, so that a wird completed there does not ring.
    func settleWird() async {
        do {
            try await WirdAccess.shared.center().settle()
        } catch {
            reminderLog.error("Could not take in the taps of the wird's widget: \(error)")
        }
    }

    /// What the settings show of the alarms and the cards. The first pass runs while the first page is drawn, so the
    /// services are reached off the main thread.
    func reportAccess() async {
        if #available(iOS 26.0, *) {
            let access = await AdhanAlarms.askAccess()
            // The pass that replaced this one brings a newer answer.
            guard !Task.isCancelled else { return }
            Reminders.shared.alarms.report(access: access)
        }
        if #available(iOS 17.0, *) {
            await WorshipActivities.connect()
            guard !Task.isCancelled else { return }
            WorshipActivities.report()
        }
    }
}

private let reminderLog = Logger(subsystem: "aywabayan", category: "Reminders")
