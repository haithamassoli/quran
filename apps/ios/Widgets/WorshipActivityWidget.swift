import ActivityKit
import AppIntents
import SwiftUI
import WidgetKit

@available(iOSApplicationExtension 17.0, *)
struct WorshipActivityWidget: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: WorshipActivity.self) { context in
            LockScreenCard(scene: WorshipScene(context))
                .padding(16)
                .arabicReminder(westernDigits: context.attributes.westernDigits)
                .widgetURL(ReminderRoute.url)
        } dynamicIsland: { context in
            let scene = WorshipScene(context)
            let western = context.attributes.westernDigits
            return DynamicIsland {
                DynamicIslandExpandedRegion(.bottom) {
                    LockScreenCard(scene: scene)
                        .padding(.horizontal, 8)
                        .arabicReminder(westernDigits: western)
                }
            } compactLeading: {
                // On both sides: the phone may place the two ends of the island for another direction than ours.
                SceneIcon(scene: scene).arabicReminder(westernDigits: western).padding(.horizontal, 5)
            } compactTrailing: {
                CompactStatus(scene: scene).arabicReminder(westernDigits: western).padding(.horizontal, 5)
            } minimal: {
                MinimalStatus(scene: scene).arabicReminder(westernDigits: western)
            }
            .widgetURL(ReminderRoute.url)
            .keylineTint(.worship)
        }
    }
}

/// What the card shows now. No one updates a countdown that reaches its end while the app is suspended, but the
/// system draws the card again at its stale date, which is the time of the prayer.
@available(iOSApplicationExtension 17.0, *)
private struct WorshipScene {
    enum Stage {
        case before(LivePrayer)
        case now(LivePrayer)
        case tasbih(PrayerTasbih)
    }

    let activity: String
    let stage: Stage

