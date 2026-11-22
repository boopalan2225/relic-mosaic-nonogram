# Reminders: messages and frequency

Local only: no server, no FCM. One alarm, decided when it fires.
Code: `domain/nudge/NudgePolicy.kt` (rules), `res/values/nudges.xml` (words).

## Frequency

| Rule | Value |
|---|---|
| Max per day | 1 (20h minimum gap) |
| Time of day | The hour the player last left the app, clamped to 10:00-20:00 |
| Allowed window | 09:00-21:30 only, even if Android delivers late |
| After leaving | Silent for the first 4h |
| Comeback ladder | 3 rungs: 1, 3, 7 days away. Then silence until the player returns |
| While the app is open | No alarm exists |
| Unread reminder | Removes itself after 20h |

Opening the app resets the ladder. Skipped rungs are spent, not queued:
away 10 days = one message, never a burst.

## Scenarios and messages

Checked in this order. The first match wins. Each kind has 3 wordings, rotated so
the same one never shows twice in a row. `N` = streak days, *Expedition* = the
current expedition's name (body only, titles get cut off).

### 1. Streak saver
**When:** daily streak of 2+ days, today's Daily Dig not done. Uses no ladder rung.

| Title | Message |
|---|---|
| Your N-day streak is sweating | Today's Daily Dig is still sealed and the streak keeps checking the clock. One quick dig calms it down. |
| N days in a row. Don't fumble it! | Today's tablet takes a few minutes. Your streak would really rather not become a museum exhibit. |
| Breaking news: a tablet was found | Today's Daily Dig is open. Crack it before midnight and your N-day streak lives to dig another day. |

### 2. Rung 1: away 1+ day (pick by progress)

**Almost there:** current expedition 70% or more restored.

| Title | Message |
|---|---|
| So close you can taste the dust | *Expedition* is almost restored. The last plots are staring at you like a dog by the front door. |
| The finish line has a welcome mat | A few plots left on *Expedition*, then you get to say "I restored that" at parties. Everyone will be thrilled. |
| Don't leave it half dug! | *Expedition* is nearly whole. Archaeologists hate a cliffhanger almost as much as you do. |

**Unfinished dig:** expedition under way, under 70%.

| Title | Message |
|---|---|
| Your brush filed a missing-person report | *Expedition* is right where you left it. A few squares and a new piece of the picture appears. |
| Plot twist: there's another plot | A few minutes of digging could uncover more of *Expedition*. Pun fully intended. |
| The sand is whispering your name | Okay, it's mostly whispering "more squares". Every plot you restore uncovers a bit more of *Expedition*. |

**Fresh start:** nothing restored yet.

| Title | Message |
|---|---|
| Your first relic is getting impatient | It's been buried for 2,000 years, so it can wait a little longer. But a few squares would make its day. |
| Ever excavated anything? | No experience needed. Grab a brush and uncover your first piece of hidden art. |
| Psst... there's art under all that dust | Fill in a few squares and watch it appear. Weirdly satisfying. Slightly addictive. |

### 3. Rung 2: away 3+ days (dusty)

| Title | Message |
|---|---|
| Your dig site is gathering dust | Dust is the one thing archaeologists actually fight. A few minutes of brushing sorts it out. |
| The sand never sleeps | Your expedition is right where you left it, collecting a fine layer of drama. Quick dig? |
| Your tools miss you | The brushes are lonely and the squares are getting restless. Come say hi? |

### 4. Rung 3: away 7+ days (farewell, the last one)

After this there are no more alarms until the player returns.

| Title | Message |
|---|---|
| The tent flap is always open | We'll stop knocking now. Your dig site and your progress will be here whenever you're ready. |
| Last note from the dig site | No more pings, promise. Your progress is safe and the squares will wait. They're very, very patient. |
| Until the next expedition | We'll keep quiet from here. Your relics aren't going anywhere. That's kind of their whole thing. |

Voice: cheeky dig-site colleague. The joke is on the dust and the squares, never on the player.

## Example week

Player leaves at 19:40 on Monday and never returns.

| Day | Result |
|---|---|
| Tue 19:40 | Rung 1, e.g. "Your brush filed a missing-person report" |
| Wed | Silent |
| Thu 19:40 | Rung 2, e.g. "The sand never sleeps" |
| Fri to Sun | Silent |
| Mon 19:40 | Rung 3, e.g. "Until the next expedition". No more alarms |

Other cases:

- **Streak:** 3-day streak, skips Tuesday's dig. At their usual hour: "Your 3-day streak is sweating".
- **Long gap:** phone off for 10 days. One farewell, not three messages.
- **Just left:** leaves at 07:00, so the habit time is clamped up to 10:00 (3h later). Silent (under 4h), rescheduled for tomorrow.
- **Late delivery:** Android delays the alarm to 02:00. Skipped, rescheduled.

## Permission and control

- Android 13+: asked once, on a later launch, after the first restored plot. Never mid-play.
- Settings > Notifications > Dig reminders switch. Shows off if Android blocks it.
- Debug builds: Settings > Developer Tools > Preview a reminder cycles every line.
