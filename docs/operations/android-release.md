---
paths:
  - "tools/release_android.py"
  - ".github/workflows/android-release.yml"
---

# Android release

Run `python3 tools/release_android.py` from the checkout on the signing Mac with Python 3.11+, JDK 21, `ANDROID_HOME`
and the [data pack](../../tools/quran-data/README.md) in `build/quran-pack`. Set `versionName` and a strictly
increasing `versionCode` in [Gradle](../../apps/android/build.gradle.kts) before each new release. A beta is
`1.5.0-beta.1`: publish it on GitHub as a pre-release, so that the latest release stays the stable one, and give the
final version a higher `versionCode`. Run `pnpm check:changed` first. The script never uploads anything. To try the
release code on your own phone first, next to the store copy, run `./gradlew :apps:android:installBeta` (the `beta`
build type: R8 and the baseline profile, signed with the debug key).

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

## GitHub Actions

After merge, run **Actions → Android release → Run workflow** on `main`. Leave **draft** unchecked for a rehearsal.
This downloads the [versioned pack](https://github.com/haithamassoli/quran/releases/tag/data-2026-12-13), checks its
pinned SHA-256, builds both release archives and verifies their contents without signing. Update the URL and digest
together after reviewing a new pack ([web-deployment.md](web-deployment.md) names the other places). Pull requests
never trigger signing.

For signed drafts, configure the **android-release** environment first. Restrict deployments to main
and require a trusted reviewer. Review the entire commit, including build scripts, before approving.
Use environment secrets only. Leave them unset to keep signing exclusively on the Mac.

| Secret | Value |
| --- | --- |
| APP_P12, UPLOAD_P12 | Single-line base64 of the existing app.p12 and upload.p12 respectively |
| APP_PASSWORD, UPLOAD_PASSWORD | Corresponding Keychain passwords |
| ARCHIVE_PASSWORD | Independent random single-line passphrase saved in your password manager |

To provision an approved environment from the signing Mac, pipe values directly to authenticated GitHub CLI.
Confirm the repository with `gh repo view` first. Run only if you intend to entrust both keys to Actions.

```bash
set -euo pipefail
for role in app upload; do
  prefix=$(printf '%s' "$role" | tr '[:lower:]' '[:upper:]')
  openssl base64 -A -in "$HOME/.aywabayan/android/$role.p12" | gh secret set "${prefix}_P12" --env android-release
  security find-generic-password -s com.haithamassoli.aywabayan.android -a "$role" -w |
    gh secret set "${prefix}_PASSWORD" --env android-release
done
gh secret set ARCHIVE_PASSWORD --env android-release
```

After checking CI and bumping both version fields, enable **draft**. Existing release tags are rejected.
The workflow creates a draft for the built commit with the signed APK and checksum. Review the generated
notes in Arabic and check the APK signing certificate against your original before publishing.
Download the `play-<run id>` artifact within seven days. Unzip it, then run in an empty private directory
with GnuPG installed and the archive password available.

```sh
gpg --output play.tar --decrypt play.tar.gpg
tar -xf play.tar
```

The decrypted directory contains the signed AAB and its R8 mapping. Archive both securely.
Upload the AAB manually to Play Console. This job neither publishes a GitHub release nor contacts Google Play.