    init(_ context: ActivityViewContext<WorshipActivity>) {
        activity = context.activityID
        stage = switch (context.state, context.attributes.prayer) {
        case (.tasbih(let count, _), _): .tasbih(PrayerTasbih(count: count))
        case (.prayer, let prayer?) where context.isStale: .now(prayer)
        case (.prayer, let prayer?): .before(prayer)
        case (.prayer, nil): .tasbih(PrayerTasbih(count: 0))
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct LockScreenCard: View {
    let scene: WorshipScene

    var body: some View {
        switch scene.stage {
        case .before(let prayer): CountdownCard(prayer: prayer)
        case .now(let prayer): PrayerNowCard(prayer: prayer, activity: scene.activity)
        case .tasbih(let tasbih): TasbihActivityCard(tasbih: tasbih, activity: scene.activity)
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct CountdownCard: View {
    let prayer: LivePrayer

    var body: some View {
        VStack(spacing: 10) {
            HStack(alignment: .lastTextBaseline) {
                PrayerTitle(prayer: prayer, caption: "الصلاة القادمة")
                Spacer(minLength: 12)
                Countdown(prayer: prayer)
                    .font(.system(.largeTitle, design: .rounded).weight(.semibold))
                    .multilineTextAlignment(.trailing)
                    .worshipTint()
            }
            // The system draws a running bar itself, in the direction of the phone's language. `scaleEffect` and the
            // layout direction do not reach it.
            ProgressView(timerInterval: prayer.start...prayer.date, countsDown: false) {
                EmptyView()
            } currentValueLabel: {
                EmptyView()
            }
            .worshipTint()
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct PrayerNowCard: View {
    let prayer: LivePrayer
    let activity: String

    var body: some View {
        VStack(spacing: 12) {
            HStack {
                PrayerTitle(prayer: prayer, caption: "دخل وقت الصلاة")
                Spacer(minLength: 12)
                Image(systemName: "moon.stars.fill").font(.title).worshipTint().accessibilityHidden(true)
            }
            HStack(spacing: 10) {
                Button(intent: CountTasbih(activity: activity)) {
                    Label("تسبيح بعد الصلاة", systemImage: "circle.hexagonpath").actionLabel()
                }
                .buttonStyle(WorshipButton(prominent: true))
                Button(intent: FinishWorship(activity: activity)) {
                    Text("تمّ").actionLabel()
                }
                .buttonStyle(WorshipButton(prominent: false))
                .frame(width: 84)
            }
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct PrayerTitle: View {
    let prayer: LivePrayer
    let caption: String

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            // The mark sets the direction of the line: on a phone in English it would start with the city.
            Text(verbatim: "\u{200F}\(caption) · \(prayer.city)")
                .font(.subheadline.weight(.medium))
                .foregroundStyle(.secondary)
            HStack(spacing: 8) {
                Text(prayer.name)
                Text(prayer.time)
            }
            .font(.title2.bold())
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .accessibilityElement(children: .combine)
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct TasbihActivityCard: View {
    let tasbih: PrayerTasbih
    let activity: String

    var body: some View {
        VStack(spacing: 10) {
            HStack(spacing: 12) {
                Text(tasbih.isComplete ? "تقبّل الله منك" : tasbih.phrase)
                    .font(tasbih.step < 3 || tasbih.isComplete ? .title2.bold() : .headline)
                    .lineLimit(2)
                    .minimumScaleFactor(0.7)
                Spacer(minLength: 0)
                if tasbih.step < 3 {
                    Text("\(tasbih.said) من \(PrayerTasbih.round)")
                        .font(.title3.weight(.semibold).monospacedDigit())
                        .contentTransition(.numericText())
                        .worshipTint()
                }
            }
            HStack(spacing: 6) {
                ForEach(0..<3, id: \.self) { round in
                    ProgressView(value: tasbih.progress(of: round)).worshipTint()
                }
            }
            .accessibilityHidden(true)
            if !tasbih.isComplete {
                HStack(spacing: 10) {
                    Button(intent: CountTasbih(activity: activity)) {
                        Image(systemName: tasbih.step < 3 ? "plus" : "checkmark").actionLabel()
                    }
                    .buttonStyle(WorshipButton(prominent: true))
                    .accessibilityLabel(tasbih.step < 3 ? "إضافة تسبيحة" : "إتمام المئة")
                    Button(intent: FinishWorship(activity: activity)) {
                        Text("إنهاء").actionLabel()
                    }
                    .buttonStyle(WorshipButton(prominent: false))
                    .frame(width: 84)
                }
            }
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct SceneIcon: View {
    let scene: WorshipScene

    var body: some View {
        Group {
            if case .tasbih = scene.stage {
                Image(systemName: "circle.hexagonpath")
            } else {
                Image(systemName: "moon.stars.fill")
            }
        }
        .foregroundStyle(.worship)
        .accessibilityLabel(label)
    }

    private var label: String {
        switch scene.stage {
        case .before(let prayer): "الصلاة القادمة \(prayer.name)"
        case .now(let prayer): "دخل وقت صلاة \(prayer.name)"
        case .tasbih: "تسبيح"
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct CompactStatus: View {
    let scene: WorshipScene

    var body: some View {
        switch scene.stage {
        case .before(let prayer):
            // A timer takes all the width it is offered.
            Countdown(prayer: prayer).frame(maxWidth: 46).foregroundStyle(.worship)
        case .now(let prayer):
            Text(prayer.name).font(.subheadline.weight(.semibold)).foregroundStyle(.worship)
        case .tasbih(let tasbih):
            Text("\(tasbih.count)").font(.subheadline.weight(.semibold)).foregroundStyle(.worship)
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct MinimalStatus: View {
    let scene: WorshipScene

    var body: some View {
        switch scene.stage {
        case .before(let prayer):
            ProgressView(timerInterval: prayer.start...prayer.date, countsDown: false) {
                EmptyView()
            } currentValueLabel: {
                SceneIcon(scene: scene)
            }
            .progressViewStyle(.circular)
            .tint(.worship)
        case .now:
            SceneIcon(scene: scene)
        case .tasbih(let tasbih):
            Text("\(tasbih.count)")
                .font(.caption.bold())
                .minimumScaleFactor(0.6)
                .foregroundStyle(.worship)
                .accessibilityLabel("تسبيح \(tasbih.count)")
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct Countdown: View {
    let prayer: LivePrayer

    var body: some View {
        Text(timerInterval: prayer.start...prayer.date, countsDown: true)
            .monospacedDigit()
            .lineLimit(1)
    }
}

private struct WorshipButton: ButtonStyle {
    let prominent: Bool

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(prominent ? AnyShapeStyle(.white) : AnyShapeStyle(.primary))
            .background(
                prominent ? AnyShapeStyle(Color.worshipFill) : AnyShapeStyle(.primary.opacity(0.12)),
                in: Capsule()
            )
            .opacity(configuration.isPressed ? 0.6 : 1)
    }
}

/// The green of the app icon: lighter on the black of the Dynamic Island and darker under white text.
private extension ShapeStyle where Self == Color {
    static var worship: Color { Color(red: 0.2, green: 0.66, blue: 0.46) }
    static var worshipFill: Color { Color(red: 0.08, green: 0.44, blue: 0.3) }
}

/// The Lock Screen card follows the appearance of the phone, and the Dynamic Island is always dark.
private struct WorshipTint: ViewModifier {
    @Environment(\.colorScheme) private var scheme

    func body(content: Content) -> some View {
        let color: Color = scheme == .dark ? .worship : .worshipFill
        content.foregroundStyle(color).tint(color)
    }
}

private extension View {
    func worshipTint() -> some View { modifier(WorshipTint()) }

    func actionLabel() -> some View {
        font(.headline).lineLimit(1).minimumScaleFactor(0.7).frame(maxWidth: .infinity, minHeight: 44)
    }
}
