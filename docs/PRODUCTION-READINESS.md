# Relic Mosaic Nonograms — Production Readiness Deep Dive

**Date:** 2026-11-24 · **Reviewed at commit:** `979d7e4` ("clever corner's other creations")
**Scope:** feature completeness, performance, memory, monetisation, compliance, observability, quality engineering, architecture.
**Method:** static read of `app/src/main/**` (210 Kotlin files, ~35k LOC), build config, manifest, assets and content pipeline. No build or device run was part of this pass, so every number marked *(measure)* is a hypothesis with a named way to verify it.

> **Update:** a real-device pass has since been done and several findings below were acted on. What changed and what was actually measured is in [`PERFORMANCE-AND-FIXES.md`](PERFORMANCE-AND-FIXES.md). Where the two disagree, trust that one.

---

## 0. Verdict in one paragraph

This is an unusually well-engineered hobby-scale codebase: the memory policy for artwork is deliberate, R8 is on with honest keep rules, accessibility is designed in rather than bolted on, versioning is automated, and nearly every non-obvious decision carries a comment explaining *why*. The gap between where it is and "production grade" is **not craftsmanship** — it is the ring of things around the code: there is **no revenue path**, **no consent layer**, **no automated test or CI**, **no cloud save**, and **no release keys**. Those five, plus a silent save-wipe bug, are what stand between this build and a Play launch that you would not have to apologise for.

### Scorecard

| Area | Grade | One-line summary |
|---|---|---|
| Code craft & readability | A | Comments explain intent, not syntax. Rare. |
| Architecture | A− | Clean layering, hand-rolled DI that's honest about itself. Two files are too big. |
| Accessibility | A− | Semantics overlay, solid-fill mode, reduced-motion honoured. Single locale. |
| Performance (runtime) | B+ | Thoughtful caches; missing baseline profile and bitmap-config wins. |
| Memory | B+ | Explicit budgets; chrome cache is unbounded and 8888-only. |
| Data integrity | C | Corrupt save = silent total wipe. Write amplification on every tap. |
| Monetisation | D | Ad-free is unbuyable in release; test ad units; fixed-size banners. |
| Compliance / privacy | D | No UMP consent, no analytics opt-in, template backup rules. |
| Observability | C+ | 55 events and Crashlytics, gated — but no perf monitoring, no non-fatals. |
| Test & CI | F | 2 template tests, 0 real ones, no CI, no release checklist automation. |
| Release engineering | B− | Version automation is excellent; no signing config, no CI artifact. |

---

## 1. What is already right (so we don't "fix" it)

Worth naming, because several of these are the exact things a reviewer would otherwise flag:

- **`ArtImageCache`** (`data/art/ArtImageCache.kt`) — one resident full artwork, byte-bounded thumbnail LRU, decode off main thread, nothing ever `recycle()`d. The reasoning in the KDoc is correct.
- **`ChromeImageCache`** — correctly identifies that `painterResource` does not cache bitmaps, and prewarms in tiers.
- **Splash gate** (`MainActivity.keepOnScreenUntil`) — holds until Home is genuinely complete, with a 1.5 s ceiling so it can never hang. Textbook.
- **R8 on, resources shrunk, keep rules minimal and justified** (`proguard-rules.pro`). The Room/WorkManager note is a real-world bug write-up, not cargo cult.
- **Versioning** (`app/build.gradle.kts`) — idempotent post-release bump, config-cache safe, CI override via `-PbuildNumber`.
- **Telemetry gating** derived from the `google-services.json` contents rather than a flag someone must remember to flip.
- **Accessibility**: `BoardSemanticsOverlay`, `solidFillMode`, `rememberMotionEnabled()` honouring `ANIMATOR_DURATION_SCALE` for WCAG 2.2 SC 2.2.2, 521 externalised strings and exactly **one** hardcoded `Text("…")` in the whole app.
- **Monotonic ad-free deadline** keyed to `BOOT_COUNT` — immune to clock tampering. Someone thought about cheaters here; see §4 for where they then stopped.

Keep all of it. The rest of this document is the delta.

---

## 2. P0 — Release blockers

Nothing below is optional for a public Play listing.

### 2.1 Every monetisation key is Google's public test key

