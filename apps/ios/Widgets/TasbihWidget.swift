import AppIntents
import SwiftUI
import WidgetKit

/// Increment the shared count without opening the app or refreshing the prayer timeline.
@available(iOSApplicationExtension 17.0, *)
struct AddTasbih: AppIntent {
    static var title: LocalizedStringResource { "إضافة تسبيحة" }
    static var isDiscoverable: Bool { false }

    @MainActor
    func perform() async throws -> some IntentResult {
        TasbihStore.increment(from: .widget)
        WidgetCenter.shared.reloadTimelines(ofKind: TasbihStore.kind)
        return .result()
    }
}

@available(iOSApplicationExtension 17.0, *)
enum TasbihFace: WidgetFace {
    static let kind = TasbihStore.kind
    static let title = "المسبحة"
    static let detail = "سبّح من الشاشة الرئيسية في جولات من ٣٣ تسبيحة"
    static let families: [WidgetFamily] = [.systemSmall, .systemMedium]
    static var provider: TasbihProvider { TasbihProvider() }

    static func name(in family: WidgetFamily) -> WidgetName { .tasbih }
    static func card(_ entry: TasbihProvider.Entry) -> some View { TasbihCard(total: entry.total).panel() }
}

@available(iOSApplicationExtension 17.0, *)
struct TasbihProvider: TimelineProvider {
    struct Entry: TimelineEntry {
        let date = Date()
        let total: Int
    }

    func placeholder(in context: Context) -> Entry {
        Entry(total: 0)
    }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        completion(Entry(total: TasbihStore.total(from: .widget)))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        getSnapshot(in: context) { completion(Timeline(entries: [$0], policy: .never)) }
    }
}

/// The beads and the button under each other, or beside each other in the wide widget.
@available(iOSApplicationExtension 17.0, *)
private struct TasbihCard: View {
    @Environment(\.tones) private var tones
    @Environment(\.widgetFamily) private var family
    let total: Int

    var body: some View {
        let small = family == .systemSmall
        let layout = small ? AnyLayout(VStackLayout(spacing: 6)) : AnyLayout(HStackLayout(spacing: 12))
        layout {
            CountedBeads(total: total)
            Button(intent: AddTasbih()) {
                let label = small ? AnyLayout(HStackLayout(spacing: 6)) : AnyLayout(VStackLayout(spacing: 6))
                label {
                    Image(systemName: "plus").font(.system(size: small ? 17 : 24, weight: .bold))
                    Text("سبحان الله").font(small ? .subheadline.bold() : .title3.bold())
                }
                .lineLimit(1)
                .minimumScaleFactor(0.6)
                .foregroundStyle(tones.onAccent)
                .padding(.horizontal, 10)
                .frame(maxWidth: .infinity, maxHeight: small ? 40 : .infinity)
                .ground(tones.accent, in: RoundedRectangle(cornerRadius: 36, style: .continuous), standsOut: true)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("إضافة تسبيحة")
        }
        .padding(Metric.padding)
    }
}

private struct CountedBeads: View {
    @Environment(\.tones) private var tones
    @Environment(\.locale) private var locale
    let total: Int

    var body: some View {
        let count = total == 0 ? 0 : (total - 1) % Beads.round + 1
        let round = max(0, total - 1) / Beads.round + 1
        GeometryReader { space in
            let side = min(space.size.width, space.size.height)
            ZStack {
                Beads(done: count)
                VStack(spacing: 0) {
                    RingNumber(text: count.formatted(.number.locale(locale)), side: side)
                    Text("الجولة \(round)").font(.system(size: side * 0.1)).foregroundStyle(tones.secondaryText)
                }
            }
            .frame(width: side, height: side)
            .position(x: space.size.width / 2, y: space.size.height / 2)
        }
        .aspectRatio(1, contentMode: .fit)
        .accessibilityElement()
        .accessibilityLabel("سبحان الله، \(count) من \(Beads.round)، الجولة \(round)")
    }
}
