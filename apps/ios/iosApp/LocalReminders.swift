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
        ReminderDigits.shared.attach(useWestern: TasbihStore.westernDigits) { western in
            TasbihStore.westernDigits = western.boolValue
            Self.shared.refresh()
        }
        Reminders.shared.alarms.report(access: alarmAccess)
        if #available(iOS 17.0, *) {
            WorshipActivities.report()
            WorshipActions.refill = { await Self.shared.refresh().value }
        }
        Reminders.shared.attach(host: self, json: UserDefaults.standard.string(forKey: settingsKey) ?? "")
        Reminders.shared.location.attach(finder: DeviceLocation.shared)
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

    func preview(sound: String, kind: ReminderKind, overSilent: Bool) {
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
        [.banner, .sound, .list]
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        let link = response.notification.request.content.userInfo["link"] as? String
        await MainActor.run {
            guard let link else { return Reminders.shared.open() }
            _ = AppShortcuts.shared.open(id: link)
        }
    }

    /// Serialise changes across permission dialogs, foreground and background refresh, and rapid edits.
    /// A cancelled request already handed to iOS finishes before the next pass reads the pending list.
    @discardableResult
    func refresh() -> Task<Void, Never> {
        Reminders.shared.tasbih.update(total: Int32(clamping: TasbihStore.total(from: .app)))
        update?.cancel()
        let task = Task { [update] in
            await update?.value
            guard !Task.isCancelled else { return }
            let status = await center.notificationSettings().authorizationStatus
            guard !Task.isCancelled else { return }
            let allowed = status == .authorized || status == .provisional || status == .ephemeral
            let available = UIApplication.shared.backgroundRefreshStatus == .available
            Reminders.shared.permission(allowed: allowed, background: available ? .available : .restricted)
            Reminders.shared.alarms.report(access: alarmAccess)
            let enabled = allowed && Reminders.shared.enabled
            let plan = await ReminderPlan.make(enabled: enabled)
            guard !Task.isCancelled else { return }
            if let data = plan.widgetData, let file = WidgetDay.file {
                do {
                    try data.write(to: file, options: .atomic)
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
        let task = refresh()
        await withTaskCancellationHandler {
            await task.value
        } onCancel: {
            task.cancel()
        }
    }

    private func schedule(_ alerts: [ReminderAlert], expiry: Date?) async {
        let pending = await center.pendingNotificationRequests()
        guard !Task.isCancelled else { return }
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

private let reminderLog = Logger(subsystem: "aywabayan", category: "Reminders")