| Thing | Where | Current |
|---|---|---|
| AdMob App ID | `AndroidManifest.xml:41` | `ca-app-pub-3940256099942544~…` (Google sample) |
| Banner unit | `ui/common/AdBanner.kt` | test unit |
| Interstitial unit | `ui/common/InterstitialAdController.kt:222` | test unit |
| Rewarded unit | `ui/common/RewardedAdController.kt:251` | test unit |
| Play Games app ID | `res/values/donottranslate.xml:4` | placeholder |
| `google-services.json` | `app/` | `relic-placeholder` |

These are already `TODO(RELEASE-KEYS)`-tagged, which is the right discipline. The missing piece is a **gate**: add a `releaseKeysConfigured` check in `build.gradle.kts` (same shape as `firebaseConfigured`) that **fails `bundleRelease`** if any placeholder is still present. A TODO comment cannot stop a 2 a.m. release; a failing task can.

### 2.2 No consent layer — ads and analytics both

- **Ads**: `play-services-ads` is present; `com.google.android.ump:user-messaging-platform` is not. Serving personalised ads to an EEA/UK user without a TCF consent form breaches AdMob policy and GDPR. Ad serving to EEA traffic may be throttled or blocked outright.
- **Analytics**: `Telemetry.create()` calls `setCollectionEnabled(true)` **unconditionally** the moment a real `google-services.json` lands (`analytics/Telemetry.kt:49`). There is no opt-in, and no opt-out switch anywhere in Settings.
- **Child-directed / ad-content rating**: no `RequestConfiguration` is ever set (`tagForChildDirectedTreatment`, `setMaxAdContentRating`). A mosaic puzzle game will attract a mixed-age audience; Play's Families policy and the Data Safety form will both ask.

**Fix:** a `consent/` package — UMP form on first launch, result feeds *both* the ad request and `setAnalyticsCollectionEnabled`, plus a "Privacy choices" row in Settings that re-opens the form (also a Play requirement once UMP is integrated). The privacy policy in `res/values/legal.xml` already promises more restraint than the code currently delivers; align them.

### 2.3 The ad-free purchase cannot be purchased

`AppContainer.kt:112`:

```kotlin
val purchases: PurchaseGateway =
    if (BuildConfig.DEBUG) SimulatedPurchaseGateway() else UnavailablePurchaseGateway
```

`com.android.billingclient:billing` is not in `libs.versions.toml`. So in release: the paywall renders, the player taps buy, and the gateway fails closed. **The app has an upsell funnel and no till.** Worse, the entitlement is a plain boolean in the save file with no restore path — a reinstall loses a purchase that the player will (correctly) demand back.

**Fix:** Play Billing 7+, one non-consumable product, `queryPurchasesAsync` on every foreground to restore and to revoke refunds, and `acknowledgePurchase` within 72 h or Play auto-refunds. The `PurchaseGateway` seam is already the right shape — this is wiring, not redesign.

### 2.4 Backup rules are untouched Android Studio templates

`res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` are both the generated samples, entirely commented out, while `android:allowBackup="true"`. Consequences:

- The save file (coins, lifetime ledger, `adFreeOwned`, referral state) is cloud-backed-up and device-transferred as plaintext JSON.
- A user with ADB and no root can `bmgr`-round-trip a backup, edit `adFreeOwned: true` and `coins: 999999`, and restore it.
- Restoring onto a second device clones the entitlement.

**Fix:** write real rules. Either exclude the economy fields from backup and treat entitlements as server-of-record (Play Billing is that server), or keep the backup for *progress only* and recompute entitlement from Billing on launch. Also drop a `device-transfer` block in deliberately rather than by omission.

### 2.5 No release signing configuration

`android.buildTypes.release` has no `signingConfig`. Signing is therefore whatever Android Studio's Generate Signed Bundle wizard happened to do on one machine. That is a single-person bus factor on the one artifact you can never re-key.

**Fix:** `signingConfigs.release` reading from `keystore.properties` (git-ignored) with env-var fallback for CI, and Play App Signing enrolled so the upload key is recoverable.

---

## 3. P1 — Data integrity and resilience

### 3.1 A corrupt save silently becomes a brand-new game 

`data/save/GameSave.kt:212`:

```kotlin
override suspend fun readFrom(input: InputStream): GameSaveDto = try {
    json.decodeFromString<GameSaveDto>(input.readBytes().decodeToString())
} catch (_: Exception) {
    defaultValue
}
```

