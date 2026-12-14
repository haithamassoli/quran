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
struct TasbihWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: TasbihStore.kind, provider: TasbihProvider()) { entry in
            TasbihCard(total: entry.total).reminderCard()
        }
        .configurationDisplayName("المسبحة")
        .description("سبّح من الشاشة الرئيسية في جولات من ٣٣ تسبيحة")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct TasbihProvider: TimelineProvider {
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

@available(iOSApplicationExtension 17.0, *)
private struct TasbihCard: View {
    @Environment(\.widgetFamily) private var family
    let total: Int

    var body: some View {
        let count = total == 0 ? 0 : (total - 1) % 33 + 1
        let round = max(0, total - 1) / 33 + 1
        let layout = family == .systemSmall ? AnyLayout(VStackLayout(spacing: 6)) : AnyLayout(HStackLayout(spacing: 12))
        layout {
            VStack(spacing: 3) {
                Text("سبحان الله").font(.headline)
                Text("الجولة \(round)").font(.caption).foregroundStyle(.secondary)
                Text("\(count) من \(33)").font(.title3.bold())
                ProgressView(value: Double(count), total: 33)
            }
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            Button(intent: AddTasbih()) {
                Image(systemName: "plus")
                    .font(.title3.bold())
                    .frame(maxWidth: .infinity, minHeight: 32)
            }
            .buttonStyle(.bordered)
            .buttonBorderShape(.capsule)
            .accessibilityLabel("إضافة تسبيحة")
        }
    }
}
