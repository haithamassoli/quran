import Foundation

/// Makes Arabic the app language on the first launch, so the app opens in Arabic even on a phone set to another
/// language, as a mushaf app is expected to. The iOS counterpart of `DefaultAppLanguage.kt` of the Android app.
///
/// This only fills in a default: it runs once, and only when the reader has not picked a language for the app
/// in Settings yet. Afterwards their choice there always wins. Picking the device language there removes the
/// key again, which is why a flag records that the default was applied instead of checking for a missing
/// language on every start.
///
/// The language the reader picks under Settings › Quran › Language is stored as `AppleLanguages` in the app's
/// own defaults domain, so writing that key is the same as picking Arabic there. It has to be read from the
/// persistent domain: `UserDefaults.standard` also sees the device-wide `AppleLanguages` of the global domain.
///
/// Foundation reads the preferred languages lazily, so this must run before anything asks for them: the bundle
/// localization, the locale Compose reads and the string resources of the shared module would otherwise stay in
/// the device language until the next launch. `AppEntryPoint` calls it before the SwiftUI app starts.
func applyDefaultAppLanguageOnce() {
    let defaults = UserDefaults.standard
    guard !defaults.bool(forKey: appliedKey) else { return }

    let ownDomain = Bundle.main.bundleIdentifier.flatMap { defaults.persistentDomain(forName: $0) }
    if ownDomain?[appleLanguagesKey] == nil {
        defaults.set([defaultLanguage], forKey: appleLanguagesKey)
    }
    defaults.set(true, forKey: appliedKey)
}

private let appliedKey = "defaultAppLanguageApplied"
private let appleLanguagesKey = "AppleLanguages"
private let defaultLanguage = "ar"
