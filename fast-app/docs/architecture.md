# Architecture and module guide

FAST APP is a single Android application module with feature-oriented Kotlin packages. This keeps the APK and existing application ID stable while isolating device access and domain logic. The packages are not separate Gradle subprojects yet.

## Modules

| Package / file | Responsibility | Extension point |
| --- | --- | --- |
| `com.fastapp.assistant` (`MainActivity.kt`) | Compose navigation, dashboards, settings and lifecycle-bound UI | Add a screen and route from the primary navigation or dashboard shortcuts |
| `core` | `DeviceSnapshot`, Android-backed snapshot reader, app configuration, feature registry | Add a nullable measured field and record its data source/availability |
| `privacy` | Sensitive declared-permission catalog and granted-state reader | Add a permission definition with a plain-language purpose and sensitivity class |
| `appintelligence` | Optional Usage Access check and last-24-hour foreground-use aggregates | Add Android-supported per-app information only after checking the relevant system grant |
| `assistant` | Local question-to-answer rules using a supplied snapshot | Add deterministic rules that distinguish facts from unavailable data |
| `diagnostics` | Performance score, local SQLite history and device findings | Add measured, version-compatible inputs and a focused unit test |
| `reports` | Local multipage PDF generation | Extend report sections using available data; do not make unsupported claims |

`FeatureRegistry` lists feature keys; `AppConfig.INTERNAL_API_VERSION` versions internal feature contracts. `AppConfig` also owns the sampling interval and history cap. Keep module data local and pass immutable snapshots into domain logic rather than reading Android services from UI components.

## FAST AI foundation

`assistant.ai` defines provider-neutral request/response provenance, explicit offline/hybrid/cloud routing decisions, and an allowlist of Android settings actions. Hybrid routing refuses cloud use unless consent, connectivity, and a configured provider are all present. The app currently has no configured cloud endpoint; in this state, responses remain local and the UI says so.

`assistant.memory.PrivateAiStore` is a separate SQLite database and does not alter diagnostic-history schema v2 or existing preferences. Conversation titles, messages, and user-approved memory content are encrypted with AES-GCM using an Android Keystore key before persistence. The current UI supports local text conversations and explicit save/edit/delete of memory. It does not infer or automatically save personal details. A small, deterministic word-overlap matcher can surface user-saved memories relevant to a question; matches are labelled in the response and remain on-device. This is lexical matching, not semantic or generative memory, and no memory is sent to a cloud provider.

The initial settings action allowlist contains only Android storage, battery, and privacy settings screens. Actions require a confirmation dialog and open Android settings; they do not silently change system settings. This registry is not a shell-command or arbitrary tool execution interface.

The current conversation UI uses the deterministic local assistant and supports foreground speech recognition through the installed Android service after disclosure and runtime permission, plus foreground text-to-speech. The OS speech service may have its own network/data handling; FAST APP does not claim that recognition is offline. Speech capability must be tested on-device.

Cloud generation, provider deployment/authentication, optional generative offline inference, automated background tasks, signed feature manifests, and app/model update delivery remain future milestones. Their contracts must not be presented as working features until implemented and tested.

### Experimental local-model readiness

The assistant reports device API level, supported ABIs, Android-reported total/available RAM, free app-data storage, logical processor count, and thermal status where Android exposes it. This is diagnostic information only: CPU acceleration capabilities and inference performance are not established by ABI/core-count inspection.

`assistant.ai.LocalModelReadiness` validates manifest shape and HTTPS URLs, checks the exact file length and SHA-256 by streaming the file, binds the verification result to those file metadata, then checks runtime/API/ABI and resource requirements and Android thermal state. A matching checksum proves file integrity against the supplied checksum; it does not prove publisher identity, model provenance, or license applicability. Those still require independent review of the publisher's repository and license before a production manifest is trusted. The runtime has no native library configured in this milestone, so no model is downloadable, loadable, or used in conversations; the deterministic assistant remains the only response engine.

`assistant.ai.AiModelProvider` is the provider-neutral interface for runtime availability, loading a checksum-verified local artifact, cancellable streaming generation via coroutine `Flow`, explicit generation failure events, and unload. No llama.cpp implementation or native dependency is present yet. The upstream llama.cpp Android sample targets API 33+, while upstream's cross-compile instructions document API 28. Neither proves compatibility with FAST APP's minSdk 26; an API 26 NDK build and runtime/device test are required before selecting a supported minimum.

There is no attached Android device or `adb` in the current development environment. Device-specific ABI, RAM, free storage, CPU/runtime compatibility, battery impact, token speed, and thermal behavior therefore remain unmeasured. The official `llama.cpp` Android sample currently declares API 33 and above, while FAST APP supports API 26; runtime integration requires its own compatibility build and device validation before enabling inference.

## Data flow and storage

`DeviceMetricsReader` samples public Android APIs on demand while the activity is foregrounded. `DeviceSnapshot` uses explicit availability for battery, RAM, storage, and thermal data. `PerformanceScore` consumes only the measured RAM, free-storage, and Android thermal signals. The assistant consumes the same snapshot and does not have a network client.

`DiagnosticHistory` writes only timestamp, optional score, RAM percentage, storage percentage, optional battery level, and thermal code to `fast_app_history.db` (schema version 2); it retains at most `AppConfig.HISTORY_LIMIT` records. The strict-review app watch list and favorites are stored locally in `SharedPreferences`. PDF output is written only to a URI chosen by the user.

## Score contract

Every available component contributes equally:

- RAM headroom: `100 - measured RAM in-use percentage`.
- Storage headroom: 100 at 20% or more free; linearly reduced through the 10% and 5% thresholds; below 5%, score is 8 times the integer free percentage.
- Thermal state: Android `NONE`/`LIGHT` = 100, `MODERATE` = 80, `SEVERE` = 55, `CRITICAL` = 30, and emergency/shutdown = 10.

The score is the integer mean of available component scores. It is not shown with fewer than two components. Confidence reports whether two or all three signals contributed. Battery level and CPU model are not treated as performance scores.

## Android limitations and permissions

The manifest requests network state and internet access for the existing advertising SDK and declares `PACKAGE_USAGE_STATS` for the optional Usage Access feature. The latter requires a separate explicit user grant in Android settings. No usage grant is requested at runtime or silently enabled.

Ordinary Android apps cannot universally read other apps' private activity, battery attribution, cache, storage health, crashes, or current permission-use events. Device-specific settings shortcuts are the supported control path. Do not add a claim or data field unless it is backed by an API available at the device's Android version.

## Reliability and testing

Add pure score/assistant tests to `app/src/test`; use Android instrumentation only for behavior that requires a real framework or device. SQLite uses the platform helper. PDF creation uses `PdfDocument` and Android's document-provider contract. The app has no background service; periodic snapshot work is tied to the activity lifecycle and can be paused from Emergency Stop.

There is no remote crash-reporting backend. Errors while exporting a PDF are written to Android's local log and surfaced to the user. Never include permission lists or private device readings in remote analytics or ad requests.
