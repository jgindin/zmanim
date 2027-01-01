# The Bar Mitzvah app on the new reader: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The `barMitzvah` flavor launches the Compose reader with a book of only Mincha, Arvit,
Birkat Hamazon and Me'en Shalosh, keeps its users' settings, and the old Java prayer screens are
gone from both flavors.

**Architecture:** The converter (private repository) writes a second, smaller book. The reader code
moves from `src/sidur` to `src/main` so both flavors build it; each flavor keeps its identity
resources and gets its own book from `SiddurBook.kt`. A one-time step in the reader copies the old
app's four preferences into the reader's settings.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Android Gradle plugin flavors, Robolectric,
Roborazzi, the converter (Kotlin/JVM, private repository), jj.

**Spec:** `docs/modernization/phase3/barmitzvah-cutover-design.md`

## Global Constraints

- The `barMitzvah` application id stays `com.gindin.barmitzvah`, signing alias `zehutyosef`,
  launcher icon `@mipmap/eli_bar_mitzvah`, name "Eli's Bar Mitzvah".
- The Bar Mitzvah book holds only Mincha, Arvit, Birkat Hamazon and Me'en Shalosh; no other text of
  the siddur is bundled in the `barMitzvah` app, in any variant that uses the real text.
- `minSdk` 24; `checkNewApi`, ktfmt, detekt pass; every new test is mutation-checked.
- No real siddur text in the public repository, its tests or its screenshots: tests read
  `ZehutYosef/sample-book/` only.
- One purpose per PR, in the task order below; tasks 3 and 9 each start with a rename-only or
  delete-only commit where the task says so.
- The reader's text scale range becomes 0.7 to 2.6; saved scales from 0.7 to 2.0 are kept as saved.

## Review Focus

- **A fresh install of the new Bar Mitzvah app** (no old app before it) must get the reader's
  defaults (Taamey Frank, scale 1.0, focus mode off), not the old app's. Test in task 5.
- **An upgrade from an old app whose user never opened its settings** (no old keys stored) must get
  the old defaults: Taamey David, scale 1.0, keep screen on, focus mode on. Test in task 5.
- **A corrupt old value** (`pref_font_size` = "big", an unknown font id) is skipped, and the rest
  still carry. Test in task 5.
- **The carry-over runs once:** a second launch after the user changes a setting in the reader
  keeps the reader's value. Test in task 5.
- **A link in the Bar Mitzvah book to a prayer it lacks** must not open nothing: it becomes plain
  text. Test in task 2.

---

### Task 1: The reader's largest text scale is 2.6 (public)

**Status:** built in #215. The slider's step count is rounded, not truncated: the range in floats is
a hair under a whole number of steps, which put the slider's 100% stop at 1.008.

**Files:**
- Modify: `ZehutYosef/src/sidur/kotlin/com/gindin/zehutyosef/settings/ReaderSettings.kt`
  (`MAX_TEXT_SCALE`)
- Test: `ZehutYosef/src/testSidur/kotlin/com/gindin/zehutyosef/settings/UT_ReaderSettings.kt`
- Screenshots: `SettingsScreenSnapshotTest` goldens, only if the slider's drawing changes.

**Interfaces:**
- Produces: `MAX_TEXT_SCALE = 2.6f` (task 5 relies on scales up to 36 / 14).

- [ ] **Step 1: Write the failing tests** in `UT_ReaderSettings`:
  `aScaleUpToTwoPointSixIsKept` (set 2.57 → `style.value.textScale == 2.57f`),
  `aScaleAboveTwoPointSixIsHeldThere` (set 3.0 → 2.6),
  `savedScalesAreReadAsSaved` (prefs holding `textScale_v1` = 0.7, 1.0, 1.35, 2.0 each read back
  unchanged by a new `ReaderSettings`).
- [ ] **Step 2: Run** `gradle-lean.sh :ZehutYosef:testSidurDebugUnitTest --tests '*UT_ReaderSettings*'`;
  expected: the first test FAILS (2.57 is held to 2.0).
- [ ] **Step 3: Set `MAX_TEXT_SCALE = 2.6f`.** The slider's step count derives from the range, so
  every 5% step from 0.7 stays a step.
