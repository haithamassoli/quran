import Shared
import UIKit

/// Gives the phone's window scene a delegate of its own, for the Home Screen quick actions, which SwiftUI's `App` has
/// no hook of its own for, and for the site's links. The shared code publishes the items (`AppShortcuts.ios.kt`) and
/// opens what was chosen.
///
/// Only the window gets it: CarPlay keeps the configuration of the Info.plist (`CarPlaySceneDelegate`). SwiftUI
/// still builds the window and its content, and `onOpenURL` of the widgets still reaches `AyWaBayanApp`.
final class AppDelegate: NSObject, UIApplicationDelegate {
    /// The notification delegate has to be in place when this returns, or the answer to a notification that launched
    /// the app is lost. SwiftUI creates the `App` before, but does not promise it.
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        AppStart.run()
        return true
    }

    func application(
        _ application: UIApplication,
        configurationForConnecting connectingSceneSession: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        guard connectingSceneSession.role == .windowApplication else { return connectingSceneSession.configuration }
        let configuration = UISceneConfiguration(name: nil, sessionRole: connectingSceneSession.role)
        configuration.delegateClass = PhoneSceneDelegate.self
        return configuration
    }
}

/// Opens a quick action or a link of the site (a Universal Link): from `connectionOptions` when it launched the app,
/// which then never calls `windowScene(_:performActionFor:completionHandler:)` or `scene(_:continue:)`, and from those
/// methods when the app was running. The request waits in `AppShortcuts` until the screen it opens is composed, past
/// the pack's installation or the tour.
///
/// The links are taken here rather than in `onOpenURL`: with this delegate in place SwiftUI hands the web activity on
/// to it and does not call `onOpenURL` for it.
final class PhoneSceneDelegate: UIResponder, UIWindowSceneDelegate {
    func scene(
        _ scene: UIScene,
        willConnectTo session: UISceneSession,
        options connectionOptions: UIScene.ConnectionOptions
    ) {
        if let item = connectionOptions.shortcutItem { open(item) }
        connectionOptions.userActivities.forEach(open)
    }

    func scene(_ scene: UIScene, continue userActivity: NSUserActivity) {
        open(userActivity)
    }

    func windowScene(
        _ windowScene: UIWindowScene,
        performActionFor shortcutItem: UIApplicationShortcutItem,
        completionHandler: @escaping (Bool) -> Void
    ) {
        completionHandler(open(shortcutItem))
    }

    /// An address this version cannot place, from a newer version of the site or a mistyped one, goes to the browser:
    /// iOS never hands an app's own links back to the app that opens them.
    private func open(_ activity: NSUserActivity) {
        guard activity.activityType == NSUserActivityTypeBrowsingWeb, let url = activity.webpageURL else { return }
        if !AppShortcuts.shared.open(id: url.absoluteString) { UIApplication.shared.open(url) }
    }

    /// False for an item of another version of the app that this one does not know.
    @discardableResult
    private func open(_ item: UIApplicationShortcutItem) -> Bool {
        AppShortcuts.shared.open(id: item.type)
    }
}
