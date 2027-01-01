# The Bar Mitzvah app on the new reader (design)

A design, agreed with the maintainer on 2027-01-01, for moving the `barMitzvah` flavor of
`:ZehutYosef` from its Java screens to the Compose reader of the `sidur` flavor. It is milestone 2
of `phase-3-design.md` section 12, and completes decision D9 there.

**Status:** built, in review: jgindin/zehut-yosef#50 and jgindin/zmanim#215 to #223, one PR per
task of `barmitzvah-cutover-implementation.md`, where each task's status note says what differs
from this design.

## Why

The Bar Mitzvah app ("Eli's Bar Mitzvah", `com.gindin.barmitzvah`) is published on Google Play.
People use it every day for the prayers it has: Mincha, Arvit, Birkat Hamazon and Me'en Shalosh.
It is a stripped-down version of the full siddur. Its Java screens and their rules (`DoWeSay`) are
the old implementation; the reader now has all four prayers, converted from the same book as the
sidur app, with the day rules in `:PrayerEngine`. Moving the app to the reader gives its users the
reader's text, rules and settings, and lets the old screens go, instead of converting them to
Kotlin in Phase 4b.

## Goals

- The Bar Mitzvah app opens straight into the reader and offers exactly its four prayers.
- It stays the same app on Play: same application id, name, icon and signing key, so it installs
  as an update.
- Its users keep their saved choices: font, font size, keep screen on and full screen.
- It behaves as the sidur app does for daily use: the Hebrew date follows sunset from the device's
  approximate location, and it opens on the prayer for the time of day.
- The old Java prayer screens, `DoWeSay` and their text assets are deleted, from both flavors.

## Non-goals

- Any prayer beyond the four. The Bar Mitzvah app gains Shacharit only if that is decided later.
- A new look for the reader. The app uses the reader as it is, with its own name, icon and colors.
- Changes to the sidur app's behavior, beyond the reader code moving to where both flavors build
  it and the old screens going away.

## Anti-goals

- **The rest of the siddur ships in this app.** The sidur app has never been published; its full
  text must not reach the public inside the Bar Mitzvah app, even hidden.
- **An upgrade loses a user's choices** or crashes on their saved settings.
- **The Play update is blocked** by a permission the store listing does not declare.

## Approaches

### Where the smaller book comes from

1. **The converter writes a second book (chosen).** The private repository's contents table gets a
   column naming the books each row belongs to; the converter writes the Bar Mitzvah book beside
   the full one, holding only its prayers and the sections that lead to them. The Bar Mitzvah
   build bundles that book. Only this keeps the rest of the text out of the app.
2. The app filters the full book. Simplest, but the full text would be in every download.
3. The Gradle build filters the full book. Keeps the text out too, but puts knowledge of the
   book's structure into the public build scripts, which the converter already has.

### How the two flavors share the reader

1. **The reader moves to the code both flavors build (chosen).** `src/sidur/kotlin`, its
   resources, tests and on-device tests move to `src/main` (and `src/test`, `src/androidTest`).
   Each flavor keeps only what differs: name, icon, colors, About text, and which book it bundles.
   The old Java screens go in the same move.
2. The Bar Mitzvah flavor also builds `src/sidur`. Fewer files move, but the folder names stop
   saying what belongs to whom, and the old screens linger.

## The design

### What the user sees

- **On launch:** the reader, under the app's own name and icon, opened on the prayer for the time
  of day (the service times of `DayProvider`): Mincha or Arvit. Before Mincha Gedola, when
  Shacharit would apply, it opens on Arvit's place as it does for any prayer the book lacks; see
  "Left to the builder".
- **The drawer:** Today lists Mincha and Arvit, then "Blessings on Food", which lists Birkat
  Hamazon and Me'en Shalosh. The book has only these, so there is nothing else to list.
- **Settings:** the reader's settings screen, unchanged, plus an About row (see below).
- **Location:** asked for once, as in the sidur app (approximate only).
- **Colors:** the reader's theme, with the app's purple in place of the sidur app's colors.

### Carrying the saved settings over

The old app keeps its choices in the default shared preferences under `pref_font_choice`,
`pref_font_size`, `pref_keep_screen_on` and `pref_full_screen_on`. The reader keeps its own in
`reader_settings`. On the first launch after the update, before the reader reads its settings, a
one-time step copies each old choice into the reader's settings and records that it ran, so it
never runs again:

| Old choice | Old default | Reader setting |
|---|---|---|
| `pref_font_choice` (`font_shlomo`, `font_taamey_frank`, `font_taamey_david`, `font_taamey_ashkenaz`) | `font_taamey_david` | the same font |
| `pref_font_size` (10 to 36, in sp) | 14 | text scale = size / 14 (0.71 to 2.57) |
| `pref_keep_screen_on` | on | keep screen on |
| `pref_full_screen_on` | on | focus mode, which hides the system bars (and turns on Do Not Disturb only once the user grants that access) |