- [ ] **Step 4: Run** the same tests, then `:ZehutYosef:verifyRoborazziSidurDebug`; expected: PASS.
  If a settings golden differs only in the slider, re-record it and say so in the PR.
- [ ] **Step 5: Mutation-check** (set 2.5; the first test fails), restore with a fresh mtime,
  commit "Let the reader's text grow to 2.6 times its size.", bookmark `reader-max-scale`, PR.

### Task 2: The converter writes the Bar Mitzvah book (private repository)

**Status:** built in jgindin/zehut-yosef#50. A link into a left-out prayer becomes its own runs (its
words, with their bold), not one plain text run. `UT_Convert` now compares every committed output
file, and checks that a prayer left out of the Bar Mitzvah book gets no file there.

**Files:**
- Modify: `converter/src/main/kotlin/com/gindin/zehutyosef/converter/parts/Contents.kt`
  (a seventh column `books`), `converter/.../Main.kt` (a second output), `book/contents.tsv`
  (the column, its header comment, `sidur,barMitzvah` on the four prayers' rows)
- Create: `converter/.../structure/BookSubset.kt`
- Test: `converter/src/test/kotlin/.../parts/UT_Contents.kt`, `.../structure/UT_BookSubset.kt`

**Interfaces:**
- Produces: `ContentsRow.books: Set<String>` (empty cell → `setOf("sidur")`; known names
  `sidur`, `barMitzvah`; anything else throws `ConversionException`);
  `fun subsetBook(book: Book, prayers: List<Prayer>, ids: Set<String>): Pair<Book, List<Prayer>>`
  keeps the sections on the way to `ids` (a section with no kept descendant goes) and turns a
  `Link` run whose target prayer is not in `ids` into a `Text` run of its words.
- Output: `generated/barMitzvah/book.json` and `generated/barMitzvah/<prayerId>.json`, written
  only for prayers whose row names `barMitzvah`. `generated/` itself is unchanged.

- [ ] **Step 1: Write the failing tests:** `UT_Contents.aRowNamesItsBooks`,
  `UT_Contents.anEmptyBooksCellMeansTheSidur`, `UT_Contents.anUnknownBookFails`;
  `UT_BookSubset.keepsOnlyTheSectionsOnTheWayToItsPrayers`,
  `UT_BookSubset.aLinkToAPrayerLeftOutBecomesText`, `UT_BookSubset.aLinkWithinTheSubsetStays`,
  on invented books and prayers.
- [ ] **Step 2: Run** `./gradlew --max-workers=2 -q :converter:test`; expected: FAIL (no column,
  no `subsetBook`).
- [ ] **Step 3: Implement** the column, `subsetBook`, and in `Main.kt` write the subset beside the
  full book; clear `generated/barMitzvah/` first so a prayer taken out leaves no file.
- [ ] **Step 4: Tag the four rows**, run `:converter:run` twice; expected: `generated/` unchanged,
  `generated/barMitzvah/` holds `book.json` plus the four prayers' files, and
  `grep -L` shows no other prayer id in its `book.json`.
- [ ] **Step 5: Mutation-check** each new test, commit "Write a second book for the Bar Mitzvah
  app, with only its four prayers.", bookmark `barmitzvah-book`, PR in jgindin/zehut-yosef.

### Task 3: Both flavors build the reader (public)

**Status:** built in #216.

**Files:**
- Move (rename-only commit): `ZehutYosef/src/sidur/kotlin/**` → `ZehutYosef/src/main/kotlin/**`;
  the reader's resources in `src/sidur/res` (everything except `mipmap-*`,
  `drawable/ic_launcher_*`, `values/ic_launcher_background.xml`, `values*/about_strings.xml`,
  and `app_name` in `values*/strings.xml`) → `src/main/res` (the moved strings go in a new
  `values*/reader_strings.xml`).
- Modify (second commit): `ZehutYosef/build.gradle.kts` (the `sidurImplementation` reader
  dependencies become `implementation`; the `barMitzvahCompileOnly` Compose runtime block goes).
- Tests stay in `testSidur` and `androidTestSidur`: the shared code is tested once, through the
  sidur variant.

**Interfaces:**
- Produces: the reader classes, unchanged in name and package, compiled into both flavors. The
  `barMitzvah` manifest still launches `ZehutYosefActivity` after this task.

