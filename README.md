# Relic: Mosaic Nonograms

An Android nonogram (picross) puzzle game built with Kotlin and Jetpack Compose. Each **Expedition** breaks a historical mosaic or mural into linked nonogram plots—solving puzzles restores patches of the artwork until the full relic is uncovered and displayed in the **Museum**.

---

## Features

- **Expedition Mode:** 14 expeditions across 6 themed categories (*Roman Mosaics*, *Egyptian Murals*, *Ancient Vessels*, *Ships & Harbors*, *East Asian Mosaics*, and *Indian Temples*), where each solved nonogram plot reveals a section of a larger artwork.
- **Daily Dig & Calendar:** Daily nonogram challenges with streak tracking, calendar history, and dedicated daily session persistence.
- **Nonogram Gameplay:**
  - Tap-and-drag fill/cross strokes with responsive board gestures.
  - Deduction-based hints, lives system, and optional rewarded-ad refills.
  - Interactive tutorial and completion celebrations.
- **Coin Economy:** Earn coins by restoring puzzle patches and spend them to unlock locked expeditions early (or unlock them free by completing preceding expeditions).
- **Museum & Archive:** Browse restored exhibits and revisit completed expeditions.
- **Offline-First Persistence:** Atomic `DataStore` + `kotlinx.serialization` save storage with throttled writes and save recovery.
- **Google Play & Monetization Integrations:**
  - Google Play Billing one-time **Ad-Free** purchase entitlement sync.
  - AdMob banner, paced interstitial, and rewarded ads with Google UMP (GDPR/TCF) consent management.
  - Play Games Services v2 automatic sign-in, Play In-App Review, and Play In-App Updates.
  - Firebase Analytics, Crashlytics, and Remote Config (gated by `google-services.json`).

---

## Tech Stack

| Area | Technology |
| --- | --- |
| Language & Build | Kotlin `2.4.21`, Android Gradle Plugin `9.5.2`, Java 11 |
| UI | Jetpack Compose (BOM `2026.11.01`), Material 3, Navigation Compose |
| State & Concurrency | Lifecycle ViewModel Compose, Kotlin Coroutines |
| Persistence & Serialization | AndroidX DataStore, `kotlinx.serialization` JSON |
| Image Loading | Coil 3 (`coil-compose`, `coil-network-okhttp`) |
| Monetization & Consent | Google Mobile Ads (AdMob), Play Billing `9.1.0`, Google UMP |
| Play Services & Firebase | Play Games v2, Play Review, Play App Update, Firebase BOM `35.2.0` |
| SDK Targets | `minSdk 26`, `targetSdk 37`, `compileSdk 37.1` |

---

## Project Structure

```text
app/src/main/
├── assets/
│   ├── content/          # manifest.json, expedition puzzles, and daily puzzle bank
│   ├── art/              # Mosaic artwork assets
│   └── fonts/            # Bundled typography
└── java/com/clevercorner/relic/
    ├── ads/              # Interstitial pacing and ad policy
    ├── analytics/        # Analytics events, Firebase tracker, Crashlytics breadcrumbs
    ├── consent/          # Google UMP consent manager
    ├── crash/            # Crash reporting abstraction
    ├── data/
    │   ├── art/          # Bitmap decoding, memory budget, image caches
    │   ├── content/      # Manifest & puzzle content repository
    │   ├── games/        # Play Games v2 sign-in
    │   ├── purchase/     # Play Billing gateway & entitlement sync
    │   ├── save/         # DataStore repositories, recovery, wallet, preferences
    │   └── studio/       # Remote Config studio apps parser
    ├── domain/
    │   ├── art/          # Tile geometry
    │   ├── daily/        # Daily challenge schedule, streaks, session logic
    │   ├── model/        # Core models (Expedition, Economy, Progress, AdFree)
    │   ├── nudge/        # Reminder nudge policy
    │   └── puzzle/       # Nonogram board, strokes, deduction, session state
    ├── nudge/            # Notification reminders
    ├── review/           # Play In-App Review launcher
    ├── update/           # Play In-App Update coordinator
    └── ui/
        ├── adfree/       # Ad-free upsell UI
        ├── catalog/      # Categories, Museum, Archive, Expedition complete screens
        ├── coins/        # Coin purse & unlock flow
        ├── common/       # Shared dialogs, ad banner, interstitial controller
        ├── daily/        # Daily Dig & Daily Calendar screens
        ├── home/         # Home screen
        ├── map/          # Expedition map & filmstrip
        ├── puzzle/       # Nonogram board canvas, controls, hints, celebrations
        ├── settings/     # Settings, About, Legal, Developer Tools (debug only)
        ├── theme/        # Colors, typography, theme
        ├── tutorial/     # Interactive tutorial
        └── update/       # In-app update banners
tools/
├── check-secrets.sh      # Secret scanning helper
└── puzzlegen/            # Puzzle generation tooling
```

---

## Getting Started

### Prerequisites

- Android Studio (with JDK 11+ and Android SDK 37.1 installed)
- Gradle wrapper (`./gradlew`)

### Build & Run

Debug builds install side-by-side (`com.clevercorner.relic.debug`), use Google's test AdMob IDs, and disable Crashlytics mapping uploads:

```bash
./gradlew assembleDebug
```

Run unit tests:

```bash
./gradlew testDebugUnitTest
```

### Build Variants

- **`debug`**: `com.clevercorner.relic.debug` — uses test ad IDs and enables Developer Tools in Settings.
- **`benchmark`**: `com.clevercorner.relic.benchmark` — R8-minified profileable build with test ad IDs for performance profiling.
- **`release`**: `com.clevercorner.relic` — R8-minified, resource-shrunk, and uses production AdMob IDs.

### Versioning & Release Signing

- **Versioning** is managed in `version.properties` (`versionName` and `buildNumber`). Successful `assembleRelease` / `bundleRelease` builds automatically increment `buildNumber` unless `-PbuildNumber=N` is passed. Check the current version with:
  ```bash
  ./gradlew printVersion
  ```
- **Signing**: Copy `keystore.properties.template` to `keystore.properties` (gitignored) and provide your upload keystore path and credentials, or supply `RELIC_KEYSTORE_FILE`, `RELIC_KEYSTORE_PASSWORD`, `RELIC_KEY_ALIAS`, and `RELIC_KEY_PASSWORD` via environment variables.
- **Firebase**: Telemetry is automatically gated on `app/google-services.json`. A real `google-services.json` activates Analytics, Crashlytics, and Remote Config; the placeholder config keeps telemetry disabled.

