# FAST APP 1.2.0

FAST APP is a native Kotlin + Jetpack Compose device-health assistant for Android 8.0+ (API 26+). It retains the existing application ID, `com.fastapp.assistant`, and its app launcher, favorites, shortcuts, profiles, diagnostics, privacy review, and Android settings links.

## What this update adds

- Dark and light themes, Personal and Professional modes, a graphical performance gauge, and a five-destination navigation bar.
- A transparent performance score when at least two measured signals are available. It is the equally weighted mean of RAM headroom, storage headroom, and Android thermal-state scores. The detailed report shows each component and confidence; the score is omitted when data is insufficient.
- A local, rule-based assistant that cites measured RAM, storage, battery-level, and thermal readings and labels Android data it cannot access. It does not use a remote AI service.
- Optional app-activity history for launcher-visible apps after the user grants Usage Access in Android settings. The timeline is limited to Android-reported foreground use and last-used time.
- Sensitive permission review, explanations, Android app-settings shortcuts, local diagnostic history, user-confirmed monitoring pause, and PDF export through Android's document picker.
- Separate core, privacy, app-intelligence, assistant, diagnostics, and report packages. Internal APIs are versioned in `AppConfig`; see [architecture notes](docs/architecture.md).
- FAST AI foundation: an offline/hybrid routing contract, allowlisted Android settings actions, private local conversation/memory storage encrypted with Android Keystore-backed AES-GCM, foreground speech input via the installed Android recognition service, and text-to-speech. Users explicitly save, edit, or delete memory; existing device answers remain local deterministic rules.

## Android privacy and data limits

- App discovery is limited to launcher-visible packages. Sensitive permission status is a declared/granted-permission review, not evidence that an app is currently using that permission.
- Cross-app camera, microphone, and location access history remains in Android's Privacy Dashboard. Usage Access is optional and user-granted.
- Android does not provide ordinary apps universal access to per-app battery consumption, private crash logs, CPU load, app cache contents, storage health, or background task internals. FAST APP links to system controls where possible and labels unavailable data.
- FAST APP cannot silently force-stop another app, clear its cache, uninstall it, or bypass Android confirmation. Use the Android app-info screen for controls offered by the device.
- FAST APP does not run a background service. Device readings refresh every 15 seconds only while the app is in the foreground; Emergency Stop pauses those refreshes.
- Diagnostic snapshots and history remain on-device. PDF creation uses Android's document picker. The existing Google Mobile Ads SDK still requests ads; this project uses Google's demo test IDs and does not send diagnostic readings to the ads SDK. Production release still needs the publisher's own AdMob IDs, consent flow, privacy policy, and Play Data safety disclosures.
- FAST AI cloud generation is not active until a secure backend is configured and reviewed. Hybrid mode currently stays local and explains the fallback; no provider credentials or conversations are sent to a server. Speech recognition behavior/data handling depends on the Android speech service; FAST APP requests audio only after the user continues through disclosure and permission. It does not record in the background. Generative offline models, background automation, Feature Builder and Feature Update Center are not implemented in this milestone.

## Build and tests

Use Android Studio (Hedgehog or newer), Java 17, and Android SDK platform/build tools 35:

```sh
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Release builds are unsigned; an in-place update requires the same signing key as the installed production app. See [the build workflow](../.github/workflows/android.yml) for CI validation and artifact upload.

## Compatibility

- `minSdk 26`, `targetSdk 35`, `compileSdk 35`; app ID is unchanged.
- Usage Access is a special settings grant and is never enabled silently.
- Feature/API registry version 1; diagnostic-history schema version 2.
