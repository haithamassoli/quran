import Shared
import SwiftUI
import UIKit

/// Hosts the Compose Multiplatform UI of the shared module.
struct ComposeView: UIViewControllerRepresentable {
    /// Called with `false` when the reader goes full screen and `true` when it comes back.
    let onSystemBarsVisibilityChange: (Bool) -> Void

    func makeUIViewController(context: Context) -> UIViewController {
        FoldReportingController(
            content: MainViewControllerKt.MainViewController(onSystemBarsVisibilityChange: { visible in
                onSystemBarsVisibilityChange(visible.boolValue)
            })
        )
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

/// Holds the Compose view controller and tells the shared UI where iPhone Duo's inner screen folds.
///
/// UIKit reports the fold as a division region of the view (iOS 27.1). It recomputes the regions during layout and
/// lays the view out again when they change, so reading them from `layoutSubviews` follows every fold, unfold and
/// rotation. Inactive regions are read too: the screen lying flat still has its fold, where the two pages of a
/// spread meet. The cover screen and other iPhones have none.
final class FoldReportingController: UIViewController {
    private let content: UIViewController

    init(content: UIViewController) {
        self.content = content
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) is not used")
    }

    override func loadView() {
        view = FoldReportingView()
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        addChild(content)
        content.view.frame = view.bounds
        content.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(content.view)
        content.didMove(toParent: self)
    }

    // The child decides how the status bar and the home indicator look, as it did when it was the root.
    override var childForStatusBarStyle: UIViewController? { content }
    override var childForStatusBarHidden: UIViewController? { content }
    override var childForHomeIndicatorAutoHidden: UIViewController? { content }
}

private final class FoldReportingView: UIView {
    private var reported: CGRect?
    private var reportedHalfOpen = false

    override func layoutSubviews() {
        super.layoutSubviews()
        guard #available(iOS 27.1, *) else { return }
        let fold = reservedRegions(kind: .division, options: .includeInactive).first
        if let fold {
            guard fold.frame != reported || fold.isActive != reportedHalfOpen else { return }
            reported = fold.frame
            reportedHalfOpen = fold.isActive
            MainViewControllerKt.reportFold(
                left: fold.frame.minX,
                top: fold.frame.minY,
                width: fold.frame.width,
                height: fold.frame.height,
                halfOpen: fold.isActive
            )
        } else if reported != nil {
            // The Kotlin side starts with no fold, so only a fold that went away is reported.
            reported = nil
            MainViewControllerKt.reportNoFold()
        }
    }
}
