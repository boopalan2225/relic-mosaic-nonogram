# Ads and ad-free: trigger points, constraints and mechanics

Where every ad can appear, how often a player sees one, and the two ways to turn the automatic ones off. All numbers live in `domain/model/AdFree.kt` (`AdFreePerks`), `ads/InterstitialPolicy.kt` and `domain/model/Economy.kt`.

## What ads exist

Every ad in this doc carries one of three tags, so you can grep for it.

| Tag | Ad | Player's choice? | Switched off by ad-free? |
|---|---|---|---|
| `[BANNER]` | 320x50 strip pinned to the bottom of the screen | No | Yes |
| `[INTERSTITIAL]` | Full-screen video between levels | No | Yes |
| `[REWARDED]` | Full-screen video the player taps for a reward | Always | Partly (see each trigger) |

Example: finish levels 1-3, no ad. Level 4 done, ad. Rewarded ad watched 30s ago, so level 4's ad waits for the next break.

> All three use Google's **test** ad units today (`TODO(RELEASE-KEYS)` in `AdBanner.kt`, `InterstitialAdController.kt`, `RewardedAdController.kt`, plus the App ID in the manifest). Nothing below changes when real keys go in.

## Trigger points

Code paths are relative to `app/src/main/java/com/clevercorner/relic/`.

### `[BANNER]` Banner

**Trigger:** the player is on any screen except Home. There is no per-event trigger. It is one persistent `AdView` (`ui/common/AdBanner.kt`) in an overlay owned by `ui/RelicNavHost.kt`. It stays alive across navigation and fades in and out, so it is **not** rebuilt per screen.

| Screen | Route | `[BANNER]` |
|---|---|---|
| Home | `home` | **No** (`AdFreeRoutes`) |
| Categories | `categories` | Yes |
| Category | `category/{id}` | Yes |
| Museum | `museum` | Yes |
| Exhibit | `exhibit/{id}` | Yes |
| Expedition map | `map/{id}` | Yes |
| Puzzle (plot) | `puzzle/{id}/{plot}` | Yes, **including** the finish celebration, which is an overlay on this screen |
| Expedition complete | `complete/{id}` | Yes |
| Daily Dig | `daily_dig` | Yes, **including** its celebration |
| Daily Calendar | `daily_calendar` | Yes |
| Archive | `archive` | Yes |
| Coins | `coins` | Yes |
| Settings | `settings` | Yes |
| About | `about` | Yes |

Gone when ads are off (ad-free owner with the switch on, or an active time pass). The overlay is then not composed at all.

### `[INTERSTITIAL]` Between-levels video

**Trigger (exact):** the player taps a button on the finish celebration, and a level is due. Only `CompletionCelebration` asks for it (`interstitials.showIfDue(...)`). It never appears mid-puzzle.

| Finish screen | Buttons that can show it | Then goes to |
|---|---|---|
| Plot celebration (`ui/puzzle/PuzzleCelebration.kt`) | "Back to map" | Map |
| Daily Dig celebration (`ui/daily/DailyDigPanels.kt`) | "Done" | Previous screen |
| Daily Dig celebration | "Calendar" | Daily Calendar |