The old app never applied full screen (the code behind it is commented out), so its users have
always seen the system bars. The maintainer chose to carry it into focus mode anyway: it is what
the old choice asked for, and focus mode is what the reader offers for reading without
distraction. Focus mode is in the Bar Mitzvah app's settings either way.

The step carries the choice the user saw: a value they never changed carries the old app's
default, so a user who never opened the settings still sees Taamey David, and gets focus mode. A value
the step cannot read (an unknown font id, a size that is not a number) is skipped, and the reader's
default applies. The old preferences are left in place, so a downgrade still finds them.

Upgrade tests cover it, in the way the Zmanim app's do: fixtures of the old preferences, written
by the released Java code's keys and values on invented choices, read by the new step.

### The largest text size

The reader's largest text scale rises from 2.0 to 2.6, so the old app's largest size (36, a scale
of 2.57) carries over exactly. This is a reader change, in its own PR before the carry-over: the
sidur app's text-size slider reaches further, and every scale a user has already saved in the
sidur app (0.7 to 2.0) stays as it is, which a test pins.

### About

The reader's settings gain an About row that opens the existing About screen (`About.java`, built
with AboutLibraries), so the licenses of the fonts and libraries stay one tap away in both
flavors. Converting that screen to Compose is left to Phase 4b.

### The book

- **Private repository:** `contents.tsv` gets a column listing the books each row belongs to
  (`sidur`, `barMitzvah`). The converter writes `generated/` as now for the sidur book, and
  `generated/barMitzvah/` for the Bar Mitzvah book: its `book.json` holds only the sections on the
  way to its prayers, and the directory holds only those prayers' files. Ids are the same in both
  books.
- **Public repository:** `zmanimSiddurBook()` (`SiddurBook.kt`) gives each flavor its book: the
  `sidur` variants from `<textDir>/generated/`, the `barMitzvah` variants from
  `<textDir>/generated/barMitzvah/`, and both from `sample-book/` when the property is not set.
  `checkSiddurTextSource` guards the `barMitzvah` release as it guards the sidur one.
- **The sample book** stays one book; the Bar Mitzvah variants' tests use it as the sidur ones do.

### The Play update

- The reader asks for approximate location and offers Do Not Disturb access. The Bar Mitzvah app
  declares neither today, so its Play data-safety form must declare approximate location (used on
  the device only, not collected or shared) before the update is uploaded. Do Not Disturb access
  is not a data type.
- `versionCode` continues from the Bar Mitzvah app's counter (`ZehutYosef/version.properties`).

### What goes

From `src/main`: `ZehutYosefActivity` (and the stray `ZehutYosefActivity.java.orig`), `Section`,
`LoadSectionTextTask`, `FontInfo`, `settings/Settings` and `res/xml/preferences.xml`, the
`tefilla/` and `berachot/` Java packages (`DoWeSay` with them), and `assets/tefilla/` and
`assets/berachot/`, with the resources and tests only they use. `About.java` stays. The old
preference keys stay readable by the carry-over step.

## Constraints

- AGENTS.md's rules apply: one purpose per PR, tests first and mutation-checked, ktfmt and detekt,
  `checkNewApi`, no real text in the public repository or its tests.
- The application id, signing key alias (`zehutyosef`) and launcher icon of `barMitzvah` do not
  change.
- `minSdk` 24: the carry-over step and everything the reader already does must work there.

## Decided

- The book comes from the converter as a second book (approach 1 above).
- The reader moves to the code both flavors build (approach 1 above).
- The app asks for location and follows the sidur app's daily behavior, since people use it daily.
- Only the four prayers. The old Me'en Shalosh screen's extra passage (the blessings for
  miscellaneous foods and the one said after them) is already part of the new Me'en Shalosh.
- The old full-screen choice carries into focus mode.
- The reader's largest text scale rises to 2.6, keeping the sidur app's saved sizes.

## My calls (for the maintainer to check)

- Font size maps by dividing by the old default (14), so a user on the old default lands on the
  reader's default size.
- The old default font (Taamey David) carries over for users who never chose one, rather than the
  reader's default (Taamey Frank).
- About stays the existing Java screen, opened from the reader's settings.
- The old preferences are kept after the carry-over.

## Left to the builder

- The PR split and order (the reader move, the book split, the carry-over, the cut-over itself,
  the deletions), keeping each PR whole and reviewable.
- What the reader opens on when the time of day calls for a service the book lacks (Shacharit in
  the Bar Mitzvah app), as long as it opens on one of its prayers.
- How the flavor's purple enters the reader's theme.
