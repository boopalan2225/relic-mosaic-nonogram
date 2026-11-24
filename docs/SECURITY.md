# Security

A review of the whole app, and what it changed. Three statements worth
making up front, because they are the ones that surprised me:

- **No secret has ever been committed to this repository.** The full history
  was scanned for Google API keys, PEM private keys and keystores. Nothing.
  The `google-services.json` in the tree is a deliberate placeholder and the
  AdMob IDs are public by design (every APK carries them in the clear).
- **The application code was already in good shape.** Logging is compiled out
  of release, `PendingIntent`s are immutable, the one broadcast receiver is
  not exported, remote JSON is validated before it reaches an `Intent` or an
  image loader, and Android Lint reports zero Security-category issues.
- **The gaps were in what did not exist yet.** There was no release signing
  config, no network policy, and nothing stopping the keystore from being
  committed on the day it is finally created. Those three are now closed.

---

## What changed

### 1. Release signing, and where the passwords live

Before: `app/build.gradle.kts` had no `signingConfigs` block at all. A release
build produced an unsigned APK, and the obvious thing for a hurried future
person to do about that is `signingConfig = signingConfigs.getByName("debug")`
— which produces an artifact that looks fine, installs fine, and can never be
uploaded to the listing.

Now: `release` signs from secrets resolved in this order.

| Source | Used by | In git? |
| --- | --- | --- |
| `RELIC_KEYSTORE_FILE` + three siblings, from the environment | CI | no |
| `/keystore.properties` | a developer machine | no, ignored |
| neither | anyone without the key | n/a — build is **unsigned** |

The unsigned fallback is the deliberate part. A missing keystore must fail at
install time, loudly, rather than quietly degrade to the wrong key.

Signing uses **v2 and v3 only**. v1 (JAR signing) is off: `minSdk` is 26, so
every device that can run this app verifies v2 or better, and v1 is the scheme
the Janus-class attacks target.

Supplying `RELIC_KEYSTORE_FILE` without its three companions is a
configuration-time failure with the missing name in the message, not a
confusing one at packaging time.

**Verified end to end** against a throwaway keystore: file path signs, the
environment overrides the file, an incomplete file fails with the right
message, and no keystore yields `app-release-unsigned.apk`. `apksigner verify`
confirms v2 and v3 true, v1 false.

> One keytool trap, now written into the template: modern keytool writes
> **PKCS12**, which cannot store a key password that differs from the store
> password. Set them to the same value. Differing ones fail with
> `Given final block not properly padded`, which is the least helpful way any
> tool has ever said "wrong password".

### 2. Network policy — `res/xml/network_security_config.xml`

Two rules, both things Android would otherwise get wrong here:

- **Cleartext HTTP is refused.** Android defaults to this for apps targeting
  API 28+, but on API 26 and 27 devices the default is resolved at runtime and
  comes out *true*. `minSdk` is 26, so those devices exist. Nothing in this app
  requests an `http://` URL today; the rule is so nothing ever starts.
- **Trust anchors are system-only.** The real reason the file exists. An
  mitmproxy certificate installed on a device cannot read the ad, Firebase or
  Remote Config traffic, so it cannot be used to forge the response behind an
  ad reward or a config value. `debug-overrides` puts user CAs back for
  debuggable builds, and the platform ignores that block entirely in release —
  so traffic inspection on a dev build stays possible without weakening what
  ships.

The trade: a third-party ad creative served over `http://` now fails to load
on API 26–27 instead of rendering. If AdMob fill ever drops on exactly those
two API levels, this is the suspect. It is still the right way round.

### 3. A guard against the leak that has not happened yet

`.gitignore` now blocks `*.jks`, `*.keystore`, `*.p12`, `*.pfx`,
`keystore.properties` and `*service-account*.json`.

`tools/check-secrets.sh` scans staged files (or the whole tree) for keystores
by name, PEM private keys, live-looking `AIzaSy…` keys and assigned signing
passwords. Install it where it belongs:

