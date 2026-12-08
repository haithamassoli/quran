import Shared
import SwiftUI

@main
struct QuranApp: App {
    init() {
        // Dependency injection lives in the shared Kotlin code; start it once, before the first view.
        MainViewControllerKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
