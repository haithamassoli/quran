import Shared
import SwiftUI

/// The entry point of the app. It exists so the default app language is in place before UIKit and SwiftUI
/// start: they read the preferred languages as they set up the app, and SwiftUI does not document when it
/// creates `AyWaBayanApp` relative to that, so its initialiser is not a safe place. See
/// `applyDefaultAppLanguageOnce()`.
@main
enum AppEntryPoint {
    @MainActor
    static func main() {
        applyDefaultAppLanguageOnce()
        AyWaBayanApp.main()
    }
}

struct AyWaBayanApp: App {
    init() {
        // Dependency injection lives in the shared Kotlin code; start it once, before the first view.
        MainViewControllerKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // The launch screen's colour, the page colour of the mushaf, behind Compose until it draws its first
                // frame, so a slow start shows the page colour rather than the system background.
                .background(Color(.launchBackground).ignoresSafeArea())
        }
    }
}
