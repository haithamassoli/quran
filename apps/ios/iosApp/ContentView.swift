import Shared
import SwiftUI
import UIKit

/// Hosts the Compose Multiplatform UI of the shared module.
struct ComposeView: UIViewControllerRepresentable {
    /// Called with `false` when the reader goes full screen and `true` when it comes back.
    let onSystemBarsVisibilityChange: (Bool) -> Void

    func makeUIViewController(context: Context) -> UIViewController {
        let verticalBar = VerticalBarHost()
        let compose = MainViewControllerKt.MainViewController(
            onSystemBarsVisibilityChange: { visible in onSystemBarsVisibilityChange(visible.boolValue) },
            verticalBar: verticalBar
        )
        return VerticalBarController(content: compose, verticalBar: verticalBar)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

/// Tells the shared UI where the iPhone Duo puts an app's bars: in a strip at the right edge, under the status bar
/// that runs down that edge (iOS 27.1 and later). Kotlin's UIKit bindings do not have the API yet, so the strip is
/// measured here, around the Compose view controller, and reported to it.
final class VerticalBarController: UIViewController {
    private let content: UIViewController
    private let verticalBar: VerticalBarHost
    /// The strip as it was with the status bar shown, and the size of the view then.
    private var shownFrame: (size: CGSize, frame: CGRect)?

    init(content: UIViewController, verticalBar: VerticalBarHost) {
        self.content = content
        self.verticalBar = verticalBar
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) is not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        addChild(content)
        content.view.frame = view.bounds
        content.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(content.view)
        content.didMove(toParent: self)
        if #available(iOS 27.1, *) {
            registerForTraitChanges(UITraitCollection.systemTraitsAffectingVerticalBarEdge) { (self: Self, _) in
                self.view.setNeedsLayout()
            }
        }
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        reportVerticalBar()
    }

    private func reportVerticalBar() {
        guard #available(iOS 27.2, *), traitCollection.verticalBarEdge != .unspecified else {
            verticalBar.hide()
            return
        }
        let edge: NSDirectionalRectEdge = traitCollection.verticalBarEdge == .leading ? .leading : .trailing
        var frame = view.layoutGuide(for: .bar(onEdge: edge)).layoutFrame
        // Without the status bar the strip starts higher (82 pt rather than 174 on the cover screen). The reader
        // shows its bars only with the status bar, so it gets the strip as it is then, and its buttons do not move
        // as the status bar comes back. A rotation or a fold changes the window and drops the strip kept.
        let statusBarShown = view.window?.windowScene?.statusBarManager?.isStatusBarHidden == false
        if statusBarShown {
            shownFrame = (view.bounds.size, frame)
        } else if let shown = shownFrame, shown.size == view.bounds.size {
            frame = shown.frame
        }
        guard !frame.isEmpty else {
            verticalBar.hide()
            return
        }
        verticalBar.show(x: frame.minX, y: frame.minY, width: frame.width, height: frame.height)
    }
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