Any read failure — truncated write after a battery kill, a future schema a downgrade cannot parse, a disk error, one unlucky serialization bug — returns a **default save**. The player loses 425 puzzles of progress, their coins, their streak and their ad-free entitlement, and **nobody is told**: not the player, not Crashlytics. It then gets overwritten with the empty save on the very next write, so even forensics are gone.

This is the single highest-severity defect in the codebase, and it is six lines from being fixed:

1. Throw `androidx.datastore.core.CorruptionException` instead of swallowing.
2. Pass a `ReplaceFileCorruptionHandler` to `DataStoreFactory.create` that **copies the bad file to `relic_save.corrupt.json`**, reports a non-fatal to Crashlytics with the exception, and *then* returns the default.
3. Keep a `relic_save.bak` written after each successful completion milestone; prefer it over the default on corruption.
4. Surface "we could not read your progress" to the player instead of pretending they are new.

### 3.2 Write amplification: every single tap rewrites the entire save

`PuzzleViewModel.persist()` (line 412) is called from every mark, every hint application and every stroke (lines 307, 367, 398). Each call does `DataStore.updateData` → re-serialise the **whole** `GameSaveDto` → temp file → fsync → atomic rename.

The whole save includes: every expedition's progress, **every saved board for all 425 puzzles**, the recent-transaction ledger and all preferences. A late-game save is comfortably tens of KB. A fast drag across a 10×10 board can issue a dozen of these in a second. On low-end eMMC that is real I/O contention, real battery, and real flash wear *(measure: `dumpsys diskstats`, or just log serialised byte length at write time)*.

**Fix, cheapest first:**
- **Coalesce**: a `MutableStateFlow<PuzzleSession>` in the VM, `.debounce(400).collect { save }`, plus a guaranteed flush on `onCleared()`, `onStop` and on completion. Marks already live in memory; the disk does not need frame-accurate truth.
- **Split the store**: boards are a different write cadence from preferences and the wallet. Three DataStores (`progress`, `prefs`, `economy`) means a theme toggle stops rewriting 400 boards.
- **Prune**: boards for *restored* plots are dead weight — confirm they're cleared on completion (`completePlot` says it discards the working board; verify the map entry is removed, not blanked).

### 3.3 No cloud save, on a 425-puzzle game

`PlayGamesSignIn` does sign-in **only** — no Saved Games, no achievements, no leaderboards. A player who finishes 300 puzzles and changes phone starts over. Auto Backup is the only safety net and it is (see §2.4) unconfigured and silently lossy.

**Fix:** Play Games Saved Games (the SDK is already in the build) or Firebase Firestore keyed on the Play Games player ID. Add a conflict policy — "highest total restored plots wins" is a defensible one-liner for a single-player game.

### 3.4 The referral economy is client-side and free money

`ReferralResult` has `SELF_REFERRAL` / `ALREADY_REDEEMED`, both enforced purely in the local save. Anyone can type any plausible code and collect; a reinstall resets `referralRedeemed`. There is no Play Install Referrer check and no server. With coins gating expedition unlocks, that is the whole progression bypassed by the share sheet.

**Fix (pick one):** (a) drop the referral feature until there is a backend, (b) move it to Play Install Referrer API so the reward only fires on a genuine attributed install, or (c) cap it hard and accept the leak as marketing spend. Decide deliberately — right now it is (c) by accident.

### 3.5 26 `runCatching`/`catch` sites, none reporting

Grep finds 26 swallowed-exception sites. Many are correct (a prewarm failure *should* be silent). But `CrashReporter` exists and is almost never used for non-fatals. The rule to adopt: **swallowing is fine; swallowing silently is not.** Route every catch through `crashReporter.recordNonFatal(e)` unless you can state why the failure is uninteresting.

---

## 4. P2 — Performance

### 4.1 No baseline profile (biggest single startup win available)

There is a `benchmark` build type, lovingly configured and commented… and **no `:macrobenchmark` module and no `androidx.profileinstaller` dependency**. `settings.gradle.kts` includes `:app` only. So the build type is a measurement rig with nothing attached to it, and every cold start runs interpreted until JIT catches up.

For a Compose-heavy app this is typically **15–30 % off cold start and a visible drop in first-scroll jank** *(measure: `MacrobenchmarkRule` with `StartupTimingMetric`, `CompilationMode.None()` vs `Partial()`)*.

