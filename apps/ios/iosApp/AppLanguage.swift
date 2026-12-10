import Foundation

/// Makes Arabic the app language whatever the language of the phone. The iOS counterpart of `AppLanguage.kt` of the
/// Android app.
///
/// The bundle has the Arabic localization only (`CFBundleLocalizations`), so iOS already shows the system's own text
/// in the app in Arabic and Settings offers no language for it. The preferred languages of the process still follow
/// the device, and Compose reads its locale from them; writing `AppleLanguages` to the app's own defaults domain is
/// what picking a language in Settings › Quran › Language does, and makes them Arabic too. It runs on every start
/// to replace a language picked while the app had more than one. A launch argument (`-AppleLanguages "(en)"`, as an
/// Xcode scheme can pass) is read before the app's domain and still wins over this.
///
/// It has to be read from the persistent domain: `UserDefaults.standard` also sees the device-wide `AppleLanguages`
/// of the global domain.
///
/// Foundation reads the preferred languages lazily, so this must run before anything asks for them, or they stay in
/// the device language until the next launch. `AppEntryPoint` calls it before the SwiftUI app starts.
func useArabicAppLanguage() {
    let defaults = UserDefaults.standard
    let ownDomain = Bundle.main.bundleIdentifier.flatMap { defaults.persistentDomain(forName: $0) }
    if ownDomain?[appleLanguagesKey] as? [String] != [appLanguage] {
        defaults.set([appLanguage], forKey: appleLanguagesKey)
    }
}

private let appleLanguagesKey = "AppleLanguages"
private let appLanguage = "ar"
