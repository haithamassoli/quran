import AlarmKit
import CryptoKit
import OSLog
import Shared
import SwiftUI

/// The adhan as a system alarm. Silent mode mutes every ordinary notification; an alarm is the one thing an app can
/// schedule that it lets through. Nothing else becomes an alarm, as iOS repeats its sound until it is stopped by hand.
@available(iOS 26.0, *)
@MainActor
enum AdhanAlarms {
    private static let previewID = ReminderAlert.alarmID("reminders.preview")

    /// The system draws the alert, where the accent colour of the app is unknown and turns blue. The green of the app
    /// icon, lighter so it can be read on the black of the Dynamic Island.
    private static let tint = Color(red: 0.2, green: 0.66, blue: 0.46)

    static var access: AlarmAccess { access(in: AlarmManager.shared.authorizationState) }

    /// [access], asked off the main thread: the first question connects to the service, which takes milliseconds.
    static func askAccess() async -> AlarmAccess {
        await access(in: Task.detached { AlarmManager.shared.authorizationState }.value)
    }

    private static func access(in state: AlarmManager.AuthorizationState) -> AlarmAccess {
        switch state {
        case .authorized: .allowed
        case .denied: .denied
        default: .notAsked
        }
    }

    static func requestAccess() async -> AlarmAccess {
        do {
            _ = try await AlarmManager.shared.requestAuthorization()
        } catch {
            alarmLog.error("Could not request alarm authorization: \(error)")
        }
        return access
    }

    /// Make the system's alarms match `alerts` and return the identifiers that will ring. The caller delivers the
    /// rest as notifications: iOS limits the number of alarms, and the reader can withdraw the permission.
    static func replace(with alerts: [ReminderAlert]) async -> Set<String> {
        // Scheduling without an answer would bring up the system dialog, perhaps during a background refresh.
        let wanted = access == .allowed ? alerts : []
        let ids = Set(wanted.map(\.alarmID))
        let current: [Alarm]
        do {
            current = try AlarmManager.shared.alarms
        } catch {
            alarmLog.error("Could not read the alarms: \(error)")
            return []
        }
        for alarm in current where alarm.id != previewID && !ids.contains(alarm.id) {
            // Opening the app while the adhan plays must not cut it short. Its event is no longer upcoming.
            if alarm.state == .alerting, !ids.isEmpty { continue }
            cancel(alarm.id)
        }

        let scheduled = Set(current.map(\.id))
        var ringing = Set<String>()
        for alert in wanted {
            guard !Task.isCancelled else { break }
            if scheduled.contains(alert.alarmID) {
                ringing.insert(alert.identifier)
            } else if alert.date > .now,
                      await schedule(alert.alarmID, at: alert.date, title: alert.body, sound: alert.sound) {
                ringing.insert(alert.identifier)
            }
        }
        #if DEBUG
        let count = (try? AlarmManager.shared.alarms.count) ?? -1
        alarmLog.notice("Adhan alarms: \(count, privacy: .public), wanted: \(wanted.count, privacy: .public)")
        #endif
        return ringing
    }

    /// Returns false when the caller has to show an ordinary notification instead.
    static func preview(title: String, sound: String) async -> Bool {
        guard access == .allowed else { return false }
        if let alarms = try? AlarmManager.shared.alarms, alarms.contains(where: { $0.id == previewID }) {
            cancel(previewID)
        }
        // A fixed alarm needs an instant that is still ahead when the system receives it.
        return await schedule(previewID, at: Date(timeIntervalSinceNow: 2), title: title, sound: sound)
    }

    private static func cancel(_ id: Alarm.ID) {
        do {
            try AlarmManager.shared.cancel(id: id)
        } catch {
            alarmLog.error("Could not cancel an alarm: \(error)")
        }
    }

    private static func schedule(_ id: Alarm.ID, at date: Date, title: String, sound: String) async -> Bool {
        let title = LocalizedStringResource(stringLiteral: title)
        let alert: AlarmPresentation.Alert
        if #available(iOS 26.1, *) {
            // The system supplies its own stop button, in the language of the phone.
            alert = .init(title: title)
        } else {
            let stop = AlarmButton(text: "إيقاف", textColor: .white, systemImageName: "stop.fill")
            alert = .init(title: title, stopButton: stop)
        }
        let attributes = AlarmAttributes<AdhanMetadata>(presentation: .init(alert: alert), tintColor: tint)
        let configuration = AlarmManager.AlarmConfiguration.alarm(
            schedule: .fixed(date),
            attributes: attributes,
            sound: sound == "default" ? .default : .named(ReminderAlert.file(sound))
        )
        do {
            _ = try await AlarmManager.shared.schedule(id: id, configuration: configuration)
            return true
        } catch {
            alarmLog.error("Could not schedule an alarm: \(error)")
            return false
        }
    }
}

/// AlarmKit requires a metadata type even when the alarm carries none.
@available(iOS 26.0, *)
nonisolated private struct AdhanMetadata: AlarmMetadata {}

extension ReminderAlert {
    /// AlarmKit reports only the id of a pending alarm. Derive it from all that is heard and seen, so an unchanged
    /// adhan keeps its alarm across refreshes and a new sound or city replaces it.
    var alarmID: UUID { Self.alarmID([identifier, body, sound].joined(separator: "\n")) }

    static func alarmID(_ key: String) -> UUID {
        let bytes = Array(SHA256.hash(data: Data(key.utf8)))
        return bytes.withUnsafeBytes { UUID(uuid: $0.loadUnaligned(as: uuid_t.self)) }
    }
}

private let alarmLog = Logger(subsystem: "aywabayan", category: "Alarms")
