# Signal Map

Native Android app for collecting GPS-tagged WiFi and mobile-network signal measurements.

[![Android debug build](https://github.com/Kaizhe123/Wifimap/actions/workflows/android.yml/badge.svg)](https://github.com/Kaizhe123/Wifimap/actions/workflows/android.yml)
[![Latest release](https://img.shields.io/github/v/release/Kaizhe123/Wifimap?display_name=tag&sort=semver)](https://github.com/Kaizhe123/Wifimap/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Kaizhe123/Wifimap/total)](https://github.com/Kaizhe123/Wifimap/releases)

## Current features

- Manual **Record point** capture: one GPS position and the signal readings available at that moment.
- Location coordinates and reported accuracy.
- Connected WiFi RSSI (dBm) and link speed. The app does not save the WiFi name, BSSID, or password, and it does not scan nearby access points.
- Optional cellular signal reading (dBm) and radio technology label on Android 10 and newer. Grant the Phone permission to enable it.
- Survey points saved in a local SQLite database on the phone. No account or backend is used for survey data.
- GitHub Releases update check on launch and when requested manually.

Location is only collected when the user taps **Record point**. The app does not collect in the background. Approximate location is accepted, but precise location is recommended for mapping. Cellular readings can be unavailable on some devices, SIMs, or network states. Different cellular radio technologies use different signal measurements, so their dBm values should not be treated as perfectly interchangeable.

## Get a test APK

Every push to `main` triggers the **Android debug APK** workflow.

1. Open the [Actions page](https://github.com/Kaizhe123/Wifimap/actions).
2. Open the latest successful **Android debug APK** run.
3. Under **Artifacts**, download `signal-map-debug-apk`.
4. Extract the ZIP and install `app-debug.apk` on your Android phone.

This is a debug-signed test build, not a public release. The first install may require Android to allow installation from the app you used to open the APK. Debug APK signing is not suitable for publishing updates to users.

## Public releases and in-app updates

**[Download the latest public APK](https://github.com/Kaizhe123/Wifimap/releases/latest)**

The public download link becomes usable after a signed APK is uploaded to a GitHub Release.

To publish a public version:

1. Increase `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Build a release APK and sign it with the same private signing key used for previous public versions.
3. Create a GitHub Release with a version tag such as `v0.2.1`.
4. Attach the APK as a release asset, for example `SignalMap-0.2.1.apk`.
5. Add release notes. Include `[mandatory]` if the app should mark the update as mandatory.

The app checks `https://api.github.com/repos/Kaizhe123/Wifimap/releases/latest`, compares the release tag with the installed version, and offers the APK asset. Android handles the installation confirmation; the app does not install updates silently.

**Keep the signing key and passwords private. Never commit them to this repository.**

## Build locally

- Android Studio
- JDK 17
- Android SDK Platform 35
- Gradle 8.9

Run `gradle assembleDebug` from the repository root, or open the project in Android Studio and build the debug APK.

## Status

Implemented:
- Native Android app shell and GitHub update checker.
- Runtime location permission flow.
- GPS point capture while the app is in use.
- Connected WiFi RSSI and link-speed capture.
- Optional cellular signal capture.
- Local SQLite survey history.
- GitHub Actions debug APK build artifact.

Still to build:
- Map display with saved measurement points.
- WiFi and cellular heatmap layers and interpolation.
- Survey export (for example CSV).
- Device testing and fixes based on real readings.

## Links

- [GitHub Actions builds](https://github.com/Kaizhe123/Wifimap/actions)
- [Latest public download](https://github.com/Kaizhe123/Wifimap/releases/latest)
- [All releases](https://github.com/Kaizhe123/Wifimap/releases)
- [Source code](https://github.com/Kaizhe123/Wifimap)
