import Foundation

/// A widget by the name the shared code keeps its look under (`HomeWidget`).
enum WidgetName: String, Sendable {
    case prayer = "PRAYER"
    case nextPrayer = "NEXT_PRAYER"
    case dhikr = "DHIKR"
    case dua = "DUA"
    case tasbih = "TASBIH"
    case bookmarks = "BOOKMARKS"
    case wird = "WIRD"
    case dailyWird = "DAILY_WIRD"
    case ayah = "AYAH"
    case listeningCover = "LISTENING_COVER"
    case listeningBar = "LISTENING_BAR"
    case listeningStage = "LISTENING_STAGE"
}

/// What the reader chose for one placed copy with «تعديل الأداة»; nil follows what the app chose for all of them.
struct WidgetChoice: Equatable, Sendable {
    enum Shade: String, Sendable { case auto, light, dark }
    enum Digits: String, Sendable { case arabic, western }

    var theme: String?
    var shade: Shade?
    var digits: Digits?
    /// The wird a copy of «ورد واحد» shows, by the id of its row; nil for the next still to read.
    var wird: String?
}

/// How a widget is drawn: its colours by day and by night, 0xRRGGBB by role, the same twice where it does not follow
/// the phone.
struct WidgetStyle: Equatable, Sendable {
    let light: [String: Int]
    let dark: [String: Int]
    let shade: WidgetChoice.Shade
    let western: Bool
}

/// The looks of all widgets, as `WidgetLooks.snapshot()` of the shared code writes them (`WidgetSnapshot.kt`): a name
/// changed there changes here. The app keeps the file in the App Group; the extension never loads the Kotlin framework.
struct SavedLooks: Codable, Equatable, Sendable {
    struct Theme: Codable, Equatable, Sendable {
        let light: [String: Int]
        let dark: [String: Int]
    }

    struct Look: Codable, Equatable, Sendable {
        let theme: String
        let appearance: String
        let western: Bool
    }

    let themes: [String: Theme]
    let widgets: [String: Look]

    /// Before the app wrote any looks: the greens, light or dark as the phone is.
    static let none = Self(themes: [:], widgets: [:])

    /// The colours of the widgets before they had looks, and those of a theme this file does not know. They are
    /// `Greens` and `DarkGreens` of `WidgetPalette.kt`.
    static let greens = Theme(
        light: [
            "panel": 0xECF4EE, "tile": 0xFBFFFC, "text": 0x142D25, "secondaryText": 0x466458, "accent": 0x115E47,
            "onAccent": 0xFFFFFF, "track": 0xCFE3D7, "primary": 0xBFE8D2, "onPrimary": 0x00211A,
            "secondary": 0xD8EADF, "onSecondary": 0x142D25, "tertiary": 0xFBE7BE, "onTertiary": 0x3A2B00
        ],
        dark: [
            "panel": 0x181F1D, "tile": 0x26302C, "text": 0xF1F7F4, "secondaryText": 0xC2D3CC, "accent": 0x91E0BD,
            "onAccent": 0x003828, "track": 0x3B5148, "primary": 0x1C4D3C, "onPrimary": 0xCDF3E0,
            "secondary": 0x2D453B, "onSecondary": 0xDCEEE3, "tertiary": 0x4A3B12, "onTertiary": 0xFBE7BE
        ]
    )

    /// The look of `widget`: what this copy chose, and for the rest what the app chose. `common` are the digits of a
    /// widget the file does not name.
    func style(of widget: WidgetName, choice: WidgetChoice = .init(), common: Bool) -> WidgetStyle {
        let look = widgets[widget.rawValue]
        let theme = (choice.theme ?? look?.theme).flatMap { themes[$0] } ?? Self.greens
        let shade = choice.shade ?? look.flatMap { .init(rawValue: $0.appearance) } ?? .auto
        return WidgetStyle(
            light: shade == .dark ? theme.dark : theme.light,
            dark: shade == .light ? theme.light : theme.dark,
            shade: shade,
            western: choice.digits.map { $0 == .western } ?? look?.western ?? common
        )
    }

    private static var file: URL? { AppGroup.folder?.appendingPathComponent("widget-looks.json") }

    static func load() -> Self {
        guard let file, let data = try? Data(contentsOf: file) else { return .none }
        return decode(data)
    }

    /// A file this version cannot read counts as none: a widget in green is better than an empty one.
    static func decode(_ data: Data) -> Self {
        (try? JSONDecoder().decode(Self.self, from: data)) ?? .none
    }

    /// Whether `snapshot` is the one kept.
    static func has(_ snapshot: String) -> Bool {
        guard let file else { return true }
        return (try? Data(contentsOf: file)) == Data(snapshot.utf8)
    }

    /// Whether `snapshot` was another than the one kept, which is what makes a reload worth its place in the budget.
    static func save(_ snapshot: String) throws -> Bool {
        guard !has(snapshot) else { return false }
        try AppGroup.save(Data(snapshot.utf8), to: file)
        return true
    }
}

extension String {
    /// The same text in the digits of a widget. The app writes its texts once, in the digits all widgets share, while
    /// each widget, and each copy of it, may have others.
    func digits(western: Bool) -> String {
        let (zero, other): (Unicode.Scalar, Unicode.Scalar) = western ? ("٠", "0") : ("0", "٠")
        var text = UnicodeScalarView()
        for scalar in unicodeScalars {
            let digit = Int(scalar.value) - Int(zero.value)
            let converted = (0...9).contains(digit) ? Unicode.Scalar(other.value + UInt32(digit)) : nil
            text.append(converted ?? scalar)
        }
        return String(text)
    }
}

extension Int {
    func digits(western: Bool) -> String { String(self).digits(western: western) }
}

extension WidgetDay.Prayer {
    func digits(western: Bool) -> Self { Self(name: name, time: time.digits(western: western), date: date) }
}

extension WidgetDay {
    /// Only the times change: the dhikr and the dua keep the digits they are written in.
    func digits(western: Bool) -> Self {
        Self(
            start: start, city: city, prayers: prayers.map { $0.digits(western: western) }, dhikr: dhikr, dua: dua,
            display: display
        )
    }
}

extension WirdRow {
    func digits(western: Bool) -> Self {
        Self(
            id: id, name: name.digits(western: western), state: state, value: value, target: target,
            line: line.digits(western: western), rest: rest.digits(western: western), pages: pages, tap: tap,
            step: step, byHand: byHand, part: part, day: day
        )
    }
}

extension WirdShown {
    func digits(western: Bool) -> Self {
        Self(
            rows: rows.map { $0.digits(western: western) }, waiting: waiting.map { $0.digits(western: western) },
            done: done, asked: asked, share: share, mark: mark, finished: finished, note: note
        )
    }
}
