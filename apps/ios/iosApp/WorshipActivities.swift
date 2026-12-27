import ActivityKit
import Foundation
import OSLog
import Shared

/// Keeps the cards of `WorshipActivity` in line with the settings. The shared planner owns the prayers.
@available(iOS 17.0, *)
@MainActor
enum WorshipActivities {
    /// Cards already requested. One that is missing although its time has come was dismissed by the reader.
    private static let requestedKey = "activities.requested"

    /// The first question to ActivityKit connects to its service, which takes milliseconds: asked off the main thread,
    /// before the ones that follow on it.
    static func connect() async {
        await Task.detached {
            _ = ActivityAuthorizationInfo().areActivitiesEnabled
            _ = Activity<WorshipActivity>.activities
        }.value
    }

    static func report() {
        let access: ActivityAccess = if !ActivityAuthorizationInfo().areActivitiesEnabled {
            .denied
        } else if #available(iOS 26.0, *) {
            .scheduled
        } else {
            .byHand
        }
        Reminders.shared.activities.report(access: access, tasbih: !standalone.isEmpty)
    }

    static func showTasbih(_ show: Bool) async {
        for id in standalone { await Activity<WorshipActivity>.finish(id) }
        if show, !requestTasbih(), #available(iOS 26.0, *), let last = lastScheduled {
            // iOS limits the cards of an app. The furthest prayer gives way and is scheduled again later.
            await Activity<WorshipActivity>.finish(last)
            _ = requestTasbih()
        }
        report()
    }

    private static func requestTasbih() -> Bool {
        do {
            _ = try Activity.request(
                attributes: WorshipActivity(prayer: nil, westernDigits: TasbihStore.westernDigits),
                content: WorshipActivity.content(of: PrayerTasbih(count: 0))
            )
            return true
        } catch {
            activityLog.error("Could not start the tasbih: \(error)")
            return false
        }
    }

    @available(iOS 26.0, *)
    private static var lastScheduled: String? {
        Activity<WorshipActivity>.activities
            .filter { $0.activityState == .pending }
            .max { ($0.attributes.prayer?.date ?? .distantPast) < ($1.attributes.prayer?.date ?? .distantPast) }?
            .id
    }

    private static var standalone: [String] {
        Activity<WorshipActivity>.activities.filter { $0.attributes.prayer == nil && $0.isRunning }.map(\.id)
    }

    /// Make the cards match `prayers` and return when the first of them is out of place. iOS takes new ones only
    /// while the app is in the foreground or performs a `LiveActivityIntent`; a background refresh can still end them.
    @available(iOS 26.0, *)
    static func replace(with prayers: [LivePrayer]) async -> Date? {
        let defaults = UserDefaults.standard
        guard ActivityAuthorizationInfo().areActivitiesEnabled else {
            // iOS removes the cards in this case. They are not dismissed and may come back.
            defaults.removeObject(forKey: requestedKey)
            return nil
        }
        var requested = Set(defaults.stringArray(forKey: requestedKey) ?? [])
        var shown = Set<LivePrayer>()
        for activity in Activity<WorshipActivity>.activities where activity.isRunning {
            guard let prayer = activity.attributes.prayer else { continue }
            // Never take away a tasbih the reader may be counting, or a prayer that has just begun.
            if case .tasbih(_, let last) = activity.content.state, last.addingTimeInterval(3600) > .now { continue }
            let current = prayer.date <= .now && prayer.end > .now && !prayers.isEmpty
            if prayers.contains(prayer) || current {
                shown.insert(prayer)
            } else {
                await Activity<WorshipActivity>.finish(activity.id)
                // The app took it away, not the reader: a card in the other digits may follow, even if a new
                // setting cancels this pass.
                requested.remove(prayer.key)
                defaults.set(Array(requested), forKey: requestedKey)
            }
        }

        var kept = [String]()
        for prayer in prayers {
            guard !Task.isCancelled else { return nil }
            let dismissed = requested.contains(prayer.key) && prayer.start <= .now
            guard shown.contains(prayer) || dismissed || request(prayer) else { break }
            shown.insert(prayer)
            kept.append(prayer.key)
        }
        defaults.set(kept, forKey: requestedKey)
        let cards = Activity<WorshipActivity>.activities.filter(\.isRunning).count
        activityLog.info("Cards: \(cards), prayers: \(kept.count)")
        return shown.map(\.end).min()
    }

    @available(iOS 26.0, *)
    private static func request(_ prayer: LivePrayer) -> Bool {
        let attributes = WorshipActivity(prayer: prayer, westernDigits: TasbihStore.westernDigits)
        let content = WorshipActivity.content(of: prayer)
        do {
            if prayer.start > .now {
                let alert = AlertConfiguration(
                    title: LocalizedStringResource(stringLiteral: "اقترب وقت صلاة \(prayer.name)"),
                    body: LocalizedStringResource(stringLiteral: "\(prayer.time) · \(prayer.city)"),
                    sound: .default
                )
                _ = try Activity.request(
                    attributes: attributes,
                    content: content,
                    style: .standard,
                    alertConfiguration: alert,
                    start: prayer.start
                )
            } else {
                _ = try Activity.request(attributes: attributes, content: content)
            }
            return true
        } catch {
            activityLog.info("Could not request an activity: \(error)")
            return false
        }
    }
}

@available(iOS 17.0, *)
private extension LivePrayer {
    var key: String { "\(date.timeIntervalSince1970) \(city)" }
}

private let activityLog = Logger(subsystem: "aywabayan", category: "Activities")