```sh
ln -sf ../../tools/check-secrets.sh .git/hooks/pre-commit
```

`.gitignore` protects against the file you *expected* to be ignored. The hook
protects against `git add -f`, a renamed keystore, and a key pasted into a
file that was already tracked. Deleting a leaked key in a later commit does
not help: the object stays in history and in every clone that already pulled.

---

## Reviewed and found sound

| Area | Finding |
| --- | --- |
| Committed secrets | None, in the tree or in history. |
| Release logging | `AppLog` is `inline` + `BuildConfig.DEBUG`; R8 deletes the calls. |
| `PendingIntent` | Both are `FLAG_IMMUTABLE`. |
| Exported components | Only `MainActivity` (launcher). `NudgeReceiver` is not exported. |
| Deep links | None declared, so no unvalidated inbound URI surface. |
| Remote JSON → `Intent` | `studio_apps` package ids must match a strict Java-identifier regex before reaching a `market://` link. |
| Remote JSON → image loader | `iconUrl` is dropped unless it starts with `https://`. |
| Save corruption | Throws `CorruptionException` and quarantines, rather than silently resetting progress. |
| Backup scope | Allowlist of one file. The ads SDK's prefs and WorkManager DB stay on-device. |
| Ad consent | UMP gathers consent before ads load; `RequestConfiguration` sets child-directed false and max rating T. |
| Analytics | Off in the manifest, enabled at runtime only when a real Firebase project is configured. |
| R8 | On, with a minimal rule set — no blanket `-keep` undoing it. |
| Lint | Zero findings in the Security category. |

---

## Accepted risks, with reasons

**The save file is plain JSON, and coins can be edited.** It lives in
app-private storage, so this needs root or a backup round-trip. The thing that
would actually cost money — the ad-free entitlement — is *not* trusted from
disk: `PlayBillingGateway` asks Play on launch and the store's answer wins, so
a backup edited to claim ad-free is corrected rather than honoured. Coins buy
hints in a single-player offline puzzle game; a player who cheats them has
only spoiled their own game. Encrypting or HMAC-ing the save would add a key
that ships inside the same APK, which is theatre, not security.

**Purchases are not verified against a server.** There is no server. Play
Billing's own `queryPurchasesAsync` is the check, and defeating it needs a
patched Play Store on a rooted device. The honest fix is a backend, and a
backend is a larger commitment than this product currently has.

**Dependencies are current, and that is a thing to keep true.** Every
version in `libs.versions.toml` was at its latest stable as of 2026-11-24,
along with AGP, Kotlin and the Gradle wrapper. Dependency currency is a
security property, and the gap only ever widens on its own -- re-run the
audit before each release rather than once a year.

One upgrade note that is itself a security control: the Gradle wrapper now
pins `distributionSha256Sum`. It did not before, which meant the build
would have accepted any bytes served at the distribution URL.

---

## Still needs a human

These cannot be done from the repository.

1. **Create the upload keystore**, then back it up somewhere that is neither
   this machine nor this repo. Instructions are in
   `keystore.properties.template`. Lose it and you cannot update the listing
   again without a Play key-reset request, which takes days and requires the
   key to be *lost* rather than leaked.
2. **Enrol in Play App Signing** so Google holds the app signing key and the
   local keystore is only the upload key. It turns "catastrophe" into
   "paperwork".
3. **Restrict the Firebase API key** when the real `google-services.json`
   lands. In Google Cloud Console → Credentials, restrict the Android key to
   the package name `com.clevercorner.relic` *and* the release SHA-256
   fingerprint, and restrict it to only the APIs the app actually calls. The
   key is not a secret — it ships in every APK — but an unrestricted one can
   be lifted and billed to your project.
4. **Replace the Play Games app ID** in `res/values/donottranslate.xml`. It is
   still `000000000000`, so sign-in does nothing.
5. **Install the pre-commit hook** (one line, above). A guard nobody installed
   is a guard nobody has.
