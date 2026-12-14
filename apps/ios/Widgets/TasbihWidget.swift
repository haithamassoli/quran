import AppIntents
import SwiftUI
import WidgetKit

/// This counter belongs only to the widget extension. It survives timeline refreshes, and tapping the button
/// requires neither a background schedule nor a trip to the main app.
@available(iOSApplicationExtension 17.0, *)
struct AddTasbih: AppIntent {
    static var title: LocalizedStringResource { "إضافة تسبيحة" }
    static var isDiscoverable: Bool { false }

    @MainActor
    func perform() async throws -> some IntentResult {
        let total = UserDefaults.standard.integer(forKey: TasbihWidget.kind)
        UserDefaults.standard.set(total + 1, forKey: TasbihWidget.kind)
        WidgetCenter.shared.reloadTimelines(ofKind: TasbihWidget.kind)
        return .result()
    }
}

@available(iOSApplicationExtension 17.0, *)
struct TasbihWidget: Widget {
    nonisolated static let kind = "tasbih"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: Self.kind, provider: TasbihProvider()) { entry in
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
        completion(Entry(total: UserDefaults.standard.integer(forKey: TasbihWidget.kind)))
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
                Text("\(count) من ٣٣").font(.title3.bold())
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