**Fix:** add `:macrobenchmark`, generate a `baseline-prof.txt` covering launch → Home → Map → Puzzle → first marks, add `androidx.profileinstaller`, and while you are there add a `StartupBenchmark` and a `PuzzleScrollBenchmark` so regressions are caught rather than remembered.

### 4.2 Bitmaps are all `ARGB_8888`, including opaque chrome

`ChromeImageCache` keeps **everything** it decodes, forever, with no byte budget — the KDoc itself cites ~24 MiB of frames, and `residentBytes()` exists but nothing enforces a ceiling. Meanwhile `ArtImageCache` hardcodes `inPreferredConfig = ARGB_8888` and a flat 4 MiB thumbnail budget regardless of device class.

Three concrete wins:

1. **Hardware bitmaps for the full artwork.** `ImageDecoder` (API 28; `minSdk` is 26, so guard) with `ALLOCATOR_HARDWARE` moves the 6.3 MiB per artwork **off the Java heap entirely** and skips the upload-to-GPU copy on every draw. Verified safe here: grep finds **zero** `readPixels`/`toPixelMap`/`getPixel` calls, so nothing reads the bitmap back.
2. **`RGB_565` for opaque chrome.** Frames, headers and pathways that have no transparency halve instantly — ~24 MiB becomes ~12 MiB. Verify per-asset; anything with alpha stays 8888.
3. **Size the caches to the device.** `ActivityManager.memoryClass` (or `isLowRamDevice`) should scale `DEFAULT_THUMBNAIL_BUDGET_BYTES` and impose a cap on `ChromeImageCache` — currently a 1 GB Go device and a 16 GB flagship get identical budgets, and only the first one dies.

### 4.3 APK size and content runway

16 MB of `assets/art` (28 WebP, ~1 MB each) for **14 expeditions**. The content model is 425 puzzles across those 14, and the manifest is explicitly designed so that new packs are "a content change, not a code change" — but on the current delivery path, **expedition #30 is a 35 MB app**.

