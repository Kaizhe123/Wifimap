# Signal Map

Native Android starter for GPS-tagged WiFi/mobile signal surveys.

## GitHub Releases update system

The app checks this public endpoint on launch and when the user taps **Check for updates**:

`https://api.github.com/repos/Kaizhe123/Wifimap/releases/latest`

To publish an update:
1. Increase `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Build and sign the APK with the same signing key used for previous releases.
3. Create a GitHub Release with a semantic tag such as `v0.1.1`.
4. Attach the APK as a release asset (for example, `SignalMap-0.1.1.apk`).
5. Add release notes. Include `[mandatory]` in the notes to hide the Later button.

The app compares the release tag to its installed version and only offers a newer, non-draft, non-prerelease release containing an APK. Download opens the GitHub APK asset in the browser; Android handles the user-confirmed installation. The app does not silently install updates.

## Build

Open in Android Studio with JDK 17, sync Gradle, then build the APK.

**Signing is essential:** Android only accepts an in-place update when the new APK uses the same application ID and signing certificate. Keep your signing key private and never commit it.

## Current scope

This commit establishes the Android project shell and GitHub update flow. GPS survey capture, WiFi/cellular measurements, map rendering, local survey history and heatmap interpolation are not implemented yet.