- [ ] **Step 1: Rename-only commit** with `jj` (`mv`, no content edits), message "Move the reader
  to the source set both flavors build." It need not build.
- [ ] **Step 2: Build change commit:** the dependency edit and the split of `strings.xml`.
- [ ] **Step 3: Run** `gradle-lean.sh ktfmtCheck detekt checkNewApi :ZehutYosef:testSidurDebugUnitTest
  :ZehutYosef:testBarMitzvahDebugUnitTest :ZehutYosef:verifyRoborazziSidurDebug
  :ZehutYosef:assembleBarMitzvahDebug`; expected: PASS with no screenshot change.
- [ ] **Step 4: Commit**, bookmark `reader-in-main`, PR noting the rename-only commit.

### Task 4: Each flavor bundles its own book (public)

**Status:** built in #219.

**Files:**
- Modify: `build-logic/src/main/kotlin/com/gindin/buildlogic/SiddurBook.kt`

**Interfaces:**
- Consumes: `generated/barMitzvah/` from task 2.
- Produces: assets `book/book.json` and `book/<prayerId>.json` in every variant:
  `sidur` from `<textDir>/generated/`, `barMitzvah` from `<textDir>/generated/barMitzvah/`, both
  from `sample-book/` without the property. `checkSiddurTextSource` guards both flavors' release
  builds, and its message names the flavor's directory.

- [ ] **Step 1: Implement** by registering the stage task for every variant and picking the
  directory by `variant.flavorName`; the guard runs for any `release` variant without the property.
- [ ] **Step 2: Verify** with the property set: `:ZehutYosef:mergeBarMitzvahDebugAssets`, then
  list the merged `book/` folder; expected: exactly `book.json` and the four prayers' files. CI,
  which has no property, builds both flavors from the sample. The guard hangs on the release
  variants' `merge…Assets` only, so `checkR8KeptNames` and `checkNewApi` (which build the release
  variants without packaging assets) still pass in CI.
- [ ] **Step 3: Commit** "Give the Bar Mitzvah app its own book.", bookmark `barmitzvah-assets`, PR.

### Task 5: Carry the old app's settings over, once (public)

**Status:** built in #217. The switch is `R.bool.carries_legacy_settings`, true only in
`barMitzvah`. A value of the wrong type is skipped like an unreadable one.

**Files:**
- Create: `ZehutYosef/src/main/kotlin/com/gindin/zehutyosef/settings/LegacySettings.kt`
- Modify: `ZehutYosef/src/main/kotlin/com/gindin/zehutyosef/reader/ReaderActivity.kt` (call it
  first in `onCreate`, before `super.onCreate`), `ZehutYosef/src/main/res/values/bools.xml`
  (`carries_legacy_settings` = false), `ZehutYosef/src/barMitzvah/res/values/bools.xml` (true)
- Test: `ZehutYosef/src/testSidur/kotlin/com/gindin/zehutyosef/settings/UT_LegacySettings.kt`

