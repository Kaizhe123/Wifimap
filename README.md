# WiFiMap

Native Android app for collecting GPS-tagged WiFi and mobile-network signal measurements.

[![Android debug build](https://github.com/Kaizhe123/Wifimap/actions/workflows/android.yml/badge.svg)](https://github.com/Kaizhe123/Wifimap/actions/workflows/android.yml)
[![Latest release](https://img.shields.io/github/v/release/Kaizhe123/Wifimap?display_name=tag&sort=semver)](https://github.com/Kaizhe123/Wifimap/releases/latest)

## Current features

- Start/stop a walking survey. While active and the app remains open, it captures a point at the selected 3, 5, or 10 second interval (default 5 seconds).
- Custom Android launcher icon: white Wi-Fi symbol on a solid black background.
- In-app settings for English or Simplified Chinese, White/Black/Ocean appearance themes, and survey sampling interval. Preferences are saved locally on the phone.
- Route-based GPS signal heatmap: connects recorded walking samples into a path and blends translucent green/yellow/orange/red signal-strength zones around each reading. The route is scaled to preserve approximate real-world proportions; no floor plan is required.
- GPS coordinates and reported location accuracy.
- Connected WiFi RSSI (dBm) and link speed. The app does not save WiFi name, BSSID, or password, and does not scan nearby access points.
- Optional cellular signal reading (dBm) and radio technology label on Android 10 and newer.
- Survey points saved in a local SQLite database on the phone. No account or backend is used for survey data.

The map is a relative GPS walking-route view, not a street/building map. It draws the recorded path and a soft heatmap around samples with a WiFi or cellular signal reading. No floor plan, camera, map imagery, or maps API key is required. Signal colour thresholds are approximate and are intended for comparing readings within a survey, not as a universal coverage guarantee.

**Privacy:** the app does not collect or save an IP address, WiFi name, BSSID, or password. GPS and signal samples are saved locally on the device and are not uploaded. Location sampling runs only while the user has started a survey and the app is open; stop the survey to end sampling.

Cellular readings can be unavailable on some devices, SIMs, or network states. Different cellular radio technologies use different signal measurements, so their dBm values should not be treated as perfectly interchangeable.

## Get a test APK

Every push to `main` triggers the **Android debug APK** workflow.

1. Open the [Actions page](https://github.com/Kaizhe123/Wifimap/actions).
2. Open the latest successful **Android debug APK** run.
3. Under **Artifacts**, download `signal-map-debug-apk`.
4. Extract the ZIP and install `app-debug.apk` on your Android phone.

This is a debug-signed test build, not a public release. Android may ask to allow installation from the app used to open the APK.

## Public releases and in-app updates

[Download the latest public APK](https://github.com/Kaizhe123/Wifimap/releases/latest)

The in-app checker now checks both newer tagged GitHub Releases (when an APK is attached) and the latest successful GitHub Actions build. For an Actions build, tap **Download update**, download the `signal-map-debug-apk` artifact from the build page, extract the ZIP, and install `app-debug.apk`. Actions artifacts expire after 14 days. Android will ask you to approve installation; the app does not silently install updates. Keep signing keys and passwords private; never commit them to this repository.

## Build locally

- Android Studio
- JDK 17
- Android SDK Platform 35

Run `gradle assembleDebug` from the repository root, or open the project in Android Studio.

## Status

Implemented: local GPS/signal capture, optional cellular reading, configurable walking survey sampling, route-based GPS signal heatmap, English/Simplified Chinese settings, selectable appearance themes, local SQLite history, and GitHub Actions debug APK builds.

Still to build: a real street/building basemap, interpolated heatmap surfaces, CSV export, and further device testing.

## Links

- [GitHub Actions builds](https://github.com/Kaizhe123/Wifimap/actions)
- [Latest public download](https://github.com/Kaizhe123/Wifimap/releases/latest)
- [Source code](https://github.com/Kaizhe123/Wifimap)
