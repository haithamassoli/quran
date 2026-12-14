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

    func start() {
        center.delegate = self
        ReminderDigits.shared.attach(useWestern: TasbihStore.westernDigits) { western in
            TasbihStore.westernDigits = western.boolValue
            Self.shared.refresh()
        }
        Reminders.shared.alarms.report(access: .unsupported)
        Reminders.shared.attach(host: self, json: UserDefaults.standard.string(forKey: settingsKey) ?? "")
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

    func requestAlarmAccess() {
        // Every reminder is an ordinary notification here, and silent mode mutes those.
    }

    func incrementTasbih() {
        TasbihStore.increment(from: .app)
        let count = TasbihStore.total(from: .app)
        Reminders.shared.tasbih.update(total: Int32(clamping: count))
        WidgetCenter.shared.reloadTimelines(ofKind: TasbihStore.kind)
    }

    func preview(sound: String, kind _: ReminderKind, overSilent _: Bool) {
        let content = ReminderAlert.content(title: "آي وبيان", body: "تجربة الإشعار", sound: sound)
        let request = UNNotificationRequest(identifier: "reminders.preview", content: content, trigger: nil)
        center.add(request) { error in
            if let error { reminderLog.error("Could not preview notification: \(error)") }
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
        await MainActor.run { Reminders.shared.open() }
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
            await schedule(plan.alerts)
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

    private func schedule(_ alerts: [ReminderAlert]) async {
        let pending = await center.pendingNotificationRequests()
        guard !Task.isCancelled else { return }
        let own = pending.filter { $0.identifier.hasPrefix(ReminderAlert.prefix) }
        let upcoming = alerts.prefix(max(0, ReminderPlan.limit - (pending.count - own.count)))
        let identifiers = Set(upcoming.map(\.identifier))
        let stale = own.map(\.identifier).filter { !identifiers.contains($0) }
        if !stale.isEmpty { center.removePendingNotificationRequests(withIdentifiers: stale) }

        await requestRefill(last: upcoming.last?.date)
        for alert in upcoming {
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
    private func requestRefill(last: Date?) async {
        guard let last else {
            BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: Self.refreshID)
            return
        }
        let request = BGAppRefreshTaskRequest(identifier: Self.refreshID)
        request.earliestBeginDate = Date(timeIntervalSinceNow: max(6 * 3600, last.timeIntervalSinceNow / 2))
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
