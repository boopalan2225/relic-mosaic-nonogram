# Ad-free: constraints and mechanics

Two ways to get it. All numbers live in `domain/model/AdFree.kt` (`AdFreePerks`),
`ads/InterstitialPolicy.kt` and `domain/model/Economy.kt`.

## What ads exist

| Ad | Where | Player's choice? |
|---|---|---|
| Banner | Map and puzzle screens only | No |
| Between-levels video | Every 4th finished level (plots and Daily Digs), at least 2 min after any full-screen ad | No |
| Rewarded video | Refill hearts, refill hints, coins, ad-free time | Always |

Example: finish levels 1-3, no ad. Level 4 done, ad. Rewarded ad watched 30s ago, so level 4's ad waits for the next break.

## 1. Purchase (one time)

- **Price:** set in Play Console, never in the app. The button shows whatever Play returns for the player's country (`formattedPrice`), already converted into local currency, with local tax and rounding. If the store hasn't answered, the button says "Go ad-free" with no figure. The `$2.99` constant is the debug simulator's, nothing else.
- Turns off banner and between-levels videos, permanently. The Settings switch is the owner's.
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
- Removes banner and between-levels videos only. Refill waits and the coin stipend stay owner-only.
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
| Rewarded coin ad | 12 coins, max 5 a day |
| Skip the wait, hints (owners only) | 10 coins |
| Skip the wait, hearts (owners only) | 20 coins |
