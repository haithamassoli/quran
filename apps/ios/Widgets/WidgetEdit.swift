import AppIntents
import SwiftUI
import WidgetKit

// «تعديل الأداة»: what the reader can choose for one placed copy of a widget, apart from the others. Everything starts
// at «كما في التطبيق», the look the app keeps for all copies (`SavedLooks`). A widget offers only what it shows.

@available(iOSApplicationExtension 17.0, *)
enum ThemeChoice: String, AppEnum {
    /// The ids of `OrnamentStyle`, after `app`.
    case app, green, classic, blue, lapis, purple, pink, red, onyx, turquoise

    static var typeDisplayRepresentation: TypeDisplayRepresentation { "اللون" }
    static var caseDisplayRepresentations: [Self: DisplayRepresentation] {
        [
            .app: "كما في التطبيق",
            .green: "الخضراء",
            .classic: "الأصلية",
            .blue: "الزرقاء",
            .lapis: "الزرقاء الذهبية",
            .purple: "البنفسجية",
            .pink: "الزهرية",
            .red: "الحمراء",
            .onyx: "السوداء الذهبية",
            .turquoise: "الفيروزية"
        ]
    }

    var id: String? { self == .app ? nil : rawValue }
}

@available(iOSApplicationExtension 17.0, *)
enum ShadeChoice: String, AppEnum {
    case app, auto, light, dark

    static var typeDisplayRepresentation: TypeDisplayRepresentation { "المظهر" }
    static var caseDisplayRepresentations: [Self: DisplayRepresentation] {
        [.app: "كما في التطبيق", .auto: "تلقائي", .light: "فاتح", .dark: "داكن"]
    }

    var shade: WidgetChoice.Shade? { .init(rawValue: rawValue) }
}

@available(iOSApplicationExtension 17.0, *)
enum DigitsChoice: String, AppEnum {
    case app, arabic, western

    static var typeDisplayRepresentation: TypeDisplayRepresentation { "الأرقام" }
    static var caseDisplayRepresentations: [Self: DisplayRepresentation] {
        [.app: "كما في التطبيق", .arabic: "١٢٣", .western: "123"]
    }

    var digits: WidgetChoice.Digits? { .init(rawValue: rawValue) }
}

@available(iOSApplicationExtension 17.0, *)
protocol WidgetEdit: WidgetConfigurationIntent {
    var choice: WidgetChoice { get }
}

/// For the widgets with colours and no digits but those of the mushaf.
@available(iOSApplicationExtension 17.0, *)
struct EditColors: WidgetEdit {
    static var title: LocalizedStringResource { "شكل الأداة" }
    static var isDiscoverable: Bool { false }

    @Parameter(title: "اللون", default: .app)
    var theme: ThemeChoice

    @Parameter(title: "المظهر", default: .app)
    var shade: ShadeChoice

    var choice: WidgetChoice { .init(theme: theme.id, shade: shade.shade) }
}

/// For the widgets the system or a cover colours: the next prayer on the Lock Screen and the player.
@available(iOSApplicationExtension 17.0, *)
struct EditDigits: WidgetEdit {
    static var title: LocalizedStringResource { "أرقام الأداة" }
    static var isDiscoverable: Bool { false }

    @Parameter(title: "الأرقام", default: .app)
    var digits: DigitsChoice

    var choice: WidgetChoice { .init(digits: digits.digits) }
}

@available(iOSApplicationExtension 17.0, *)
struct EditColorsAndDigits: WidgetEdit {
    static var title: LocalizedStringResource { "شكل الأداة وأرقامها" }
    static var isDiscoverable: Bool { false }

    @Parameter(title: "اللون", default: .app)
    var theme: ThemeChoice

    @Parameter(title: "المظهر", default: .app)
    var shade: ShadeChoice

    @Parameter(title: "الأرقام", default: .app)
    var digits: DigitsChoice

    /// «وردي» stands on the Lock Screen too, which the system colours.
    static var parameterSummary: some ParameterSummary {
        When(widgetFamily: .oneOf, [.accessoryCircular, .accessoryRectangular, .accessoryInline]) {
            Summary { \.$digits }
        } otherwise: {
            Summary {
                \.$theme
                \.$shade
                \.$digits
            }
        }
    }

    var choice: WidgetChoice { .init(theme: theme.id, shade: shade.shade, digits: digits.digits) }
}

// MARK: - «ورد واحد»

/// The wird a copy of «ورد واحد» is for.
@available(iOSApplicationExtension 17.0, *)
struct WirdPick: AppEntity {
    /// Until the reader chooses one: the next still to read, one after the other.
    static let next = Self(id: "", name: "التالي من أوراد اليوم")

    static var typeDisplayRepresentation: TypeDisplayRepresentation { "الورد" }
    static var defaultQuery: WirdPicks { WirdPicks() }

    /// That of a row (`SavedWirdRow`), empty for `next`.
    let id: String
    let name: String

    var displayRepresentation: DisplayRepresentation { .init(title: "\(name)") }
}

@available(iOSApplicationExtension 17.0, *)
struct WirdPicks: EntityQuery {
    /// Every wird has its row on every day, one that rests too.
    private var wirds: [WirdPick] {
        let today = LocalDay.number(of: .now)
        let rows = WirdStore.load()?.first { $0.day == today }?.rows ?? []
        return rows.filter { !$0.id.isEmpty }.map { WirdPick(id: $0.id, name: $0.name) }
    }

