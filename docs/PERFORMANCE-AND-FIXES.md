# Performance and fixes: what changed, what was measured

Written after the first real-device pass. `PRODUCTION-READINESS.md` is the static
review; this file is the record of what was changed in response and what the
numbers said. Nothing here is committed.

**Test device:** Samsung Galaxy M31s (Exynos 9611, Mali-G72 MP3, Android 12,
1080x2400, 60 Hz). A mid-range phone with few fast cores: a good one to
measure on, because anything that is comfortable here is comfortable
everywhere.

## How the numbers were taken

- **Always the `benchmark` build type**: release code (R8 on), debug signing,
  Google *test* ads. Never `debug` (a debuggable build runs Compose
  noticeably slower, so every figure is pessimistic) and never the real
  release (it would serve live ads to a developer's phone).
- `adb shell dumpsys gfxinfo` for frame counts, jank, percentiles and GPU
  time; `am start -W` for cold start; a Perfetto trace, queried with the
  Python trace processor, for *why* a frame was slow.
- **Run it more than once.** On this phone the GPU clock governor swings:
  identical code and procedure gave 99% janky one run and 4% the next. A
  single run proves nothing here; only large, repeated differences count.
- Overdraw was read with `debug.hwui.overdraw show`.

## Fixed, with evidence

| # | Problem | Evidence | Fix |
|---|---|---|---|
| 1 | **Hardware bitmaps doubled startup.** Introduced earlier as a memory optimisation. | Cold start 1220-1395 ms with, 585-780 ms without, same phone. | `BitmapDecoding` is plain `BitmapFactory` again; the reason is in its KDoc so nobody re-tries it unmeasured. |
| 2 | **Whole map re-recorded on every lamp frame.** One `Canvas` held the artwork, 24 tiles, seams, seals *and* the animated lamp. | Per animated frame: UI-thread draw ~15 ms, render thread ~15 ms, GPU 13-16 ms, 99% janky. | Two layers. The static picture is an **offscreen layer** (a cached texture); only the open plot's lamp is in a small second layer. Janky frames 99% to ~50-60%, slow-UI frames roughly halved. Pixels differ from before by 0.13/255 on average. |
| 3 | **Live `Modifier.blur` on locked thumbnails** (filmstrip and Museum). A GPU `RenderEffect` per card, and a no-op below API 31 anyway. | Present in the map's costly frames; removing it also removes a render pass per card. | Locked art is decoded **tiny** (`LockedThumbnailWidthPx = 40`) and scaled up: soft by construction, free at draw time, same on every API level. |
| 4 | **Overdraw: 3+ opaque full-screen fills under every screen** (window background, NavHost background, destination wrapper, screen ground). | ~80% of Home and ~90% of the map painted 3-4x. | Dropped the window background once Compose has content, and the NavHost shell's `background` (provably covered by the destination wrapper). Home 80% to 17%, map 90% to 38%. |
| 5 | **Beyond-home chrome prewarm competed with the UI.** Two 80-90 ms decodes and the 167 ms GC they provoked landed on the first transition. | Perfetto trace. | `prewarm(..., background = true)` runs that tier at background thread priority and yields between decodes. The Home tier is unchanged: the splash waits for it. |
| 6 | **Crash on Android 8-10 in the adaptive banner** (introduced earlier). `currentWindowMetrics` is API 30+; `minSdk` is 26. | `lintRelease` (`NewApi`). | Uses `Configuration.screenWidthDp`, which is the window width on every supported API. |
| 7 | **Rewarded ads loaded before consent.** The banner and interstitial waited for it; the rewarded unit did not. | Code read. | `ProvideRewardedAds(permitted = ...)`. |

Also done: production AdMob IDs wired **per build type** (see below), a
"watch an ad for coins" offer on both celebrations, Play Billing, UMP consent,
save-corruption recovery, write coalescing, backup rules.

### Ad IDs

`AdIds` in `app/build.gradle.kts` is the one place. `release` serves the
production IDs; `debug` and `benchmark` serve Google's published test IDs.
That is deliberate: tapping a live ad on your own phone is how AdMob accounts
get an invalid-traffic strike. Verified in the merged manifest and
`BuildConfig` of all three variants. `app/.../ads/ad-prod-ids` is now
redundant and can be deleted.

## Measured and left alone

- **Board interaction is fine.** 3 fast drags: 146 frames, 0.7% janky, UI thread
  never slow. The cost is GPU fill, not game logic. Nothing to fix.
- **Idle animation is by design.** Frames per second on a settled map:
  `0 0 0 0 0 19 66 66 39 0 0 0 0 0 23 65 67 36`: a burst of about four
  seconds in every ten, then silence. The shared-beat design works.
- **Shader compilation.** On a cold shader cache the first draw of each effect
  costs 12-37 ms on the render thread, about eight of them in the first
  transition. The driver caches them afterwards. App code does not control
  this; it is a first-session cost.
- **A warm first screen frame is ~75 ms, CPU-bound** (layout ~35, recompose
  ~27). That is the honest cost of composing a full screen cold.

## Not fixed, and why

1. **No recorded baseline profile.** `baseline-prof.txt` is hand-written
   wildcards. With the profile compiled in (`cmd package compile -m
   speed-profile`, which is what a Play install does) cold start was ~550-630
   ms against ~1000-1300 ms uncompiled, so the profile matters. A recorded one
   from a `:macrobenchmark` module walking Home to Map to Puzzle would cut
   first-frame hitches further. This is the next real win.
2. **Debug builds are slow on this phone regardless**: ~6-7 s cold start,
   *including the original commit*. Judge performance on the `benchmark` or a
   release build.
3. **Status bar icons are unreadable over the dark map header** (dark glyphs on
   dark art). Contrast, not performance.
4. **Play Games app ID is still the placeholder.** Sign-in cannot work until it
   is real.
5. **No release signing config**, by request. `assembleRelease` produces
   `app-release-unsigned.apk`.

## Method note for next time

`benchmark` now carries `androidx.compose.runtime:runtime-tracing`, so a
Perfetto trace names composables. R8 strips some trace markers in minified
builds; the names appeared in the warm-state trace but not in every one.
