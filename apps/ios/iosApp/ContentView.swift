import Shared
import SwiftUI
import UIKit

/// Hosts the Compose Multiplatform UI of the shared module.
struct ComposeView: UIViewControllerRepresentable {
    /// Called with `false` when the reader goes full screen and `true` when it comes back.
    let onSystemBarsVisibilityChange: (Bool) -> Void

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(onSystemBarsVisibilityChange: { visible in
            onSystemBarsVisibilityChange(visible.boolValue)
        })
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    @State private var systemBarsHidden = false

    var body: some View {
        // Compose draws edge to edge and handles the safe area and keyboard insets itself.
        ComposeView { visible in
            // As long as the reader's own bars take to slide (BAR_ANIMATION_MILLIS in ReaderBars.kt).
            withAnimation(.easeInOut(duration: 0.25)) { systemBarsHidden = !visible }
        }
        .ignoresSafeArea()
        // UIKit hides the status bar and the home indicator only for the root view controller, SwiftUI's
        // hosting controller here, which does not ask the Compose view controller inside it.
        .statusBarHidden(systemBarsHidden)
        .persistentSystemOverlays(systemBarsHidden ? .hidden : .automatic)
    }
}
