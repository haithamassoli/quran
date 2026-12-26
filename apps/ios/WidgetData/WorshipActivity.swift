import ActivityKit
import AppIntents
import Foundation

/// One card on the Lock Screen and in the Dynamic Island. It counts down to a prayer and, once the reader asks for
/// it, becomes the tasbih said after that prayer. Changing the card in place needs no second activity, and iOS
/// limits how many an app may have, scheduled ones included.
@available(iOS 17.0, *)
struct WorshipActivity: ActivityAttributes {
    enum ContentState: Codable, Hashable {
        case prayer
        /// `last` is the time of the last tap. A count the reader has left must not stand in the way of a prayer.
        case tasbih(count: Int, last: Date)
    }

    /// Nil when the reader started the tasbih in the app.
    let prayer: LivePrayer?
    /// The digits of the times above, so that a countdown beside them looks the same.
    let westernDigits: Bool

    /// A score is the time at which the card became relevant. The newest one takes the Dynamic Island: a tasbih
    /// in use goes before a running countdown, and the next countdown before a card that was left behind.
    static func content(of prayer: LivePrayer) -> ActivityContent<ContentState> {
        // The card turns from the countdown to the prayer itself when it becomes stale.
        .init(state: .prayer, staleDate: prayer.date, relevanceScore: prayer.start.timeIntervalSince1970)
    }

    static func content(of tasbih: PrayerTasbih) -> ActivityContent<ContentState> {
        let now = Date.now
        return .init(
            state: .tasbih(count: tasbih.count, last: now),
            staleDate: nil,
            relevanceScore: now.timeIntervalSince1970
        )
    }
}

/// A prayer with the labels the shared planner wrote for it.
struct LivePrayer: Codable, Hashable {
    let name: String
    let time: String
    let city: String
    let date: Date

    /// When the card appears.
    var start: Date { date.addingTimeInterval(-30 * 60) }
    /// When a card the reader left alone is out of place.
    var end: Date { date.addingTimeInterval(45 * 60) }
}

/// سبحان الله، الحمد لله and الله أكبر 33 times each, and the phrase that completes the hundred
/// (Sahih Muslim 597).
struct PrayerTasbih {
    static let round = 33
    static let goal = 100
    private static let phrases = ["سبحان الله", "الحمد لله", "الله أكبر"]

    let count: Int

    var isComplete: Bool { count >= Self.goal }
    /// The index of the current phrase. 3 is the completion of the hundred.
    var step: Int { min(count / Self.round, Self.phrases.count) }
    /// How often the current phrase was said.
    var said: Int { count - step * Self.round }
    var phrase: String {
        guard step == Self.phrases.count else { return Self.phrases[step] }
        return "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير"
    }

    func progress(of round: Int) -> Double {
        min(1, max(0, Double(count - round * Self.round) / Double(Self.round)))
    }
}

/// The system performs both intents in the app's process, launching it in the background if needed: only the app can
/// update its activities.
@available(iOS 17.0, *)
struct CountTasbih: LiveActivityIntent {
    static var title: LocalizedStringResource { "إضافة تسبيحة" }
    static var isDiscoverable: Bool { false }

    @Parameter(title: "النشاط")
    var activity: String

    init() {}

    init(activity: String) {
        self.activity = activity
    }

    @MainActor
    func perform() async throws -> some IntentResult {
        await WorshipActions.count(activity)
        return .result()
    }
}

@available(iOS 17.0, *)
struct FinishWorship: LiveActivityIntent {
    static var title: LocalizedStringResource { "إنهاء" }
    static var isDiscoverable: Bool { false }

    @Parameter(title: "النشاط")
    var activity: String

    init() {}

    init(activity: String) {
        self.activity = activity
    }

    @MainActor
    func perform() async throws -> some IntentResult {
        await WorshipActions.finish(activity)
        return .result()
    }
}

@available(iOS 17.0, *)
@MainActor
enum WorshipActions {
    /// Set by the app. An intent may schedule activities from the background and the app itself may not, so using a
    /// card is also the moment to plan the next ones.
    static var refill: (() async -> Void)?

    /// A quick second tap arrives while the first update is still on its way and would read the old count.
    private static var latest = [String: Int]()
    /// Updates of quick taps follow each other, so that the highest count is the one that stays.
    private static var update: Task<Void, Never>?

    static func count(_ id: String) async {
        guard let state = Activity<WorshipActivity>.running(id)?.content.state else { return }
        guard case .tasbih(let shown, _) = state else {
            latest[id] = 0
            await Activity<WorshipActivity>.show(PrayerTasbih(count: 0), in: id)
            await refill?()
            return
        }
        let tasbih = PrayerTasbih(count: max(shown, latest[id] ?? 0) + 1)
        guard tasbih.count <= PrayerTasbih.goal else { return }
        latest[id] = tasbih.count
        let task = Task { [update] in
            await update?.value
            // A later tap is already waiting with a higher count.
            guard latest[id] == tasbih.count else { return }
            await Activity<WorshipActivity>.show(tasbih, in: id)
        }
        update = task
        await task.value
        if tasbih.isComplete {
            latest[id] = nil
            await refill?()
        }
    }

    static func finish(_ id: String) async {
        latest[id] = nil
        await Activity<WorshipActivity>.finish(id)
        await refill?()
    }
}

/// An activity cannot cross actors, so each call looks it up again.
@available(iOS 17.0, *)
nonisolated extension Activity<WorshipActivity> {
    var isRunning: Bool { activityState != .ended && activityState != .dismissed }

    static func running(_ id: String) -> Activity<WorshipActivity>? {
        activities.first { $0.id == id && $0.isRunning }
    }

    static func show(_ tasbih: PrayerTasbih, in id: String) async {
        guard let activity = running(id) else { return }
        let content = WorshipActivity.content(of: tasbih)
        if tasbih.isComplete {
            await activity.end(content, dismissalPolicy: .after(.now.addingTimeInterval(20)))
        } else {
            await activity.update(content)
        }
    }

    static func finish(_ id: String) async {
        await running(id)?.end(nil, dismissalPolicy: .immediate)
    }
}
