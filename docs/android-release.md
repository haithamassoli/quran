# Android release

Run `python3 tools/release_android.py` from the checkout on the signing Mac with Python 3.11+, JDK 21,
`ANDROID_HOME` and the [offline pack](../tools/quran-data/README.md) in `build/quran-pack`.
Set `versionName` and a strictly increasing `versionCode` in [Gradle](../apps/android/build.gradle.kts)
before each new release. Run `pnpm check:changed` first. The script never uploads anything.

The script stages only manifest entries and page images, excluding optional local tafsir downloads.
Normal Gradle builds still work without a pack. Keep the release keys off CI and outside the checkout.
The script reads PKCS12 files from `~/.aywabayan/android/` (mode 600) and passwords from macOS Keychain
under the service `com.haithamassoli.aywabayan.android`. The file stem, alias and Keychain account match.

| Account | Purpose |
| --- | --- |
| app | Sign the GitHub APK and supply the initial Play App Signing key |
| upload | Sign the AAB sent to Play. Register the public upload.pem certificate in Play Console |

Before first upload, back up both keystores and their passwords securely off this machine. In Play App
Signing choose the option to import an existing Java keystore key. Follow the console's PEPK instructions
for the **app** key and verify the app signing certificate fingerprint against `app.pem`. A new Google-generated
key would give the two channels different signing identities. Never publish keys, passwords or PEPK exports.

Find the verified output under `build/android-release/<versionName>-<versionCode>/`. An existing nonempty
destination is preserved. Move it aside before rebuilding the same version.

- Upload only the AAB to Play internal testing. Confirm the installed version, offline reading, optional downloads,
  microphone permission and on-device recitation. Check the privacy policy and Data safety responses before rollout.
- Attach only the APK and SHA256SUMS.txt from the github subfolder to the GitHub release for the matching tag.
  Verify with `shasum -a 256 -c SHA256SUMS.txt` inside that folder.
- Archive mapping.txt privately with the exact release before cleaning build outputs.