**Counting:** every solved plot and every solved Daily Dig (today's or an archive one) adds 1 to one shared counter (`PlayRun.completed` calls `InterstitialPacer.onLevelCleared`). The counter is saved to disk and only counts while ads are on.

**Due when (`ads/InterstitialPolicy.kt`), all of these:**

1. Counter is **4 or more**. Showing an ad resets it to 0.
2. At least **2 min** since *any* full-screen ad this launch, rewarded ones included. A fresh launch owes no wait.
3. No review prompt is pending (never stack on the rating sheet).
4. An ad is already loaded and the device is online.

Miss any one and the player simply moves on. The counter keeps climbing, so the ad lands at the next finish. The ad never blocks navigation, and a failed or missing ad is silent.

**Does not trigger it:** the system Back gesture, the header back arrow, or leaving the celebration any way other than the buttons above. The level still counts, so the ad is just postponed to the next finish.

### `[REWARDED]` Rewarded video

Never automatic. A dialog or card **offers** it, and an ad only plays on the player's tap. It pays only on the SDK's verified completion. One ad is preloaded in the background, so the offer opens with the ad ready.

| # | Trigger (exact) | Where | Ads per trigger | Reward | Ad-free owner gets |
|---|---|---|---|---|---|
| R1 | Hearts hit 0. The out-of-lives dialog opens **by itself** (it can't be dismissed, only Restart or watch) | Puzzle (`PuzzleScreen`) and Daily Dig (`DailyDigScreen`), via `OutOfLivesDialog` | **1** per refill | Full 3 hearts | 15s wait instead |
| R2 | Player taps **Hint** with 0 hints left (2 free per plot or dig). The dialog can be dismissed | Puzzle (`PuzzleControls`) and Daily Dig, via `OutOfHintsDialog` | **1** per hint | +1 hint | 8s wait instead |
| R3 | Player taps "Watch a rewarded ad" on the card | Coins screen (`ui/coins/CoinsEarnMethods.kt`) | **1** per tap, **max 5 a day** | 12 coins | A daily 36-coin stipend, no ad |
| R4 | Player picks a pack, or taps "next ad" mid-pack, in the ad-free paywall | Paywall, opened from Settings, the timer pill (Home, catalog and Map headers), or the "go ad-free" button in R1 and R2 | **1 / 2 / 3** (Small / Medium / Large) | 10 min per ad, plus pack bonus | Can't earn passes |

The paywall and the dialogs are not ads themselves. Opening one shows nothing until the player taps watch.

## How many ads does the player see in a flow?

Assumes ads on, fresh counter, no full-screen ad this launch. `N` is the number of plots finished back to back from the map.

| Flow | `[BANNER]` | `[INTERSTITIAL]` | `[REWARDED]` |
|---|---|---|---|
| Open the app, stay on Home | 0 | 0 | 0 |
| Home, Map, solve 1 plot, back on Map | on 3 screen visits (Map, Puzzle, Map) | 0 | 0 |
| Same, 4 plots in a row | on 9 screen visits | **1**, at "Back to map" after plot 4 | 0 |
| Same, 8 plots in a row | on 17 screen visits | **2**, after plot 4 and plot 8 | 0 |
| Any `N` plots from the map | `1 + 2N` screen visits | `floor(N / 4)` at most | 0 |
| Home, Daily Dig, solve, Done | 1 screen visit, then Home has none | counts toward the shared 4 | 0 |
| Same, via Calendar | 2 screen visits | same | 0 |
| 2 plots + 2 Daily Digs, any order | n/a | **1**. Plots and digs share one counter | 0 |
| Lose all hearts, watch to refill | no change | no change | **1** (R1), only on tap |
| Lose all hearts 3 times in one plot | no change | no change | up to **3**, one per refill (R1) |
| Use up 2 hints, ask for a 3rd | no change | no change | **1** per extra hint (R2) |
| Coins screen, farm coins | no change | no change | up to **5** a day (R3) |
| Earn a Large time pass | no change | no change | **3** (R4), then banner and interstitial pause |

`[BANNER]` counts are **screen visits with the banner showing**, not impressions. It is one live view, and how often AdMob refreshes it is set in the AdMob console, not in the code.

`[INTERSTITIAL]` counts are a ceiling. The 2 min breather or a recent `[REWARDED]` ad can push one to the next finish. Leaving through Back skips it once, but it isn't lost.

Example: a fast player clears plots 1-4 in a minute and sees the ad. Plots 5-8 take 90s more, so plot 8 lands inside the 2 min breather. That ad waits and fires on the first finish after the breather.

## 1. Purchase (one time)

- **Price:** set in Play Console, never in the app. The button shows whatever Play returns for the player's country (`formattedPrice`), already converted into local currency, with local tax and rounding. If the store hasn't answered, the button says "Go ad-free" with no figure. The `$2.99` constant is the debug simulator's, nothing else.
- Turns off `[BANNER]` and `[INTERSTITIAL]`, permanently. The Settings switch is the owner's.
- Refills cost a short wait instead of an ad: **15s hearts, 8s hints**. "Skip the wait" costs coins (see Reference numbers). This is the **only** place coins buy a refill: a player on ads can refill only by watching an ad, or by going ad-free. There is deliberately no "use coins instead" fallback when an ad fails to load, because airplane mode would turn it into a free bypass.
- **36 coins a day** (claimable once per game-day).
- Unlocks no content, puzzles or expeditions. Never pay-to-win.
- Revoked (refund or failed store sync): ads come back.

## 2. Time pass (earned by watching rewarded ads)

| Pack | Ads | Minutes |
|---|---|---|
| Small | 1 | 10 |
| Medium | 2 | 25 |
| Large | 3 | 40 |

- Each ad pays 10 min immediately; the bonus arrives when the pack is finished. Quitting halfway keeps what was earned.
- **Cap 3h banked.** Packs that don't fully fit are greyed out.
- Removes `[BANNER]` and `[INTERSTITIAL]` only. Refill waits and the coin stipend stay owner-only.
- Owners can't earn passes.

Example: 2h50m banked. Small (10 min) fits. Medium (25 min) is greyed out.

## Why the time can't be cheated

- Measured on the phone's monotonic clock (`elapsedRealtime`), not the calendar. Changing date, time zone or auto-time does nothing.
- Keeps running while the app is closed or killed. Nothing runs in the background.
- **A reboot ends the pass.** Deliberate: it closes the restart-for-a-fresh-clock loophole. Unknown boot id means ads, never free time.
- Expiry writes to the save, which brings the banner back and shows "time is up" once.

## Economics (the ceiling)

One rewarded ad must never pay for more ad-free play than it earns. An hour of play is about 50 banners plus 6 videos, so one rewarded ad covers about 13.6 min. Packs pay 10 / 12.5 / 13.3 min per ad. Margins are about 27% / 8% / 2% for someone playing every minute.

**Unverified:** the ad value ratios are industry typicals, not our AdMob numbers. Redo the sum with real data before changing any pack.

## Reference numbers

| Item | Value |
|---|---|
| Interstitial rhythm | Every 4th finished level |
| Interstitial breather | 2 min after any full-screen ad |
| Free hearts per plot or dig | 3 |
| Free hints per plot or dig | 2 |
| Rewarded coin ad | 12 coins, max 5 a day |
| Skip the wait, hints (owners only) | 10 coins |
| Skip the wait, hearts (owners only) | 20 coins |
