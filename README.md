# Signal Map

Native Android app project for GPS-tagged WiFi and mobile-network signal surveys.

[![Latest release](https://img.shields.io/github/v/release/Kaizhe123/Wifimap?display_name=tag&sort=semver)](https://github.com/Kaizhe123/Wifimap/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Kaizhe123/Wifimap/total)](https://github.com/Kaizhe123/Wifimap/releases)

## Download

**[Download the latest Android APK](https://github.com/Kaizhe123/Wifimap/releases/latest)**

Open the latest release and download the APK listed under **Assets**. Older versions are available on the [Releases page](https://github.com/Kaizhe123/Wifimap/releases).

> The download link becomes usable after an APK has been built and uploaded to a GitHub Release.

## Version updates

The app checks this public GitHub endpoint when it launches and when the user taps **Check for updates**:

`https://api.github.com/repos/Kaizhe123/Wifimap/releases/latest`

To publish a new version:

1. Increase `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Build and sign the APK with the same signing key used for previous releases.
3. Create a GitHub Release with a version tag, such as `v0.1.1`.
4. Attach the APK as a release asset, for example `SignalMap-0.1.1.apk`.
5. Add release notes describing the changes. Include `[mandatory]` in the release notes if the update should be marked mandatory by the app.

The app compares the release tag with its installed version and offers a newer, non-draft, non-prerelease release when it contains an APK. Choosing **Download update** opens the APK asset in the browser. Android then handles installation and asks the user to confirm; the app does not install updates silently.

## Build

1. Open the project in Android Studio.
2. Use JDK 17 and sync Gradle.
3. Build the APK from the Android Studio Build menu.

### Signing

Android only allows an existing app to be updated in place when the new APK has the same application ID and signing certificate. Keep the signing key and passwords private. **Never commit them to this repository.**

## Current implementation status

Implemented:
- Native Android project shell using Jetpack Compose.
- GitHub Releases update check on launch and on manual request.
- In-app update notice with release notes and APK download link.

Not implemented yet:
- GPS survey capture.
- WiFi and cellular signal measurements.
- Map rendering.
- Local survey history.
- Heatmap generation and interpolation.

## Links

- [Latest download](https://github.com/Kaizhe123/Wifimap/releases/latest)
- [All releases and version history](https://github.com/Kaizhe123/Wifimap/releases)
- [Source code](https://github.com/Kaizhe123/Wifimap)
