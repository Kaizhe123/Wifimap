# WiFiMap

Native Android app for collecting GPS-tagged WiFi and mobile-network signal measurements.

[![Android debug build](https://github.com/Kaizhe123/Wifimap/actions/workflows/android.yml/badge.svg)](https://github.com/Kaizhe123/Wifimap/actions/workflows/android.yml)
[![Latest release](https://img.shields.io/github/v/release/Kaizhe123/Wifimap?display_name=tag&sort=semver)](https://github.com/Kaizhe123/Wifimap/releases/latest)

## Current features

- Start/stop a walking survey. While active and the app remains open, it captures a point at the selected 3, 5, or 10 second interval (default 5 seconds).
- Custom Android launcher icon: white Wi-Fi symbol on a solid black background.
- In-app settings for English or Simplified Chinese, White/Black/Ocean appearance themes, and survey sampling interval. Preferences are saved locally on the phone.
- GPS-style walking view: shows the recorded route, highlights the latest saved position with a blue phone-direction arrow, and reads the phone's compass heading when the device has a rotation sensor.
- Each signal point is labelled with its measured strength in dBm; the matching heatmap colour is shown around the point. The map displays up to the latest 80 signal points to keep the route readable.
- GPS coordinates and reported location accuracy.
- Connected WiFi RSSI (dBm) and link speed. The app does not save WiFi name, BSSID, or password, and does not scan nearby access points.
- Optional cellular signal reading (dBm) and radio technology label on Android 10 and newer.
- Survey points saved in a local SQLite database on the phone. No account or backend is used for survey data.

The map is a GPS-based walking view, not a street/building map. It draws the recorded path and a soft heatmap around samples with a WiFi or cellular signal reading. The blue arrow marks the latest saved GPS point and points toward the direction the phone is facing, based on its compass sensor; it is not a prediction of walking direction. Point labels show the selected signal reading in dBm. No floor plan, camera, map imagery, or maps API key is required. Signal colour thresholds are approximate and are intended for comparing readings within a survey, not as a universal coverage guarantee.

**Privacy:** the app does not collect or save an IP address, WiFi name, BSSID, or password. GPS and signal samples are saved locally on the device and are not uploaded. Location sampling runs only while the user has started a survey and the app is open; stop the survey to end sampling.

Cellular readings can be unavailable on some devices, SIMs, or network states. Different cellular radio technologies use different signal measurements, so their dBm values should not be treated as perfectly interchangeable.

## Get a test APK

Every push to `main` builds the APK and automatically publishes a GitHub Release with a versioned APK asset and SHA-256 checksum. The Actions artifact is also kept for 14 days as a backup.

1. Open [Releases](https://github.com/Kaizhe123/Wifimap/releases).
2. Open the latest WiFiMap release.
3. Download the versioned `.apk` asset and install it on your Android phone.

The Actions artifact is retained as a backup download for 14 days.

## In-app updates

[Download the latest public APK](https://github.com/Kaizhe123/Wifimap/releases/latest)

WiFiMap checks GitHub Releases and can download a newer APK directly inside the app, show download progress, and hand the APK to Android Package Installer. Android still requires the user to approve installation; WiFiMap cannot silently install itself on a normal, non-rooted phone. The app requests permission to install packages from WiFiMap and uses Android FileProvider to share the downloaded APK securely. The download is stored temporarily in the app cache.

Every successful workflow build now publishes a public GitHub Release with a direct APK asset. WiFiMap can download that APK inside the app, show progress, and open Android Package Installer. It no longer needs to send you to the Actions page for normal updates. The SHA-256 checksum is attached to the release for independent verification.

**Important: stable signing is required for seamless updates.** Add these four repository Actions secrets once: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`. They must all refer to the same keystore for every build. Without them, GitHub Actions falls back to its temporary debug key; Android may reject an update because the signature differs. Never commit the keystore or its passwords to the repository.

## Build locally

- Android Studio
- JDK 17
- Android SDK Platform 35

Run `gradle assembleDebug` from the repository root, or open the project in Android Studio.

## Status

Implemented: local GPS/signal capture, optional cellular reading, configurable walking survey sampling, GPS-style route view with compass heading and per-point dBm labels, English/Simplified Chinese settings, selectable appearance themes, local SQLite history, and automatic versioned GitHub Releases with direct APK assets.

Still to build: a real street/building basemap, interpolated heatmap surfaces, CSV export, and further device testing.

## Links

- [GitHub Actions builds](https://github.com/Kaizhe123/Wifimap/actions)
- [Latest public download](https://github.com/Kaizhe123/Wifimap/releases/latest)
- [Source code](https://github.com/Kaizhe123/Wifimap)


The Android debug APK is built automatically on every push to `main`. Check the repository's **Actions** tab for the latest successful `signal-map-debug-apk` artifact.
