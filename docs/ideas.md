# Ideas and roadmap

Collected with the owner on 2026-12-08. Nothing here is decided until it moves into CLAUDE.md or an
ADR; it is the list to pick from. Every idea keeps Kladde's promises: data stays on the device (or
end-to-end encrypted in sync), no `INTERNET` permission in the app itself, no AI that sends content
anywhere, nothing that reads as medical advice.

## Priorities (owner, 2026-12-08)

1. **Learning**: patterns between fields, found on the device (below).
2. **Self-experiments**: try a change for a while, and see what it did (below).
3. **Photos per day ("highlights")**, and a video or animation made from them, with places, so it also
   works as a travel diary (below).

Also wanted: ratings with the user's own emojis and any number of steps (below). Already on the list
in CLAUDE.md: the home-screen widget, full-text search, the month view.

## Pro and paid features

| Idea | Fits | Notes |
|---|---|---|
| **Hosted sync** | Subscription | Real running costs, so paying is easy to justify. Own storage (WebDAV, Nextcloud, Synology) stays free. Needs sync first; Play "Data safety" likely turns to **Ja**. |
| **Self-experiments** | Pro | Builds on learning; rare elsewhere. |
| **PDF reports** | Pro | E.g. blood pressure for a doctor: table, chart, min/avg/max. Needs charts and two-value data. |
| **Learning / correlations** | Pro (maybe partly free) | The most promising one. Basic charts of one field should stay free. |
| **Yearly / monthly review** | Pro | Screen and PDF, "your 2027 in Kladde". |
| **Photos per day and the video** | Pro, or with hosted sync | Storage and sync size make it expensive on the hosted service. |

Not paid: fields, field types, the day page, routines, reminders, export / import, the widget. More
fields is not a Pro feature (owner).

Open: licence. If Kladde becomes open source and goes to F-Droid, a "Pro" unlock is in practice a
donation, since anyone can build it; hosted sync works either way, as the service is what is paid for.

## Learning: patterns between fields

All on the device, plain statistics that can explain itself; no model, no network.

1. **Everything against everything, also with a lag.** Each pair of day values (fields, routines done
   or skipped, sleep, counts from other apps such as beers) is compared on the same day and with one
   day's lag (beer on day X → sleep in the night after; sport → mood the next day).
   - Numbers and ratings: rank correlation (Spearman).
   - Yes/no, choices, routines: days with vs. days without (difference of medians, Mann–Whitney).
2. **Against chance.** With 20 fields there are hundreds of pairs, and some look striking by chance:
   - at least ~15 days on each side before a pair is looked at,
   - correct for testing many pairs at once (Benjamini–Hochberg false discovery rate),
   - an effect must be large enough to matter, not only "significant".
3. **Weekdays.** Otherwise "less sleep on beer days" is really "Friday": compare within the same
   weekday (or with the weekday as a factor). Later possibly season, and pauses / vacations.
4. **Plain sentences, not numbers:** "On days after 3 or more beers you sleep 40 minutes less on
   average (34 days compared)." A tap shows the days behind it.
5. **Learning from the user:** each finding can be marked interesting / obvious / nonsense; hidden
   ones stay away. Findings are tested again as data comes in ("still true for 2 months"), and ones
   that don't hold fade out.
6. Wording never claims a cause ("goes together with", not "causes"), and nothing reads as a diagnosis.

Needs: a module for it (pure Kotlin, in `core/model` or a new `core/insights`, JVM-tested with made-up
data where the answer is known), and one time series per field and day (day values are that already;
timed entries such as beers are counted per day).

## Self-experiments

"No coffee after 2 pm for two weeks", "sport before work", "no screen after 10 pm".

- The user names the change, the period, and what to watch (sleep, mood, …). Kladde suggests what to
  watch from the fields.
- A routine reminds and ticks it off, so the days the change was kept are known.
- Afterwards: before vs. during, with the same rules against chance as learning, and an honest "too
  few days to tell" when that is the answer.
- Optional: alternate (A/B weeks) instead of before/after, which copes better with trends.
- Pausing an experiment while ill or on vacation (pauses exist already).

## Photos per day ("highlights")

- One or a few photos per day, picked with the system photo picker (no storage permission), shown on
  the day page and the day cards.