**Fix:** Play Asset Delivery. Put `assets/art` in an `install-time` pack now (zero code change, same install, but it stops counting against the base APK's limits) and move to `on-demand` packs per expedition when the catalogue grows. Also add `androidResources { localeFilters += "en" }` to drop the ~70 unused Material3 translations, and confirm `drawable-nodpi` (1.8 MB) genuinely needs to be dpi-independent.

### 4.4 Startup work that could move off the critical path

`RelicApplication.onCreate` does `AppContainer(this)` → constructs ~18 collaborators → then `playGames.initialize()` synchronously, plus two IO coroutines. `AppContainer.init` then prewarms chrome *and* waits on the catalogue before `homeReady` flips.

That is defensible — it is what buys the "splash straight to a finished Home" feel — but it should be **measured, not assumed**: *(measure: `adb shell am start -W`, plus Perfetto on the benchmark build)*. If cold start on a low-end device exceeds ~1.5 s you are hitting the `SplashCeilingMillis` fallback and the player sees the loading state the design was trying to avoid. Candidates to defer: Play Games init (move to first foreground), `studioApps.refresh()` (Settings-only data, fetched at launch), `AppUpdateCoordinator` construction.

### 4.5 Daily bank: 236 KB parsed in one shot

`content/daily/daily_bank.json` is 236 KB (59 compositions, 289 challenges) and `loadDailyBank()` decodes the lot to serve **one** day. Fine today, linear in content growth. When the bank doubles, split it: a small index (`epochDay → challengeId → file`) plus per-challenge files, same lazy-and-cache shape `bank(expeditionId)` already uses for puzzles.

### 4.6 Smaller performance notes

- `thumbnail()` has no in-flight dedup — two cards requesting the same asset concurrently decode it twice. `ChromeImageCache` already solved this with per-key monitors; the same trick applies.
- `Catalog.expedition(id)` is a linear `firstOrNull` over the expedition list, called from several hot paths including `shelfFor`. 14 entries today, so it does not matter — but it is one `associateBy` from never mattering.
- `ContentRepository.readAsset` reads the whole file to a `String` before parsing. `Json.decodeFromStream` on the `InputStream` halves peak allocation for the 236 KB bank.
- 42 `graphicsLayer`/`drawWithCache` usages suggests the draw layer has had attention; validate with `-PcomposeMetrics` (already wired) that the ~30 skippable composables the stability config targets actually are *(measure: `build/compose-reports/*-composables.txt`)*.

---

## 5. Monetisation — the revenue story has holes

Beyond "billing doesn't exist" (§2.3):

1. **Fixed 320×50 banner.** `AdBanner.kt` hardcodes `AdSize.BANNER` and `.height(50.dp)`. Anchored **adaptive** banners (`getCurrentOrientationAnchoredAdaptiveBannerAdSize`) fill the device width, carry materially higher eCPM, and stop looking like a postage stamp on a tablet. The reserved-slot discipline survives — just reserve the adaptive height instead.
2. **No `AdView.pause()`/`resume()`.** The banner lives across navigation (by design) and is destroyed on release, but it is never paused when the app backgrounds. Minor battery and impression-quality cost.
3. **No `OnPaidEventListener`.** Without it there is no ad revenue in Firebase, which means **no ARPDAU, no LTV, no ROAS** — you cannot tell a good cohort from a bad one, and you cannot run UA. Three lines per ad controller.
4. **Single ad network, no mediation/bidding.** Fine for launch; leaves 20–40 % of ad revenue on the table at scale.
5. **Interstitial pacing has no daily cap and no new-user grace.** `LEVELS_BETWEEN_ADS = 4`, `MIN_GAP_MS = 120_000` and nothing else. Add: no interstitials in the first session (or first 10 puzzles), and a per-day ceiling. D1 retention is worth more than the fourth impression.
6. **One IAP only.** A coin pack and a hint bundle are natural here and the wallet/ledger infrastructure for them is already built.

---

## 6. Feature roadmap (player-facing)

Ordered by value-per-effort as I read it.

| # | Feature | Why | Effort |
|---|---|---|---|
| 1 | **Deep links** (`relic://daily`, `https://…` App Links) | The reminder notification always lands on Home (`NudgeNotifier.openGame()`), never on the dig it nudged about. Also unlocks real referral links and Play UA campaigns. | S |
| 2 | **Cloud save** | See §3.3. The #1 one-star review driver for a 425-puzzle game. | M |
| 3 | **Play Games achievements + leaderboards** | SDK already integrated for sign-in; achievements are configuration plus a few calls, and they feed Play's own recommendation surfaces. | S |
| 4 | **App shortcuts** (`shortcuts.xml`) | Long-press launcher → "Today's Dig" / "Continue expedition". Pure retention, half a day. | S |
| 5 | **Share the finished artwork** | A mosaic reveal is intrinsically shareable; you already have a share sheet for referral codes. Free organic installs. | S |
| 6 | **Stats / personal bests** | Time per puzzle, hints used, perfect solves. The data is already in the session; nothing surfaces it. | M |
| 7 | **Difficulty or board-size variety** | `boardSize` is a single global `10` in the manifest. 15×15 would extend the life of the catalogue enormously. | M |
| 8 | **Daily Dig longevity** | 289 challenges on a `mod`-rotation = silently replaying after ~9.5 months with no acknowledgement. Add an "encore" label, or a generator, or a content cadence. | M |
| 9 | **Home-screen widget** (today's dig + streak) | Streak mechanics exist and are invisible outside the app. | M |
| 10 | **Large-screen / foldable layouts** | No `WindowSizeClass` anywhere; 8 files use `BoxWithConstraints`. Play ranks large-screen quality now, and a tablet showing a 320 px banner and a phone layout is a visible downgrade. | M |
| 11 | **Localisation** | One language, 521 clean externalised strings — the hard part is already done. ES/PT-BR/DE/FR typically move install conversion several points. Add `localeConfig` + per-app language picker. | M |

---

## 7. Accessibility and inclusivity

Genuinely strong — `BoardSemanticsOverlay`, `solidFillMode`, `rememberMotionEnabled()`, `supportsRtl="true"`, 57 `contentDescription`s. Remaining gaps, all small:

- **Verify large font scales (200 %)** on the puzzle header, clue strips and dialogs. Canvas-drawn clue text uses `TextMeasurer` — confirm it scales with `fontScale` rather than being pinned to `dp`.
- **Verify TalkBack can actually solve a puzzle** end to end, not just read it: every cell needs a reachable action and a `stateDescription`.
- **Verify contrast ratios** against WCAG AA (4.5:1 text, 3:1 non-text) for both themes — `Color.kt` is 334 lines of bespoke palette and nothing in the repo asserts contrast.
- **No RTL language ships**, so `supportsRtl` is untested in practice. Pseudo-locale (`ar-XB`) run would confirm.
- `rememberMotionEnabled()` reads the setting once per composition and relies on the activity being recreated when it changes — true for the animation scale, worth a comment-level caveat.

---

## 8. Observability

- **55 analytics events, hand-instrumented screen reporting, Crashlytics breadcrumbs** — a good foundation, better than most indie apps.
- **Missing: Firebase Performance Monitoring.** No cold-start trace, no ANR visibility, no custom trace around puzzle load or artwork decode. You will not know your p90 startup on real hardware.
- **Missing: non-fatal reporting.** See §3.5.
- **Missing: a remote kill switch.** `firebase-config` is *already in the build* for the studio-apps list. Generalise it into a `RemoteFlags` seam and you get: disable interstitials if eCPM collapses, force the update banner, switch off a broken feature — all without a release. Highest leverage-per-line item in this whole document.
- **Missing: release health gates.** Define and watch crash-free users ≥ 99.5 %, ANR rate < 0.47 % (Play's bad-behaviour threshold), cold start p90 < 1.5 s.

---

## 9. Quality engineering and delivery

### 9.1 Zero tests

`app/src/test` and `app/src/androidTest` contain exactly the two Android Studio template files. 35,000 lines of production Kotlin, **nothing asserted**.

*(Noted: the standing preference is no tests while implementation is in flight. This section is the "when you're ready" list, not a request to stop.)*

The highest-value tests, in order, all pure-JVM and fast:

1. **`PuzzleSession` / `Deduction` / `PuzzleMarks.encode|decode`** — the actual game rules, plus the save round-trip that §3.1 can destroy.
2. **`GameSaveDto` migration** — an old-schema JSON fixture must deserialise without data loss. This is the test that would have caught the corruption-wipe.
3. **`CoinEconomy` / `SaveRepository.completePlot`** — idempotency and no double-reward, which the code already claims in comments.
4. **`DailySchedule.challengeIdFor`** — epoch boundaries, clock set backwards, bank growth not reshuffling the past.
5. **`AdFreeRepository` deadline logic** — reboot, clock tamper, expiry.
6. **`InterstitialPolicy.isDue`** — a 5-line pure function guarding your retention.
7. Compose UI tests for the Puzzle screen happy path, and a macrobenchmark (§4.1).

A `jacoco` gate at even 50 % on `domain/` would be meaningful, because `domain/` is where the rules live and it has no Android dependencies at all.

### 9.2 No CI

No `.github/`, no pipeline. Everything — lint, assemble, version bump, signing — depends on one laptop. Minimum viable pipeline:

```
on PR:   ./gradlew lintRelease testDebugUnitTest assembleDebug
on tag:  ./gradlew bundleRelease  (signed from secrets, -PbuildNumber from the run number)
         → upload to Play internal track
```

Also missing: a lint baseline (so new issues are visible against a frozen backlog), dependency update automation (Renovate/Dependabot — note the TOML already carries hand-written "bump this later" comments, which is a job for a robot), and `./gradlew dependencyCheck` or similar for CVEs in the ad/Play SDK tree.

### 9.3 Build hygiene nits

- `gradle.properties` sets only `jvmargs`, configuration-cache and code style. Add `org.gradle.caching=true`, `org.gradle.parallel=true`, and raise `-Xmx` to 4 g for a 210-file Compose module.
- `local.properties` is present and git-ignored — confirm it carries nothing secret, since it is the natural place someone will put the keystore password.
- The **Maven Central mirror quirk** (`repo.maven.apache.org` not resolving on this network; `repo1.maven.org` does, worked around with a throwaway `/tmp` init script) is tribal knowledge that will bite the next person. Write it into the README.

---

## 10. Architecture and maintainability

Good bones. Four observations:

1. **`RelicNavHost.kt` is 857 lines** — well past the 600-line rule and doing three jobs: route graph, ad-overlay policy, and screen-reporting. Split into `RelicNavGraph.kt` (routes), `AdOverlayHost.kt`, `ScreenReporting.kt`. `DailyDigViewModel.kt` (691) deserves the same treatment — the dev-tools and mapping concerns are already in separate files, so the VM itself is carrying state machine *and* reward logic.
2. **`AppContainer` is drifting toward a god object** (~18 collaborators and a startup orchestration `init` block). The manual-DI argument in its KDoc is still correct — do **not** add Hilt for this. But the `init` block's startup sequencing is a separate responsibility: extract a `StartupOrchestrator` that owns `homeReady`.
3. **Two board renderers.** `ui/puzzle/PuzzleBoardDrawing.kt` (669) and `ui/daily/DailyBoardDrawing.kt` + `DailyBoardView.kt`. Worth a deliberate DRY audit: if the clue/cell/grid geometry is duplicated, extract a shared `BoardRenderer` and keep only the genuinely divergent chrome. If they diverge for real design reasons, say so in a comment so the next reader doesn't "fix" it.
4. **Single Gradle module.** At 35k LOC, splitting `:domain` (pure Kotlin, no Android) out would cut incremental build times and make the test story in §9.1 trivially fast. Not urgent; worth doing before the next 10k lines.

---

## 11. Prioritised plan

**Sprint 1 — stop the bleeding (est. 3–5 days)**
1. Fix the silent save wipe: `CorruptionException` + corruption handler + non-fatal + `.bak` (§3.1).
2. Write real backup / data-extraction rules (§2.4).
3. Debounce board persistence (§3.2).
4. Add the release-keys build gate so a placeholder can never ship (§2.1).
5. Release signing config from `keystore.properties` (§2.5).

**Sprint 2 — make launch legal and profitable (est. 1–2 weeks)**
6. UMP consent + analytics opt-in + Settings privacy row (§2.2).
7. Play Billing for ad-free, with restore and acknowledge (§2.3).
8. Adaptive banners + `OnPaidEventListener` + interstitial daily cap (§5).
9. Real AdMob / Play Games / Firebase keys.

**Sprint 3 — make it fast and observable (est. 1–2 weeks)**
10. `:macrobenchmark` module + baseline profile + startup/jank benchmarks (§4.1).
11. Hardware bitmaps for artwork, RGB_565 for opaque chrome, device-class cache budgets (§4.2).
12. Firebase Performance + non-fatals + `RemoteFlags` kill switch (§8).
13. Play Asset Delivery for `assets/art`, `localeFilters += "en"` (§4.3).

**Sprint 4 — keep it that way (est. 1–2 weeks)**
14. Unit tests for `domain/` + the save round-trip; CI on PR; lint baseline; Renovate (§9).
15. Cloud save + Play Games achievements (§3.3, §6).
16. Deep links, app shortcuts, share-the-artwork (§6).

---

## 12. Quick wins — under an hour each

- `org.gradle.caching=true`, `org.gradle.parallel=true`, `-Xmx4g` in `gradle.properties`.
- `androidResources { localeFilters += "en" }` — free APK shrink.
- `associateBy` in `Catalog` to kill the linear `expedition(id)` lookup.
- `Json.decodeFromStream` instead of `readText()` in `ContentRepository`.
- `AdView.pause()`/`resume()` on lifecycle.
- In-flight dedup in `ArtImageCache.thumbnail` (copy the pattern from `ChromeImageCache.decodeOnce`).
- A cap on `ChromeImageCache` resident bytes — `residentBytes()` already exists, nothing reads it.
- Document the `repo1.maven.org` mirror workaround in the README.

---

## 13. Things I could not verify in this pass

Stated plainly so nobody mistakes absence of evidence for evidence of absence:

- **No build or device run.** All performance claims are structural, not measured. Every *(measure)* tag names the tool that would settle it.
- **Remote Config path has never executed** against a real Firebase project (per the existing project notes), so `StudioAppsRepository` fetch/cache behaviour is untested in the wild.
- **Landscape and tablet layouts** were not inspected screen by screen; the absence of `WindowSizeClass` is a code fact, the visual result is not.
- **Contrast ratios and 200 % font scale** need a device and a measuring tool.
- **`tools/puzzlegen`** (8 Python files, including a solver and a verifier) was listed but not reviewed. Given it is the source of all 425 puzzles and 289 daily challenges, it deserves its own pass — a uniqueness/solvability bug there ships as an unsolvable puzzle, which is the worst review a puzzle game can get.