    /// A wird given up keeps its place, under the name of what the copy shows until the reader takes it up again.
    func entities(for identifiers: [String]) async throws -> [WirdPick] {
        let wirds = wirds
        return identifiers.map { id in wirds.first { $0.id == id } ?? WirdPick(id: id, name: WirdPick.next.name) }
    }

    func suggestedEntities() async throws -> [WirdPick] { [.next] + wirds }

    func defaultResult() async -> WirdPick? { .next }
}

/// Apart from `EditColorsAndDigits`, and so for a widget apart from «وردي»: that intent is of other widgets too, which
/// would all ask for a wird, and a widget whose intent becomes another one stops drawing the copies already placed.
@available(iOSApplicationExtension 17.0, *)
struct EditWird: WidgetEdit {
    static var title: LocalizedStringResource { "الورد وشكله" }
    static var isDiscoverable: Bool { false }

    @Parameter(title: "الورد")
    var wird: WirdPick?

    @Parameter(title: "اللون", default: .app)
    var theme: ThemeChoice

    @Parameter(title: "المظهر", default: .app)
    var shade: ShadeChoice

    @Parameter(title: "الأرقام", default: .app)
    var digits: DigitsChoice

    /// The system colours the Lock Screen.
    static var parameterSummary: some ParameterSummary {
        When(widgetFamily: .oneOf, [.accessoryCircular, .accessoryRectangular, .accessoryInline]) {
            Summary {
                \.$wird
                \.$digits
            }
        } otherwise: {
            Summary {
                \.$wird
                \.$theme
                \.$shade
                \.$digits
            }
        }
    }

    var choice: WidgetChoice {
        .init(
            theme: theme.id, shade: shade.shade, digits: digits.digits,
            wird: wird.flatMap { $0.id.isEmpty ? nil : $0.id }
        )
    }
}

// MARK: - Timeline

/// An entry of a widget with what its copy chose.
@available(iOSApplicationExtension 17.0, *)
struct EditedEntry<Entry: TimelineEntry>: TimelineEntry {
    let entry: Entry
    let choice: WidgetChoice

    var date: Date { entry.date }
    var relevance: TimelineEntryRelevance? { entry.relevance }
}

/// Carries a timeline out of the callback it arrives in. Unchecked, since WidgetKit does not mark `Timeline` sendable:
/// it is a value of entries that are, and a policy without anything shared.
private struct Handed<Entry: TimelineEntry & Sendable>: @unchecked Sendable {
    let timeline: Timeline<Entry>
}

/// The timeline of the widget iOS 16 shows, for a copy that can be edited: the choice changes how the entries look, not
/// which there are.
@available(iOSApplicationExtension 17.0, *)
struct EditedTimeline<Base: TimelineProvider, Intent: WidgetEdit>: AppIntentTimelineProvider
where Base.Entry: Sendable {
    let base: Base

    func placeholder(in context: Context) -> EditedEntry<Base.Entry> {
        EditedEntry(entry: base.placeholder(in: context), choice: .init())
    }

    func snapshot(for configuration: Intent, in context: Context) async -> EditedEntry<Base.Entry> {
        let entry = await withCheckedContinuation { result in
            base.getSnapshot(in: context) { result.resume(returning: $0) }
        }
        return EditedEntry(entry: entry, choice: configuration.choice)
    }

    func timeline(for configuration: Intent, in context: Context) async -> Timeline<EditedEntry<Base.Entry>> {
        let timeline = await withCheckedContinuation { result in
            base.getTimeline(in: context) { result.resume(returning: Handed(timeline: $0)) }
        }.timeline
        let choice = configuration.choice
        return Timeline(
            entries: timeline.entries.map { EditedEntry(entry: $0, choice: choice) }, policy: timeline.policy
        )
    }
}

// MARK: - Widgets

/// A widget both bundles offer (`WidgetBundles.swift`): the same kind, words, timeline and views, whether its copies
/// can be edited or not.
protocol WidgetFace {
    associatedtype Provider: TimelineProvider where Provider.Entry: Sendable
    associatedtype Card: View

    static var kind: String { get }
    static var title: String { get }
    static var detail: String { get }
    static var families: [WidgetFamily] { get }
    static var provider: Provider { get }
    /// The sizes of the player are widgets of their own in the app.
    static func name(in family: WidgetFamily) -> WidgetName
    @MainActor
    static func card(_ entry: Provider.Entry) -> Card
}

/// As iOS 16 has them, which edits only widgets with an older kind of intent.
struct FixedWidget<Face: WidgetFace>: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: Face.kind, provider: Face.provider) { entry in
            Face.card(entry).look { Face.name(in: $0) }
        }
        .described(by: Face.self)
    }
}

/// The kind is that of `FixedWidget` and of the versions of the app before this one, so placed widgets stay in place.
@available(iOSApplicationExtension 17.0, *)
struct EditableWidget<Face: WidgetFace, Edit: WidgetEdit>: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(
            kind: Face.kind, intent: Edit.self, provider: EditedTimeline<Face.Provider, Edit>(base: Face.provider)
        ) { edited in
            Face.card(edited.entry).look(edited.choice) { Face.name(in: $0) }
        }
        .described(by: Face.self)
    }
}

private extension WidgetConfiguration {
    func described<Face: WidgetFace>(by face: Face.Type) -> some WidgetConfiguration {
        configurationDisplayName(Face.title)
            .description(Face.detail)
            .supportedFamilies(Face.families)
            .contentMarginsDisabled()
    }
}
