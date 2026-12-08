import Shared
import SwiftUI
import UIKit

/// Hosts the Compose Multiplatform UI of the shared module.
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        // Compose draws edge to edge and handles the safe area and keyboard insets itself.
        ComposeView()
            .ignoresSafeArea()
    }
}
