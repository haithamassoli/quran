import Foundation
import Testing

/// The widgets take their colours and digits from the file the shared code writes, without the Kotlin framework to
/// agree on its names, and one placed copy may have others than the app chose.
struct WidgetLooksTests {
    /// As `WidgetLooks.snapshot()` writes it, with fewer themes and widgets.
    private static let snapshot = #"""
    {"themes":{"green":{"light":\#(roles(panel: 0xECF4EE)),"dark":\#(roles(panel: 0x181F1D))},\#
    "lapis":{"light":\#(roles(panel: 0xF4F1E8)),"dark":\#(roles(panel: 0x0F1524))}},\#
    "widgets":{"PRAYER":{"theme":"lapis","appearance":"auto","western":true},\#
    "TASBIH":{"theme":"green","appearance":"dark","western":false},\#
    "DUA":{"theme":"gone","appearance":"gone","western":false}}}
    """#

    private static func roles(panel: Int) -> String {
        let names = [
            "tile", "text", "secondaryText", "accent", "onAccent", "track", "primary", "onPrimary", "secondary",
            "onSecondary", "tertiary", "onTertiary"
        ]
        return #"{"panel":\#(panel),"# + names.map { #""\#($0)":16777215"# }.joined(separator: ",") + "}"
    }

    private let looks = SavedLooks.decode(Data(snapshot.utf8))

    private func panel(_ style: WidgetStyle) -> [Int?] { [style.light["panel"], style.dark["panel"]] }

    @Test("A widget has the theme, the appearance and the digits the app chose for it")
    func appChoice() {
        let prayer = looks.style(of: .prayer, common: false)
        #expect(panel(prayer) == [0xF4F1E8, 0x0F1524])
        #expect(prayer.western)
        let tasbih = looks.style(of: .tasbih, common: true)
        #expect(panel(tasbih) == [0x181F1D, 0x181F1D])
        #expect(!tasbih.western)
        #expect(Set(prayer.light.keys) == Set(SavedLooks.greens.light.keys))
    }

    // Each part on its own: a copy that only changes its digits still follows the app when its theme changes.
    @Test("A copy's own choice goes before the app's, part by part", arguments: [
        (WidgetChoice(theme: "green"), [0xECF4EE, 0x181F1D], true),
        (WidgetChoice(shade: .light), [0xF4F1E8, 0xF4F1E8], true),
        (WidgetChoice(digits: .arabic), [0xF4F1E8, 0x0F1524], false),
        (WidgetChoice(theme: "green", shade: .dark, digits: .arabic), [0x181F1D, 0x181F1D], false)
    ])
    func ownChoice(choice: WidgetChoice, panels: [Int], western: Bool) {
        let style = looks.style(of: .prayer, choice: choice, common: true)
        #expect(panel(style) == panels)
        #expect(style.western == western)
    }

    @Test("A copy can follow the phone where the app chose dark")
    func ownAuto() {
        #expect(panel(looks.style(of: .tasbih, choice: .init(shade: .auto), common: false)) == [0xECF4EE, 0x181F1D])
    }

    // After an update the widgets may be drawn before the app has run and written a file.
    @Test("Without a readable file the widgets are green, with the digits they share", arguments: [true, false])
    func missingFile(common: Bool) {
        for data in [Data(), Data("{".utf8), Data(#"{"themes":{}}"#.utf8)] {
            let style = SavedLooks.decode(data).style(of: .prayer, common: common)
            #expect(style.light == SavedLooks.greens.light)
            #expect(style.dark == SavedLooks.greens.dark)
            #expect(style.western == common)
        }
        #expect(looks.style(of: .dua, common: common).light == SavedLooks.greens.light)
    }

    @Test("Texts change their digits both ways and nothing else", arguments: [
        ("٣:٢١ م", "3:21 م"), ("من ١٥ دقيقة", "من 15 دقيقة"), ("التالي: الكهف، ص ٢٩٨", "التالي: الكهف، ص 298"),
        ("٠١٢٣٤٥٦٧٨٩", "0123456789")
    ])
    func digits(arabic: String, western: String) {
        #expect(arabic.digits(western: true) == western)
        #expect(western.digits(western: false) == arabic)
        #expect(arabic.digits(western: false) == arabic)
        #expect(western.digits(western: true) == western)
    }

    // The dhikr is a text with its own digits; the times are of the widget.
    @Test("Only the times of a day change")
    func dayDigits() {
        let prayer = WidgetDay.Prayer(name: "العصر", time: "٣:٢١ م", date: .distantPast)
        let day = WidgetDay(
            start: .distantPast, city: "عمّان", prayers: [prayer], dhikr: "٣٣ مرة", dua: "", display: .countdown
        )
        let shown = day.digits(western: true)
        #expect(shown.prayers.map(\.time) == ["3:21 م"])
        #expect(shown.dhikr == day.dhikr)
    }
}
