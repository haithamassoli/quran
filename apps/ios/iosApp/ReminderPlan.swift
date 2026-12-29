import Foundation
import Shared

/// Keep capacity for a preview and any other pending notifications. Generate beyond the busiest day so
/// a change late in the evening, or enabling only Friday reminders, still fills the rolling window.
struct ReminderPlan: Sendable {
    static let limit = 60
    /// One card for each prayer until the same time tomorrow. iOS may take fewer: it limits the cards of an app.
    static let activityLimit = 5
    let alerts: [ReminderAlert]
    let widgetData: Data?
    let prayers: [LivePrayer]

    static func make(enabled: Bool) async -> Self {
        await Task.detached(priority: .utility) {
            let now = Int64(Date.now.timeIntervalSince1970 * 1000)
            let events = enabled ? Reminders.shared.events(nowMillis: now, days: 40, limit: Int32(limit)) : []
            let identifiers = ReminderAlert.identifiers(at: events.map { $0.atMillis })
            let alerts = zip(events, identifiers).map { event, identifier in
                ReminderAlert(
                    identifier: identifier,
                    date: Date(milliseconds: event.atMillis),
                    title: event.title,
                    body: event.body,
                    sound: event.sound,
                    delivery: ReminderDelivery(sound: event.sound, kind: event.kind, overSilent: event.overSilent),
                    link: event.link,
                    wird: event.kind == .wird
                        ? .init(day: Int(event.wirdDay), part: event.wirdPart, answers: event.answers.map(\.id)) : nil
                )
            }
            return Self(alerts: alerts, widgetData: widgetSnapshot(now: now), prayers: livePrayers(now: now))
        }.value
    }

    private static func livePrayers(now: Int64) -> [LivePrayer] {
        let live = Reminders.shared.activities.prayers(nowMillis: now, count: Int32(activityLimit))
        return live.prayers.map {
            .init(name: $0.name, time: $0.time, city: live.city, date: Date(milliseconds: $0.atMillis))
        }
    }

    // Re-use the cache across foreground transitions, sound changes and permission dialogs. Only a
    // change in the displayed day (including a different city or prayer calculation) requires a reload.
    private static func widgetSnapshot(now: Int64) -> Data? {
        guard WidgetDay.file != nil,
              let today = Reminders.shared.days(nowMillis: now, count: 1).first,
              WidgetDay.load().first != WidgetDay(day: today) else { return nil }
        let days = Reminders.shared.days(nowMillis: now, count: 40).map(WidgetDay.init)
        return try? JSONEncoder().encode(days)
    }
}

private extension Date {
    init(milliseconds: Int64) {
        self.init(timeIntervalSince1970: Double(milliseconds) / 1000)
    }
}

private extension WidgetDay {
    init(day: CoreReminderDay) {
        self.init(
            start: Date(milliseconds: day.startMillis),
            city: day.city,
            prayers: day.prayers.map { Prayer(name: $0.name, time: $0.time, date: Date(milliseconds: $0.atMillis)) },
            dhikr: day.dhikr,
            dua: day.dua,
            display: day.liveWidget ? .countdown : .timetable
        )
    }
}

extension ReminderDelivery {
    /// The delivery the reader's settings ask for. Only an adhan with a sound can ring as an alarm.
    init(sound: String, kind: CoreReminderKind, overSilent: Bool) {
        self = switch kind {
        case .adhan where overSilent && sound != "silent": .alarm
        case .dhikr where overSilent: .timeSensitive
        default: .notification
        }
    }
}
