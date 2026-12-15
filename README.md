# Kladde

A private diary and personal data tracker for Android. Your data stays on your phone: Kladde has
no internet permission, no ads, no analytics, and its database is encrypted.

[Get it on Google Play](https://play.google.com/store/apps/details?id=de.steppicrew.kladde) ·
[Privacy policy](https://steppicrew.github.io/kladde/)

## What it does

- **Day page:** "How was your day?" as a 1–5 rating, the day's text, and fields of your own:
  ratings, numbers, counts (− / +), yes/no, text and choices. Ready-made fields for the day's
  weather, health (how you feel, the illness and its kind) and sleep, and below them what other
  apps sent that day.
- **Routines:** recurring tasks and events ("sport every day at 18:00 except Wednesday"), ticked off
  as done or skipped, with comments, days that can be caught up later, conditions ("not on days
  with …"), single moves and cancellations, pauses and vacations, reminders (several per routine, also days ahead), and an optional local
  calendar.
- **Entries:** one card per day with the rating, the fields, the text, routines and entries from
  other apps.
- **Health Connect (opt-in):** reads last night's sleep and rates it.
- **Other apps:** apps such as Steppi's Beer Counter can write entries into Kladde through
  ADX (App Data Exchange), after you approve each app. Under "Other apps" each app's streams can
  be turned off and its entry types named and given values at any time; amounts show as a daily
  total.
- **Encryption at rest:** a vault key protected by the device, your passphrase and a recovery key;
  the database is encrypted with SQLCipher.
- **Export and import:** everything as one JSON file, password-protected by default.
- 17 languages (German and English written by hand, the rest machine-translated).

Planned: end-to-end encrypted sync, a home-screen widget, charts and correlations, a month view,
search. Ideas not decided yet are collected in [docs/ideas.md](docs/ideas.md).

## Building

Requirements: JDK 21, an Android SDK with `platforms;android-37.2`, and a checkout of ADX next to
this one (`../android-apx`, pulled in as a composite build). ADX is not public yet, so for now Kladde
can only be built by its owner.

```bash
cp .env.sample .env        # set JAVA_HOME, ANDROID_HOME, ADX_DIR (documented in the file)
./gw assembleDebug         # ./gw loads .env and calls ./gradlew
./gw test                  # unit tests
./gw ktlintCheck detekt    # lint
```

Debug builds install next to the Play version as `de.steppicrew.kladde.debug` and draw faint
stripes behind every screen.

## Project layout

| Module | Contents |
|---|---|
| `app/` | App shell, navigation, vault setup and unlock, intro |
| `core/model/` | Pure Kotlin domain model: trackers, routines, recurrence, planning |
| `core/crypto/` | Vault key, passphrase and recovery slots, export encryption (libsodium) |
| `core/data/` | Room on SQLCipher, repositories, export and import |
| `feature/diary/` | Day page, fields, entries |
| `feature/routines/` | Routines, reminders, calendar mirror |
| `integration/adx/` | ADX receiver: approving apps, mapping their entries |

## Documentation

- [docs/crypto.md](docs/crypto.md): encryption formats
- [docs/export.md](docs/export.md): the export file's schema
- [docs/decisions/](docs/decisions/): architecture decisions (ADRs)
- [docs/ideas.md](docs/ideas.md): ideas and roadmap
- [PRIVACY.md](PRIVACY.md): the privacy policy (generated from the app's `privacy.xml`)
- [CLAUDE.md](CLAUDE.md): the detailed design notes and working agreements

## Licence

No licence yet: the source is public to read, but not yet licensed for reuse.
