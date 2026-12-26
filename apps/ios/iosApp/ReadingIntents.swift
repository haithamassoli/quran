import AppIntents
import Shared

// The places of the app that Siri, Spotlight, the Shortcuts app and an iPhone's Action button lead to: those of the
// shortcuts of the app's icon, through the same links (`AppShortcuts.kt`), so each opens the same way from everywhere.
// A link waits there until the screen it opens is composed, past the pack's installation or the tour, so an intent that
// starts the app only has to leave it.
//
// The last bookmark is on the icon alone: these are listed from the installation on, for every reader, and without a
// bookmark it would lead nowhere. The others always have something to offer.
//
// The words are Arabic literals and not keys of a table: Arabic is the development language of the project and the only
// one of the app. Each intent is written out, as Xcode reads the titles and `openAppWhenRun` from the source while it
// builds and not from what a protocol or a function would work out.

/// The mushaf, on the page the khatma goes on from, or «وردي» without a khatma under way.
struct ContinueKhatma: AppIntent {
    static let title: LocalizedStringResource = "تابع ختمتي"
    static let description = IntentDescription("يفتح المصحف على الصفحة التي وصلت إليها في ختمتك.")
    static let openAppWhenRun = true

    @MainActor
    func perform() async throws -> some IntentResult {
        open(.khatma)
        return .result()
    }
}

/// The listening screen, where the recitation goes on. Not the hidden `ControlRecitation` of the player widget, which
/// plays without the app: here the reader sees what plays, and why when it cannot.
struct ResumeListening: AppIntent {
    static let title: LocalizedStringResource = "تابع الاستماع"
    static let description = IntentDescription("يفتح وضع الاستماع ويتابع التلاوة من حيث توقفت.")
    static let openAppWhenRun = true

    @MainActor
    func perform() async throws -> some IntentResult {
        open(.listen)
        return .result()
    }
}

struct OpenWird: AppIntent {
    static let title: LocalizedStringResource = "وردي"
    static let description = IntentDescription("يفتح وردك اليومي من القراءة والختمة والتفسير.")
    static let openAppWhenRun = true

    @MainActor
    func perform() async throws -> some IntentResult {
        open(.wird)
        return .result()
    }
}

struct OpenMemorization: AppIntent {
    static let title: LocalizedStringResource = "حفظي"
    static let description = IntentDescription("يفتح ورد الحفظ والمراجعة.")
    static let openAppWhenRun = true

    @MainActor
    func perform() async throws -> some IntentResult {
        open(.daily)
        return .result()
    }
}

struct SearchQuran: AppIntent {
    static let title: LocalizedStringResource = "ابحث في القرآن"
    static let description = IntentDescription("يفتح البحث عن آية أو سورة أو صفحة.")
    static let openAppWhenRun = true

    @MainActor
    func perform() async throws -> some IntentResult {
        open(.search)
        return .result()
    }
}

@MainActor
private func open(_ shortcut: Shared.AppShortcut) {
    AppShortcuts.shared.open(id: shortcut.id)
}

/// Every phrase has to name the app. iOS 16 only knows a phrase said word for word, hence more than one of each.
struct ReadingShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppIntents.AppShortcut] {
        AppIntents.AppShortcut(
            intent: ContinueKhatma(),
            phrases: [
                "تابع ختمتي في \(.applicationName)",
                "أكمل ختمتي في \(.applicationName)",
                "تابع القراءة في \(.applicationName)"
            ],
            shortTitle: "تابع ختمتي",
            systemImageName: "book.fill"
        )
        AppIntents.AppShortcut(
            intent: ResumeListening(),
            phrases: [
                "تابع الاستماع في \(.applicationName)",
                "تابع التلاوة في \(.applicationName)",
                "شغّل القرآن في \(.applicationName)"
            ],
            shortTitle: "استمع",
            systemImageName: "headphones"
        )
        AppIntents.AppShortcut(
            intent: OpenWird(),
            phrases: [
                "افتح وردي في \(.applicationName)",
                "وردي في \(.applicationName)"
            ],
            shortTitle: "وردي",
            systemImageName: "chart.pie.fill"
        )
        AppIntents.AppShortcut(
            intent: OpenMemorization(),
            phrases: [
                "افتح حفظي في \(.applicationName)",
                "راجع حفظي في \(.applicationName)"
            ],
            shortTitle: "حفظي",
            systemImageName: "calendar.badge.checkmark"
        )
        AppIntents.AppShortcut(
            intent: SearchQuran(),
            phrases: [
                "ابحث في \(.applicationName)",
                "افتح البحث في \(.applicationName)"
            ],
            shortTitle: "بحث",
            systemImageName: "magnifyingglass"
        )
    }
}