**Interfaces:**
- Consumes: `ReaderSettings` keys `font_v1`, `textScale_v1`, `keepScreenOn_v1`, `focusMode_v1`
  (through `ReaderSettings`' setters, not raw keys); `MAX_TEXT_SCALE` from task 1.
- Produces:
  `fun carryLegacySettings(old: SharedPreferences, reader: SharedPreferences, upgraded: Boolean)`
  — runs only when `reader` lacks the marker `legacyCarried_v1`; sets the marker always. It copies
  when `upgraded` or any of `pref_font_choice`, `pref_font_size`, `pref_keep_screen_on`,
  `pref_full_screen_on` is stored; a missing key carries the old default (`font_taamey_david`,
  `"14"`, `true`, `true`). Mapping: `font_shlomo` → `SHLOMO`, `font_taamey_frank` →
  `TAAMEY_FRANK`, `font_taamey_david` → `TAAMEY_DAVID`, `font_taamey_ashkenaz` →
  `TAAMEY_ASHKENAZ`; size → scale `size / 14f` (kept exactly, then held to the reader's range);
  keep screen on → keep screen on; full screen → focus mode. Old keys are not removed.
- `upgraded` is `firstInstallTime < lastUpdateTime` from `PackageManager`.

- [ ] **Step 1: Write the failing tests** in `UT_LegacySettings` (Robolectric, prefs from
  `ApplicationProvider`, fixtures written with the old keys and string values as the Java
  `Settings` screen stores them):
  `aFreshInstallKeepsTheReaderDefaults` (no old keys, `upgraded = false` → Frank, 1.0, focus off),
  `anUpgradeWithNoStoredChoicesGetsTheOldDefaults` (no keys, `upgraded = true` → David, 1.0, keep
  screen on, focus on), `eachStoredChoiceCarries` (Shlomo, "36" → 36/14f, keep off, full screen
  off), `aCorruptValueIsSkipped` ("big" size → 1.0, other keys still carry),
  `itRunsOnce` (carry, change the reader's font, carry again → the reader's font stays),
  `theOldChoicesStay` (old keys still present afterwards).
- [ ] **Step 2: Run** `--tests '*UT_LegacySettings*'`; expected: FAIL (no function).
- [ ] **Step 3: Implement** `carryLegacySettings`, the two `bools.xml`, and the call in
  `ReaderActivity` when `resources.getBoolean(R.bool.carries_legacy_settings)`.
- [ ] **Step 4: Run** the tests; expected: PASS. Mutation-check each (drop the marker check, swap
  the default font, skip the `upgraded` test, divide by 17).
- [ ] **Step 5: Commit** "Carry the Bar Mitzvah app's saved choices into the reader's settings,
  once.", bookmark `legacy-settings`, PR.

### Task 6: About in the reader's settings (public)

**Status:** built in #218. About is the last section of the Screen tab.

**Files:**
- Modify: `ZehutYosef/src/main/java/com/gindin/zehutyosef/About.java` (class and `show` public),
  `ZehutYosef/src/main/kotlin/.../settings/SettingsScreen.kt` (an About row at the end, stock
  `ListItem`), `.../reader/ReaderActivity.kt` (the row's callback calls `About().show(this)`),
  `ZehutYosef/src/main/res/values*/reader_strings.xml` (`settings_about`, in Hebrew too)
- Test: `ZehutYosef/src/testSidur/kotlin/.../settings/SettingsScreenTest.kt`

**Interfaces:**
- Produces: `SettingsScreen(..., onAbout: () -> Unit)`.

- [ ] **Step 1: Write the failing test** `tappingAboutOpensIt` (click the row with
  `settings_about`'s text → the lambda ran once).
- [ ] **Step 2: Run**; expected: FAIL.
- [ ] **Step 3: Implement**; re-record `settings-*` goldens that show the new row, and say so.
- [ ] **Step 4: Run** the settings tests and `verifyRoborazziSidurDebug`; PASS; mutation-check.
- [ ] **Step 5: Commit** "Open the About screen from the reader's settings.", bookmark
  `reader-about`, PR.

### Task 7: The Bar Mitzvah app's colors (public)

**Status:** built in #220. The app's full purple is too dark for the bar's text and accent to keep
4.5:1 contrast, so the light and sepia bars are a tint of it (#E1D8F1) and the dark bar is its dark
shade (#512DA8). `BarColors` has a `sepia` color of its own, so the `sidur` app's sepia bar is
unchanged. The contrast test (`UT_AppBarColors`) runs in both apps, on each app's resources.

**Files:**
- Modify: `ZehutYosef/src/main/kotlin/.../reader/ReaderTheme.kt` (`readerColorScheme` gains
  `bar: BarColors = BarColors.Default`; the theme reads the flavor's colors),
  `ZehutYosef/src/main/res/values/colors.xml` (`reader_bar_light`, `reader_bar_dark`: today's
  values), `ZehutYosef/src/barMitzvah/res/values/colors.xml` (the app's purple from
  `purple_gray_style.xml`, light and dark)
- Test: `ZehutYosef/src/testSidur/kotlin/.../reader/UT_ReaderColorScheme.kt`

**Interfaces:**
- Produces: `data class BarColors(val light: Color, val dark: Color)` with `Default` equal to
  today's bar colors; sepia uses `light`.

- [ ] **Step 1: Write the failing tests** `theDefaultBarIsUnchanged` (each theme's
  `primaryContainer` equals today's) and `aFlavorsBarIsUsed` (a given `BarColors` sets
  `primaryContainer` in light, dark and sepia).
- [ ] **Step 2: Run**; FAIL. **Step 3: Implement.** **Step 4: Run** with
  `verifyRoborazziSidurDebug`; PASS with no screenshot change; mutation-check.
- [ ] **Step 5: Commit** "Give the Bar Mitzvah app's reader its purple bar.", bookmark
  `barmitzvah-colors`, PR.

### Task 8: The Bar Mitzvah app opens the reader (public)

**Status:** built in #221. The reader's on-device tests moved to `src/androidTest` (a rename-only
commit), and the test activity they need moved to the `debug` and `releaseCheck` manifests, so CI
runs them against both apps. The focus-mode rule is named for the app. The upgrade was checked by an
update install over the released app's preferences file (the `barmitzvah-v77` fixture), not the Play
APK.

**Files:**
- Modify: `ZehutYosef/src/main/AndroidManifest.xml` (the reader activity as launcher, the
  location and notification-policy permissions, backup rules; `ZehutYosefActivity` without its
  launcher filter), `ZehutYosef/src/sidur/AndroidManifest.xml` and
  `ZehutYosef/src/barMitzvah/AndroidManifest.xml` (only the flavor's icon, label and theme)
- Test: `ZehutYosef/src/androidTest/...` (the flavor-agnostic launch test that already exists, if
  any; otherwise a new `LaunchesReaderTest` in `src/androidTest` that starts the launcher intent
  and finds the reader's top bar)

- [ ] **Step 1: Write the failing on-device test** `theLauncherOpensTheReader`.
- [ ] **Step 2: Run** on emulator-5554 for `barMitzvah`: FAIL (the Java screen opens).
- [ ] **Step 3: Implement** the manifests.
- [ ] **Step 4: Run** both flavors' on-device tests and the unit tests; PASS. On the emulator
  with the real text: Today lists Mincha and Arvit and Blessings on Food; an upgrade over the
  released APK with chosen settings keeps them (install the Play build's APK first when available,
  else set the old keys with the old Java build from `main` before this task).
- [ ] **Step 5: Commit** "Open the Bar Mitzvah app on the reader.", bookmark
  `barmitzvah-reader`, PR. The PR says the Play data-safety form must declare approximate
  location before the upload.

### Task 9: Remove the old screens (public)

**Status:** built in #222. The About on-device test opens About from the reader. Android-Iconics and
MaterialDrawer leave the version catalog too, and the Bar Mitzvah app's theme derives from
AppCompat.

**Files:**
- Delete (delete-only commit): `ZehutYosefActivity.java`, `ZehutYosefActivity.java.orig`,
  `Section.java`, `LoadSectionTextTask.java`, `FontInfo.java`, `settings/Settings.java`,
  `res/xml/preferences.xml`, `tefilla/`, `berachot/`, `assets/tefilla/`, `assets/berachot/`,
  the tests only they use, and the resources only they use (`arrays.xml` entries, layouts,
  `drawable/header.png` if unused).
- Modify (second commit): the manifests' `ZehutYosefActivity` and `.settings.Settings` entries,
  `build.gradle.kts` dependencies no longer used (MaterialDrawer, Iconics) after a search.
- Keep: `About.java`, the old preference key strings inside `LegacySettings.kt`.

- [ ] **Step 1: Delete-only commit**, then the manifest and build commit.
- [ ] **Step 2: Run** all gates (`ktfmtCheck detekt checkNewApi`, both flavors' unit tests,
  `verifyRoborazziSidurDebug`, both flavors' `assembleDebug`, `checkR8KeptNames`); PASS, and
  `grep -r "DoWeSay\|ZehutYosefActivity" ZehutYosef/src` finds nothing.
- [ ] **Step 3: Commit**, bookmark `remove-old-screens`, PR.

### Task 10: Docs (public)

**Status:** built in #223, with these status notes here in #214.

**Files:**
- Modify: `AGENTS.md` (the `:ZehutYosef` module row: both flavors are the reader),
  `docs/modernization/phase3/phase-3-design.md` (D9 done; section 12 milestone 2 done),
  `docs/modernization/modernization-roadmap.md` (the same), `barmitzvah-cutover-design.md`
  (a status line), this plan (status notes on each task).

- [ ] **Step 1: Edit**, check each claim against the code, commit "Record the Bar Mitzvah app's
  move to the reader.", bookmark `barmitzvah-docs`, PR.
