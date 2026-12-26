import Shared
import SwiftUI

/// The entry point of the app. It exists so the app language is in place before UIKit and SwiftUI start: they
/// read the preferred languages as they set up the app, and SwiftUI does not document when it creates
/// `AyWaBayanApp` relative to that, so its initialiser is not a safe place. See `useArabicAppLanguage()`.
@main
enum AppEntryPoint {
    @MainActor
    static func main() {
        useArabicAppLanguage()
        AyWaBayanApp.main()
    }
}

struct AyWaBayanApp: App {
    @Environment(\.scenePhase) private var phase
    // The Home Screen quick actions and the site's links reach the app through a scene delegate
    // (PhoneSceneDelegate.swift).
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    init() {
        AppStart.run()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // The launch screen's colour, the page colour of the mushaf, behind Compose until it draws its first
                // frame, so a slow start shows the page colour rather than the system background.
                .background(Color(.launchBackground).ignoresSafeArea())
                .onOpenURL { url in
                    if url == ReminderRoute.url { Reminders.shared.open() }
                    if url == RecitationStore.url { ListeningLink.shared.open() }
                    if let link = ReadingRoute.link(in: url) { _ = AppShortcuts.shared.open(id: link) }
                }
        }
        .onChange(of: phase) { phase in
            if phase == .active {
                LocalReminders.shared.refresh()
                // A phone that travelled since the last fix gets the times of where it is now.
                Reminders.shared.location.refresh(nowMillis: Int64(Date.now.timeIntervalSince1970 * 1000))
            }
        }
        .backgroundTask(.appRefresh(LocalReminders.refreshID)) {
            await LocalReminders.shared.refreshInBackground()
        }
    }
}

/// What every launch needs before anything else runs, a window or none: the system also starts the app in the
/// background for a refresh or for the answer to a notification (`LocalReminders`), and those need Koin and the
/// reminders too.
@MainActor
enum AppStart {
    private static var started = false

    /// Once per process, from whichever comes first.
    static func run() {
        guard !started else { return }
        started = true
        // Before Koin, which makes the looks of the widgets follow the theme of the app.
        WidgetLookStore.shared.start()
        // Dependency injection lives in the shared Kotlin code; start it once, before the first view.
        MainViewControllerKt.doInitKoin(
            recitation: TilawaReciter(),
            widgets: RecitationWidgets.shared,
            reading: ReadingWidgets.shared,
            wird: WirdWidgets.shared
        )
        RecitationWidgets.shared.start()
        LocalReminders.shared.start()
    }
}