- Stored in app-private storage, **encrypted** with the vault key (libsodium secretstream for files, a
  format version and the photo's ID in the header; see `docs/crypto.md` before building), plus a small
  encrypted thumbnail. Never in shared storage, never in the gallery.
- Export: the JSON export references photos; a zip with photos is a separate, explicit choice.
- Sync: photos are large; they need their own upload path and make hosted sync costlier.

**Video / animation:** a month or year as a slideshow: photo, date, the day's mood emoji, maybe a
field or two. Rendered on the device (Media3 Transformer, Apache 2.0, no network), saved through SAF
like an export, only when asked. Plain photos leave the encryption then: say so when saving.

**Places, as a travel diary (owner, 2026-12-08):** a photo (or the day itself) can carry where it was,
so a trip reads as a travel diary: the days of a vacation with their photos and places.

- Where the place comes from:
  - **the photo's own location** (EXIF GPS). The system photo picker strips it by default; reading it
    needs `ACCESS_MEDIA_LOCATION` and the original file (`MediaStore.setRequireOriginal`), asked only
    when the user turns places on.
  - **"here"**: the phone's location when the photo is added (location permission, opt-in, foreground only).
  - **typed by hand**: a place name, always possible, no permission.
- A place is coordinates plus a name. Kladde has no `INTERNET` permission, so no online maps and no
  Android `Geocoder` (it asks a server). Names offline from a bundled list of towns (e.g. GeoNames
  `cities15000`, CC BY 4.0, a few MB), or the name the user types.
- A map without internet: hand coordinates to a map app the user has (`geo:` intent, on tap only), or
  later an offline map. Kladde itself never loads tiles.
- Location is very sensitive: stored encrypted like everything else, stripped from the video and from
  exported photos unless the user keeps it, its own line in the privacy policy, and the Play Console
  data declarations to check.
- Ties in with vacations: a vacation pause (or a `RANGE` "Urlaub") can collect its days, photos and
  places into one trip view, and the video can be made from a trip.

## Ratings with own emojis and any number of steps (owner, 2026-12-08)

Today a rating is 1–5 with a few looks (`RatingStyle`). Wanted: pick a look as now, or set emojis of
one's own, and any number of steps (5 by default).

- `scaleMin` / `scaleMax` exist already; the symbols per step need storing (a column on `trackers`
  with the emoji list, or labels per value like choice options).
- Changing the number of steps of a field that has values: keep the numbers and only re-label, or
  forbid it once used (like the type)? Decide before building.
- Learning compares ratings by rank, so different step counts don't matter there; charts show them on
  their own scale.

## Charts, PDF reports, more data types

- Charts of one field over time first (free), with pauses / vacations / illness as bands behind them.
- **Two values in one entry** (`MULTI_NUMBER`): blood pressure (systolic / diastolic, plus pulse).
- **Entries at a time of day**, several a day: blood pressure morning and evening. Day fields hold one
  value per day; this is the first "real" tracker with timed entries entered in Kladde itself.
- PDF report from that: period, table, chart, min/avg/max; saved through SAF.

## Illness

- "Gesundheit" exists (choice with fixed codes, `TrackerRole.WELLBEING`).
- Next: an illness as a span from–until (`RANGE`), shown as a band behind charts, and "pause routines
  while ill?" with the existing pauses; Kladde can suggest it when "Gesundheit" says knocked out.

## Health Connect: data worth reading

Read-only, opt-in per type, while a day is open (like sleep, ADR 0004). Each type needs its
permission, a sentence in the privacy policy, and the Play Console Health Connect declaration.

| Data (record type) | Why it is interesting | Notes |
|---|---|---|
| **Steps** (`StepsRecord`) | The most common daily number; strong for learning (steps vs. mood / sleep). | Daily sum. |
| **Exercise sessions** (`ExerciseSessionRecord`) | Could tick off a sport routine on its own ("workout logged in Strava → Sport done"). | Type and length; ask before ticking anything off. |
| **Blood pressure** (`BloodPressureRecord`) | Many cuffs (Omron, Withings) write it; the doctor's PDF without typing. | Two values + time, needs `MULTI_NUMBER` and timed entries. |
| **Weight** (`WeightRecord`) | Classic tracker; trend charts. | |
| **Resting heart rate** (`RestingHeartRateRecord`), **heart rate variability** (`HeartRateVariabilityRmssdRecord`) | Good markers for stress, illness coming on, recovery; fit "Befinden" and learning. | Watches only. |
| **Body temperature** (`BodyTemperatureRecord`) | Illness. | |
| **Hydration** (`HydrationRecord`), **nutrition** (`NutritionRecord`, has caffeine) | Coffee and water without typing, if another app logs them. | |
| **Mindfulness** (`MindfulnessSessionRecord`) | Meditation as a routine done. | Newer API level. |
| **Menstruation** (`MenstruationPeriodRecord`, …) | Cycle as a band behind charts; strong for mood correlations. | Very sensitive: separate opt-in and clear wording. |
| **Oxygen saturation, respiratory rate** | Sleep quality and illness. | Watches only; lower priority. |

## Other ideas

- **Widget** (already planned, CLAUDE.md, Diary step 6).
- **Weather app** sending the day's weather through ADX (planned, CLAUDE.md).
- **Review of the day at night**: a gentle evening notification "Wie war dein Tag?" exists through
  routines linked to the day page; a ready-made one at setup could help new users.
- **Quiet reminders** that learn: "you usually log coffee around 9" (on the device only).
