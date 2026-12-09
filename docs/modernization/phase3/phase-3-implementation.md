# Phase 3: Weekday Mincha End to End Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. One task is one PR, merged with "Rebase and merge" (`AGENTS.md`). Each task's last verification step is a hard gate: if it fails, stop and fix it before the next task.

**Goal:** Weekday Mincha in the `sidur` app, converted from the book's DavkaWriter export, shown for the day in a new Compose reader with notes, customs, a table of contents and bookmarks.

**Architecture:**
- **`:ZmanAndroid`** (new, public) takes the device-location code out of `:Zmanim`.
- **`:PrayerEngine`** (new, public, Kotlin Multiplatform) holds the prayer model, its JSON format, the day rules ported from `DoWeSay`, and the resolver that picks what to show.
- **The converter**, in the private repository `jgindin/zehut-yosef`, turns the RTF exports into that JSON.
- **The `sidur` flavor** of `:ZehutYosef` gets a Compose reader that reads the JSON from the private checkout, or a small invented sample book when there is none.

**Tech stack:**
- Kotlin 2.4, Kotlin Multiplatform (jvm and android targets), `kotlinx.serialization` 1.13;
- Jetpack Compose with Material 3 (new to this repository), Play services location 21.4;
- `:ZmanLib`'s Hebrew calendar and zmanim;
- JUnit 5 and kotlin-test, Robolectric, Roborazzi.

**Spec:** `docs/modernization/phase3/phase-3-design.md` (approved 2026-12-02). Read it alongside this plan; the decision numbers (D1 to D25) and open items (O1 to O7) below refer to it.

## Global Constraints

- **Text privacy:**
  - The siddur's text never enters `jgindin/zmanim` in any form: RTF, JSON, side files, test fixtures or screenshots (D14).
  - The public repository holds only the invented sample book.
  - Screenshot goldens in the public repository are made from the sample book only.
- **Building the `sidur` flavor:**
  - It reads the book from `zehutyosef.textDir` (a Gradle property) at `<textDir>/generated/`.
  - Without the property, it reads the sample book.
  - A `sidur` release or `releaseCheck` build fails without the property.
- **`barMitzvah` is unchanged:**
  - no code path, resource or golden of the `barMitzvah` flavor changes;
  - `DoWeSay.java` and its tests stay as they are.
- **Location for the siddur:** `ACCESS_COARSE_LOCATION` only, declared in `ZehutYosef/src/sidur/AndroidManifest.xml`.
- **Zmanim's location behavior is unchanged** (Tasks 2 and 3).
- **`:PrayerEngine`:**
  - Kotlin Multiplatform with `explicitApi()`;
  - model and resolver in `commonMain`;
  - the `:ZmanLib`-backed rules in a `jvmCommon` source set shared by jvm and android, the pattern `:ZmanUtils` uses.
- **SDK levels:** minSdk 24 and compileSdk/targetSdk 36. Nikud and cantillation must render on API 24.
- **Gates on every public task:**
  - `./gradlew ktfmtCheck detekt` (no baseline);
  - `./gradlew checkNewApi test verifyRoborazziDebug assembleDebug checkR8KeptNames`;
  - both emulator CI jobs green.
- **Gates on every private task:** the private repository's CI (`./gradlew :converter:test`).
- **Tests:**
  - tests come first;
  - mutation-check every new test;
  - JVM tests are named `UT_*`, on-device and snapshot tests `*Test`.
- **Version control:**
  - one purpose per commit and PR;
  - `jj` with a bookmark per task;
  - "Rebase and merge" only;
  - do not commit `version.properties` bumps.
- **Comments and files:**
  - comments say how the code works now;
  - Kotlin files carry the `Copyright (c) 2026. Jay R. Gindin` header.
- **Steps marked REQUIRES A HUMAN** are the maintainer's: reviews of the text and the look, anything in Play, and anything on a real phone.

## Review Focus

1. **Around sunset and nightfall.**
   - Mincha five minutes after sunset on a Friday, or at the end of a fast day, keeps the day's passages (Erev Shabbat, Aneinu).
   - Arvit at the same moment uses the next date.
   - When the device's time zone differs from the location's (a traveller), the location's time zone decides. Tested in Task 16.
2. **Several rules on one day.** Rosh Chodesh Tevet during Hanukkah shows both Ya'aleh VeYavo and Al HaNissim. The 10th of Tevet on a Friday shows Aneinu and the Erev Shabbat passages. A Turkish-only or Rhodesli-only box on a day its rule fails shows nothing, for either custom. Tested in Task 6.
3. **A bookmark whose target is gone.** A later export removes a bookmarked unit, or the user switches custom so the bookmarked variant is hidden. The jump goes to the nearest existing section and says so, and never crashes or lands at the top silently. Tested in Task 19.
4. **No location.** Permission denied, location off, or no fix within the timeout: the reader still opens on the fallback date (19:00 rule, O5), and the header shows it. Tested in Task 16.
5. **Largest text size on API 24.** Bold, nikud, cantillation and mixed English rubrics render without clipping or wrong direction. Tested in Task 21.

---

## Milestone A: Documents

### Task 0: Commit the design and this plan

**Files:** `docs/modernization/phase3/phase-3-design.md`, `docs/modernization/phase3/phase-3-implementation.md`.

- [ ] **Step 1:** `jj commit -m 'Add the Phase 3 design and implementation plan for weekday Mincha end to end.'`, bookmark `phase3-docs`, push, open the PR, and merge it on the maintainer's OK.

### Task 1: Update the roadmap

**Files:** Modify `docs/modernization/modernization-roadmap.md`: a revision entry, Phase 3, Phase 4b, and the module graph (Section 2a).

- [ ] **Step 1:** Add a revision entry dated the day of the change. Its content:
  - Phase 3 is now "Weekday Mincha end to end"; see `phase3/`.
  - The reading parts of 4b (4b.2, 4b.3, 4b.4, 4b.6) move into Phase 3 for the `sidur` app.
  - 4b.5 is dropped: the custom is a setting, not a toolbar toggle.
  - The text and its converter live in a private repository.
  - `:ZmanAndroid` is added to the module graph.
- [ ] **Step 2:** In Phase 3, replace 3.1 to 3.5's status with the design's Section 12 milestones, and add "Hebrew-calendar date picker" as the last.
- [ ] **Step 3:** In 4b, keep only what Section 12 leaves there.
- [ ] **Step 4:** Add `:ZmanAndroid` to the mermaid graph: it is used by `:Zmanim` and `:ZehutYosef`, and uses `:ZmanLib`.
- [ ] **Step 5:** Commit `Update the roadmap for the Phase 3 design.`, then PR.

---

## Milestone B: Shared location (public repository)

### Task 2: Move the fused location source to `:ZmanAndroid`

**Files:**
- Create `ZmanAndroid/build.gradle.kts`, and `include(":ZmanAndroid")` in `settings.gradle.kts`.
- Move these files, keeping their package, `com.gindin.zmanim.android.location.acquirers`:
  - `Zmanim/src/main/kotlin/com/gindin/zmanim/android/location/acquirers/FusedLocationSource.kt` to `ZmanAndroid/src/androidMain/kotlin/com/gindin/zmanim/android/location/acquirers/FusedLocationSource.kt`;
  - `…/acquirers/PlayServicesFusedClient.kt` to `ZmanAndroid/src/androidMain/kotlin/com/gindin/zmanim/android/location/acquirers/PlayServicesFusedClient.kt`;
  - their tests, `UT_FusedLocationSource.kt` and `UT_PlayServicesFusedClient.kt`, to `ZmanAndroid/src/androidHostTest/kotlin/com/gindin/zmanim/android/location/acquirers/`.
- Create `Zmanim/src/main/kotlin/com/gindin/zmanim/android/location/acquirers/ZmanimLocationSource.kt`.
- Modify `DynamicLocationAcquirer.java` and `UT_DynamicLocationAcquirer.java` (their `FusedLocationSource.create(context)` calls), and `UT_FusedLocationSourceFactory.kt` (stays in `:Zmanim`).
- Modify `Zmanim/build.gradle.kts`: add `implementation(project(":ZmanAndroid"))`.

**Interfaces:**
- **Produces** (in `com.gindin.zmanim.android.location.acquirers`, public):
  - `enum class LocationGrant { NONE, APPROXIMATE, PRECISE }`;
  - `interface FusedClient`;
  - `class PlayServicesSettingsResolution(val exception: ResolvableApiException) : SettingsResolution`;
  - `class FusedLocationSource(client, grant, playServicesAvailable, elevationPolicy, timeZone, savedLocation, placeElevation, now, timeout, maxRecentAge) : LocationSource`, with the same parameters and defaults it has today;
  - `class PlayServicesFusedClient(context: Context) : FusedClient`, with `grantOf(context)` and `playServicesAvailable(context)` as today;
  - `FusedLocationSource.Companion`: `DEFAULT_TIMEOUT`, `DEFAULT_MAX_RECENT_AGE`, `REQUEST`.
- **Stays in `:Zmanim`:** `object ZmanimLocationSource { @JvmStatic fun create(context: Context): FusedLocationSource; internal fun forgetShared() }`. It holds today's `create` body, the `GEOID_ASSET` constant and the shared geoid grid, which belong to Zmanim's preferences, saved location and place data.

**Module:** the same `android-kotlin-multiplatform-library` plugin and `zmanim.kotlin-multiplatform-conventions` as `:ZmanUtils`, with an `android` target only:
- namespace `com.gindin.zmanandroid`;
- minSdk 24;
- `lint { checkOnly += "NewApi" }`;
- a `checkNewApi` task;
- dependencies: `:ZmanLib`, `play-services-location`, `kotlinx-coroutines-core`, `androidx.core`.

- [ ] **Step 1:** Create the module with no sources. Run `./gradlew :ZmanAndroid:assemble`. Expected: success.
- [ ] **Step 2:** In one commit, move the four files with `jj` (the file moves and nothing else: no package or content changes). Commit `Move the fused location source and its tests to :ZmanAndroid (move only).`
- [ ] **Step 3:** In the next commit:
  - change the packages and imports;
  - make `forgetShared` and the geoid code leave `FusedLocationSource`'s companion;
  - add `ZmanimLocationSource`;
  - point `DynamicLocationAcquirer`, its test and `UT_FusedLocationSourceFactory` at `ZmanimLocationSource.create`.
- [ ] **Step 4:** Run `./gradlew :ZmanAndroid:test :Zmanim:testDebugUnitTest`. Expected: every moved and existing location test passes, with no test changed beyond its package and imports.
- [ ] **Step 5:** Run the global gates, including both emulator jobs; `OfflinePlaceNamingTest` must pass unchanged. Add any moved class reached by name to `Zmanim/r8-kept-names.txt` (none is expected). Commit `Use the fused location source from :ZmanAndroid in Zmanim.`, then PR.

### Task 3: Let a caller choose the location request

**Files:** Modify `ZmanAndroid/…/FusedLocationSource.kt`. Test: `ZmanAndroid/src/androidHostTest/…/UT_FusedLocationSource.kt`.

**Interfaces:**
- **Produces:**
  - a constructor parameter `request: LocationRequest = REQUEST`, last in the list, used for both `checkSettings` and `requestUpdates`;
  - `FusedLocationSource.APPROXIMATE_REQUEST: LocationRequest`, with `Priority.PRIORITY_BALANCED_POWER_ACCURACY`, one update, and a maximum update age of 1 minute.

- [ ] **Step 1:** Write the tests:
  - `freshFixUsesTheGivenRequest`: a fake `FusedClient` records the request it gets. With `request = APPROXIMATE_REQUEST`, both `checkSettings` and `requestUpdates` receive a request whose `priority == Priority.PRIORITY_BALANCED_POWER_ACCURACY`.
  - `defaultRequestIsHighAccuracy`: without the parameter, the priority is `PRIORITY_HIGH_ACCURACY`.
- [ ] **Step 2:** Run `./gradlew :ZmanAndroid:test --tests '*UT_FusedLocationSource*'`. Expected: FAIL (no such parameter).
- [ ] **Step 3:** Add the parameter and the constant.
- [ ] **Step 4:** Run the tests again. Expected: PASS. Then run the global gates.
- [ ] **Step 5:** Commit `Let callers of the fused location source choose the location request.`, then PR.

---

## Milestone C: The prayer engine (public repository)

### Task 4: `:PrayerEngine` with the prayer model and its JSON format

**Files:**
- Create `PrayerEngine/build.gradle.kts`, and `include(":PrayerEngine")` in `settings.gradle.kts`.
- Create `PrayerEngine/src/commonMain/kotlin/com/gindin/prayerengine/model/`, holding `Book.kt`, `Blocks.kt`, `Runs.kt`, `Notes.kt` and `Conditions.kt`.
- Create `PrayerEngine/src/commonMain/kotlin/com/gindin/prayerengine/BookJson.kt`.
- Test: `PrayerEngine/src/commonTest/kotlin/com/gindin/prayerengine/UT_BookJson.kt`.

**Module:**
- the `:ZmanUtils` build script's shape, with targets `jvm()` and `android { namespace = "com.gindin.prayerengine"; minSdk = 24 }`;
- `explicitApi()`;
- the `kotlin-serialization` plugin, and `kotlinx-serialization-json` in `commonMain`;
- the same `test` and `checkNewApi` lifecycle tasks;
- `group = "com.gindin.zmanim"`, so the private repository can substitute it (Task 9).

**Interfaces** (produced, all `@Serializable`, in `com.gindin.prayerengine.model`):

```kotlin
public enum class Service { SHACHRIT, MINCHA, ARVIT }
public enum class Custom { RHODESLI, TURKISH }
public enum class Rule { TACHANUN, PUBLIC_FAST, ROSH_CHODESH, HANUKKAH, PURIM, TEN_DAYS_OF_REPENTANCE, BAREKHENU_SUMMER, MORID_HATAL, EREV_SHABBAT }
public enum class SpeakerRole { HAZZAN_REPETITION, INDIVIDUAL }
public enum class RubricRole { INSTRUCTION, WHO_SAYS }
public enum class NoteKind { SOURCE, ACTION, WHEN, ALT_WORDING }

public data class Condition(val rules: List<Rule> = emptyList(), val negated: Boolean = false, val custom: Custom? = null, val role: SpeakerRole? = null)

public data class Book(val formatVersion: Int, val sections: List<Section>)
public data class Section(val id: String, val title: String, val prayerId: String? = null, val anchorId: String? = null, val children: List<Section> = emptyList())
public data class Prayer(val id: String, val title: String, val service: Service, val blocks: List<Block>, val notes: List<Note>)

public sealed interface Block { public val id: String }
public data class Heading(override val id: String, val text: String, val level: Int) : Block
public data class Paragraph(override val id: String, val segments: List<Segment>) : Block
public data class Rubric(override val id: String, val runs: List<Run>, val role: RubricRole, val condition: Condition? = null) : Block
public data class Conditional(override val id: String, val condition: Condition, val blocks: List<Block>) : Block

public data class Segment(val id: String, val runs: List<Run>)   // the "unit" of the design: bookmarks and translation attach here

public sealed interface Run
public data class TextRun(val text: String, val bold: Boolean = false) : Run
public data class NoteRef(val noteId: String) : Run
public data class Variant(val byCustom: Map<Custom, List<Run>>) : Run
public data class Response(val runs: List<Run>) : Run   // D25: said by the congregation during the repetition
public data class Link(val runs: List<Run>, val targetId: String?) : Run   // null target = pending (D22): show the runs, no link
public data class Choice(val id: String, val options: List<ChoiceOption>) : Run   // D24; options[0] is the printed wording
public data class ChoiceOption(val id: String, val runs: List<Run>)

public data class Note(val id: String, val kind: NoteKind, val runs: List<Run>, val attachedTo: String? = null)  // attachedTo = the Conditional a WHEN note explains
```

**`BookJson`:**
- `public object BookJson { val FORMAT_VERSION: Int = 1; fun encodeBook(Book): String; fun decodeBook(String): Book; fun encodePrayer(Prayer): String; fun decodePrayer(String): Prayer }`.
- Sealed types use a `"type"` discriminator.
- `decode*` throws `BookFormatException(message)` when `formatVersion` is not `FORMAT_VERSION`.

- [ ] **Step 1:** Write the tests:
  - `prayerRoundTrips`: a `Prayer` with one of every block and run kind encodes and decodes to an equal value.
  - `bookRoundTrips`: the same for nested sections.
  - `rejectsOtherFormatVersion`: `formatVersion: 2` throws `BookFormatException`.
  - `discriminatorIsType`: the encoded `Heading` contains `"type":"Heading"`.
- [ ] **Step 2:** Run `./gradlew :PrayerEngine:jvmTest`. Expected: FAIL (types missing).
- [ ] **Step 3:** Implement the model and `BookJson`.
- [ ] **Step 4:** Run the tests again. Expected: PASS. Then run the global gates.
- [ ] **Step 5:** Commit `Add :PrayerEngine with the prayer model and its JSON format.`, then PR.

### Task 5: The day rules, ported from `DoWeSay`

**Files:**
- Create `PrayerEngine/src/commonMain/kotlin/com/gindin/prayerengine/rules/RuleEvaluator.kt`.
- Create `PrayerEngine/src/jvmCommonMain/kotlin/com/gindin/prayerengine/rules/ZmanLibRules.kt`.
- Test: `PrayerEngine/src/jvmTest/kotlin/com/gindin/prayerengine/rules/UT_ZmanLibRules.kt` and `UT_ZmanLibRulesTachanun.kt`.
- Modify `PrayerEngine/build.gradle.kts`: add the `jvmCommon` hierarchy group as `:ZmanUtils` does, with `jvmCommonMain` depending on `project(":ZmanLib")`.

**Interfaces:**
- **Produces:**
  - `public fun interface RuleEvaluator { public fun holds(rule: Rule): Boolean }` (commonMain);
  - `public class ZmanLibRules(date: HebrewDate, service: Service) : RuleEvaluator` (jvmCommonMain).
- **Behavior:** each rule returns exactly what `DoWeSay` returns for the same date and `TefillaType`, with `Service` mapped one to one onto `TefillaType`:

  | Rule | `DoWeSay` method |
  |---|---|
  | `TACHANUN` | `tachanun()` |
  | `BAREKHENU_SUMMER` | `barechenu()` |
  | `MORID_HATAL` | `moridHaTal()` |
  | `TEN_DAYS_OF_REPENTANCE` | `aseretYameiTeshuvaInsertions()` |
  | `ROSH_CHODESH` | `roshChodeshAdditions()` |
  | `HANUKKAH` | `chanukahAdditions()` |
  | `PURIM` | `purimAdditions()` |
  | `PUBLIC_FAST` | `taanitDayInsertions()` |
  | `EREV_SHABBAT` | `erevShabbatModifications()` |

- [ ] **Step 1:** Write the parity tests:
  - In `UT_ZmanLibRules`, one test per test in `ZehutYosef/src/test/java/com/gindin/zehutyosef/tefilla/UT_DoWeSay.java` (same name, same date, same expected values, through `ZmanLibRules`).
  - In `UT_ZmanLibRulesTachanun`, the same for every test in `UT_DoWeSayTachanun.java`.
  - Add tests for what those files do not cover:
    - `tenDays`: 1 and 10 Tishrei true, 11 Tishrei false;
    - `roshChodesh`: 1 Tevet true;
    - `hanukkah`: 25 Kislev true;
    - `purim`: 14 Adar true;
    - `publicFast`: 10 Tevet true, 11 Tevet false;
    - `erevShabbat`: any Friday true, Thursday false.
- [ ] **Step 2:** Run `./gradlew :PrayerEngine:jvmTest`. Expected: FAIL (`ZmanLibRules` missing).
- [ ] **Step 3:** Implement `ZmanLibRules` by porting each `DoWeSay` method's logic.
- [ ] **Step 4:** Run the tests again. Expected: PASS. Mutation-check one condition in each rule. Then run the global gates.
- [ ] **Step 5:** Commit `Port the day rules from DoWeSay into :PrayerEngine.`, then PR.

**O7:** if the maintainer finds that Barekhenu starts on a different date in Israel, this task's `BAREKHENU_SUMMER` gains an `inIsrael` input. `ZmanLibRules` takes `inIsrael: Boolean = false`, with tests for both, and Task 16 sets it from the location's country, or from a manual setting in Task 20. Until then, nothing here changes.

### Task 6: The resolver

**Files:**
- Create `PrayerEngine/src/commonMain/kotlin/com/gindin/prayerengine/Resolver.kt`.
- Test: `PrayerEngine/src/commonTest/kotlin/com/gindin/prayerengine/UT_Resolver.kt`.

**Interfaces:**
- **Consumes:** the Task 4 model and `RuleEvaluator`.
- **Produces:** `public fun Prayer.resolve(rules: RuleEvaluator, custom: Custom, wordings: Map<String, String> = emptyMap()): Prayer`, where `wordings` maps a `Choice` id to a `ChoiceOption` id. The result has:
  - no `Choice` runs (each is replaced by the runs of the option `wordings` names, or of `options[0]` when it names none or an id the choice does not have);
  - no `Conditional` blocks (each is replaced by its blocks when its condition holds, and dropped otherwise);
  - no conditional `Rubric` whose condition fails;
  - no `Variant` runs (each is replaced by the runs for `custom`, or nothing if that custom has none);
  - no `Note` whose `attachedTo` names a `Conditional` (D19; the app has chosen);
  - no `NoteRef` to a removed note.
- **A condition holds** when all of these are true:
  - `rules.isEmpty() || rules.any { holds(it) } != negated`;
  - `custom == null || custom == the user's`;
  - `role` is ignored for showing; it only labels.

- [ ] **Step 1:** Write the tests:
  - `dropsConditionalWhenRuleFails`;
  - `keepsContentsWhenRuleHolds`;
  - `negatedRule`: the winter Barekhenu shows when `BAREKHENU_SUMMER` is false;
  - `customOnlyBox`: a Turkish box on a day its rule holds is shown for Turkish and dropped for Rhodesli, and a Rhodesli box the other way round;
  - `variantPicksCustom`;
  - `conditionalRubricDropped`;
  - `whenNoteRemovedWithItsRef`;
  - `nestedConditionals`;
  - for Review Focus 2:
    - `roshChodeshDuringHanukkah`: both `ROSH_CHODESH` and `HANUKKAH` hold, so both blocks are kept;
    - `fastOnErevShabbat`: `PUBLIC_FAST` and `EREV_SHABBAT` both hold, so both are kept;
    - `turkishBoxRuleFails`: with Turkish and the rule false, it is dropped;
    - `rhodesliBoxRuleFails`: with Rhodesli and the rule false, it is dropped;
  - `choiceDefaultsToPrinted`, `choiceUsesPreference`, `choiceUnknownOptionFallsBack`.
- [ ] **Step 2:** Run `./gradlew :PrayerEngine:jvmTest`. Expected: FAIL.
- [ ] **Step 3:** Implement `resolve`.
- [ ] **Step 4:** Run the tests again. Expected: PASS. Then run the global gates.
- [ ] **Step 5:** Commit `Add the resolver that picks a prayer's content for a day and a custom.`, then PR.

### Task 7: The invented sample book, and where the `sidur` flavor reads the book from

**Files:**
- Create `ZehutYosef/sample-book/book.json` and `ZehutYosef/sample-book/mincha.json`. All the text in them is invented: Hebrew-looking placeholder words with nikud, invented English rubrics and notes. No line of it comes from the siddur.
- Modify `ZehutYosef/build.gradle.kts`.
- Test: `ZehutYosef/src/test/kotlin/com/gindin/zehutyosef/book/UT_SampleBook.kt`.

**Interfaces:**
- **Produces:** the `sidur` flavor's assets contain `book/book.json` and `book/<prayerId>.json`. They come from `<zehutyosef.textDir>/generated/` when the property is set, and from `ZehutYosef/sample-book/` otherwise.
- **Build:** a task `checkSiddurTextSource` fails with the message `zehutyosef.textDir is not set: a sidur release build needs the real text (see docs/modernization/phase3/phase-3-design.md 6.1)`. It runs before the `sidur` variants of build type `release` or `releaseCheck` when the property is absent, and before nothing else.

- [ ] **Step 1:** Write the tests:
  - `sampleBookDecodes`;
  - `sampleBookCoversEveryKind`: across the sample prayer, there is at least one of every `Block` type, every `Run` type, every `Rule`, both `Custom`s, both `RubricRole`s, both `SpeakerRole`s, every `NoteKind`, a negated condition, a `WHEN` note attached to a conditional, and a pending `Link` (null target).
- [ ] **Step 2:** Run `./gradlew :ZehutYosef:testSidurDebugUnitTest --tests '*UT_SampleBook*'`. Expected: FAIL (no files).
- [ ] **Step 3:** Write the sample book and the build logic.
- [ ] **Step 4:** Verify:
  - `./gradlew :ZehutYosef:testSidurDebugUnitTest` passes;
  - `./gradlew :ZehutYosef:assembleSidurRelease` without the property fails with the message above;
  - `./gradlew :ZehutYosef:assembleSidurDebug :ZehutYosef:assembleBarMitzvahRelease` succeeds.

  Then run the global gates.
- [ ] **Step 5:** Commit `Add an invented sample book and read the sidur text from zehutyosef.textDir.`, then PR.

---

## Milestone D: The converter (private repository `jgindin/zehut-yosef`)

The private repository already has 2017 content under `src/` and an `.hgignore`. Leave both untouched. The same PR flow applies there (bookmark, PR, "Rebase and merge"). The maintainer's local checkout is the one `zehutyosef.textDir` points to.

### Task 8: Put the first export in the private repository

**Files:** Create `sources/mincha.rtf` (the maintainer's export, copied from `~/Downloads/Mincha.rtf`) and `README.md` (layout and how to convert).

- [ ] **Step 1 (REQUIRES A HUMAN):** The maintainer confirms that the export is the one to convert. Ask before copying it.
- [ ] **Step 2:** Commit `Add the Mincha export and describe the repository's layout.`, then PR.

### Task 9: The converter project, pinned to the public engine

**Files:**
- Create `settings.gradle.kts`, `build.gradle.kts`, the Gradle wrapper (the same Gradle version as `jgindin/zmanim`), `.gitignore` (`build/`, `.gradle/`, `local.properties`), and `converter/build.gradle.kts`.
- Create `.github/workflows/converter.yml`.
- Add a submodule `zmanim` pointing to `https://github.com/jgindin/zmanim`, pinned to the commit that contains Task 4.

**Interfaces:**
- `settings.gradle.kts`:
  - `include(":converter")`;
  - `includeBuild("zmanim") { dependencySubstitution { substitute(module("com.gindin.zmanim:PrayerEngine")).using(project(":PrayerEngine")) } }`.
- `converter`:
  - Kotlin JVM, `application` with `mainClass = "com.gindin.zehutyosef.converter.MainKt"`;
  - `implementation("com.gindin.zmanim:PrayerEngine")`;
  - JUnit 5.
- CI:
  - checkout with `submodules: true`, JDK 21, then `./gradlew :converter:test`;
  - the included build needs an Android SDK (GitHub's runners provide `ANDROID_HOME`).

- [ ] **Step 1:** Write `converter/src/test/kotlin/…/UT_Smoke.kt`, `engineIsOnTheClasspath`: `BookJson.FORMAT_VERSION == 1`.
- [ ] **Step 2:** Run `./gradlew :converter:test`. Expected: PASS once the build resolves the substitution.
- [ ] **Step 3:** Push and confirm the workflow passes. Commit `Add the converter project, building against the pinned public prayer engine.`, then PR.

### Task 10: Read RTF

**Files:**
- Create `converter/src/main/kotlin/com/gindin/zehutyosef/converter/rtf/RtfReader.kt` and `RtfDocument.kt`.
- Test: `converter/src/test/kotlin/…/rtf/UT_RtfReader.kt`.

**Interfaces:**
- **Produces:**
  - `fun readRtf(text: String): RtfDocument`;
  - `data class RtfDocument(val paragraphs: List<RtfParagraph>)`;
  - `data class RtfParagraph(val runs: List<RtfRun>, val align: Align, val shaded: Boolean, val boxed: Boolean, val columnGroup: Int?)`, where `columnGroup` is set inside a `\cols` section and is the same for paragraphs in one side-by-side section;
  - `sealed interface RtfRun`, with `data class Chars(val text: String, val bold: Boolean)` and `data class Footnote(val paragraphs: List<RtfParagraph>)`;
  - `enum class Align { RIGHT, CENTER, JUSTIFY, LEFT }`.
- **Decoding:**
  - `\uN` is a UTF-16 code unit;
  - skip the `\ucN` fallback characters (`\'xx` or `?`) that follow it;
  - ignore raw CR and LF;
  - skip the `\header` and `\footer` groups;
  - NFC-normalize each run's text, so presentation forms such as U+FB35 become letter plus point.

- [ ] **Step 1:** Write the tests against `sources/mincha.rtf`:
  - `footnoteCount`: 23 footnotes;
  - `cantillationSurvives`: 168 code points in U+0591 to U+05AF;
  - `noPresentationForms`: no code point in U+FB1D to U+FB4F;
  - `title`: the first paragraph is centered and boxed, with text `מנחה לחול`;
  - `boldOpening`: the paragraph starting `תָּנוּ` begins with a bold run;
  - `shadedLabels`: the shaded paragraphs include one whose text is `T - Between Rosh Ashana and Yom Kippur`;
  - `columns`: the paragraphs with `(In summer` and `(In winter` share one `columnGroup`;
  - `noHeaderText`: no paragraph is the running header `מנחה` alone.
- [ ] **Step 2:** Run `./gradlew :converter:test`. Expected: FAIL.
- [ ] **Step 3:** Implement the reader as a small hand-written tokenizer (groups, control words, `\u`, text). No RTF library.
- [ ] **Step 4:** Run the tests again. Expected: PASS.
- [ ] **Step 5:** Commit `Read DavkaWriter RTF exports into paragraphs and runs.`, then PR.

### Task 11: Build the prayer from the document: structure, labels, customs

**Files:**
- Create `converter/…/structure/PrayerBuilder.kt`, `converter/…/structure/Segmenter.kt` and `converter/…/labels/LabelTable.kt`.
- Create `book/labels.tsv`, `book/responses.tsv` and `book/alt-wordings.tsv` (Task 12 adds the footnote rows).
- Test: `UT_PrayerBuilder.kt` and `UT_LabelTable.kt`.

**Interfaces:**
- **Consumes:** `RtfDocument` (Task 10) and the model (Task 4).
- **Produces:**
  - `fun buildPrayer(doc: RtfDocument, prayerId: String, title: String, service: Service, labels: LabelTable): BuildResult`;
  - `data class BuildResult(val prayer: Prayer, val footnotes: List<PendingNote>, val pageRefs: List<PageRef>)`. Notes and page links are completed by Tasks 12 to 14;
  - `data class PendingNote(val tmpId: String, val runs: List<Run>, val text: String)`: the prayer holds `NoteRef(tmpId)` at the anchor, and `text` is the note's plain NFC text, for the kind table;
  - `data class PageRef(val prayerId: String, val segmentId: String, val page: Int?, val nextPage: Boolean, val text: String)`: a reference found in a rubric (`page` null when `nextPage`). The rubric holds a `Link(runs, targetId = null)` for it;
  - `class LabelTable(rows: List<LabelRow>)` with `fun conditionFor(label: String): Condition?`;
  - `data class LabelRow(val label: String, val condition: Condition)`, read from `book/labels.tsv` (columns: exact label text, rule, negated, custom, role);
  - `class ConversionException(message: String)`.
- **Mapping:**

  | In the export | Becomes |
  |---|---|
  | Centered Hebrew paragraph | `Heading` |
  | Boxed title | `Heading(level = 1)` |
  | Hebrew paragraph | `Paragraph`. `Segmenter` splits it into `Segment`s after each `:` (sof pasuk) and at each line of a poem-like run (Ashre). |
  | An English-only paragraph, or a parenthesized English run | `Rubric`. `WHO_SAYS` when its text matches a `labels.tsv` row with a role, otherwise `INSTRUCTION`. |
  | A rubric whose opening matches a labels row ("On Fast Days", "On Erev Shabbat") | That rubric gets the row's condition (D20). |
  | A run of shaded paragraphs whose first is a label | `Conditional(condition = labels.conditionFor(label))`. A leading `R - ` or `T - ` sets `custom`. |
  | Paragraphs sharing a `columnGroup`, each starting with a label | One `Conditional` per column, with `labels.conditionFor(label)`. `labels.tsv` has "In summer" → `BAREKHENU_SUMMER`, "In winter" → the same `negated`, "summer" → `MORID_HATAL`, "winter" → the same `negated` (D23). |
  | `{ R - … }` and `[ T - … ]`, and bare `{ … }` (Rhodesli) and `[ … ]` (Turkish) | A `Variant` with the one custom's runs; the other custom has none. The letter and dash may be a separate English run, and the brackets are in logical order (the RTF's `[` closes a Turkish run, its `]` opens it). Each bare one is listed in the report. |
  | `(נ״א …)` (also with `"` for `״`) | A `Choice` (D24): `options[1]` is the text after נ״א; `options[0]` is the printed words just before it, as many as `book/alt-wordings.tsv` gives for that reading (keyed by the נ״א text; it fails if the row is missing or the words do not match) |
  | A parenthesized Hebrew run listed in `book/responses.tsv` (Mincha: `לִבְרָכָה`) | A `Response` (D25). Any other parenthesized Hebrew run that is not נ״א fails, so nothing is guessed. |

  Ids are placeholders here (`<prayerId>.tmp.<n>`); Task 13 assigns the permanent ones.
- **Fails with `ConversionException`** naming the text, for:
  - an unknown label on a shaded run;
  - an unclosed `{ R -` or `[ T -`, or a bare `{` or `[` with no partner in the same paragraph;
  - a `R - ` or `T - ` prefix with an unknown rest.

- [ ] **Step 1:** Write the tests:
  - Against the Mincha export:
    - `tenDaysTurkishBox`: a `Conditional` with `rule = TEN_DAYS_OF_REPENTANCE`, `custom = TURKISH`;
    - `aneinuRoles`: two `PUBLIC_FAST` conditionals, one with `HAZZAN_REPETITION` and one with `INDIVIDUAL`;
    - `barekhenuPair`: one summer and one negated conditional;
    - `moridHaTalPair`: a `MORID_HATAL` conditional holding `מוֹרִיד הַטָּל` and a negated one holding `מַשִּׁיב הָרֽוּחַ וּמוֹרִיד הַגֶּֽשֶׁם`;
    - `fastDayRubricIsConditional`: the "On Fast Days, Birkat Ko…" rubric has `rule = PUBLIC_FAST`;
    - `ashreSegments`: the Ashre paragraph has one segment per verse;
    - `kedushaChoice`: the Kedusha holds a `Choice` with `options[0]` `כַּכָּתוּב` and `options[1]` `וְכֵן כָּתוּב`, and Alenu one with `לְהֶֽבֶל` and `לָהֶֽבֶל`;
    - `moridHaTalResponse`: each Morid HaTal conditional ends with a `Response` holding `לִבְרָכָה`;
    - `unknownParenthesizedHebrewFails`;
    - `vidduiTurkishAdditions`: the Vidui holds two `Variant`s, each with only `TURKISH`, whose text is `וְאַנְשֵׁי בֵיתֵֽינוּ` and `לֵיצָנוּת וְנִבְלוּת הַפֶּה,`.
  - On small inline strings built in the test:
    - `unknownLabelFails`;
    - `unclosedCustomFails`;
    - `inlineVariant`;
    - `bareBracketIsTurkish` and `bareBraceIsRhodesli`;
    - `unclosedBareBracketFails`.
- [ ] **Step 2 (REQUIRES A HUMAN):** Fill `labels.tsv` with Mincha's labels (Section 2.1 of the design). The maintainer reviews the table.
- [ ] **Step 3:** Run, implement, and run again until the tests pass.
- [ ] **Step 4:** Commit `Build a prayer's structure from the export, with labels and customs.`, then PR.

### Task 12: Footnotes by kind

**Files:**
- Create `converter/…/notes/NoteKinds.kt` and `book/note-kinds.tsv`.
- Test: `UT_NoteKinds.kt`.

**Interfaces:**
- **Produces:**
  - `fun proposeKind(noteText: String): NoteKind`:
    - `SOURCE` when it matches a book name followed by chapter numbers (`Exodus 30, 34-36`);
    - `ALT_WORDING` when it starts with "Some say";
    - `WHEN` when it contains "summer", "winter", "From … until" or a month name with a date;
    - otherwise `ACTION`.
  - `class NoteKindTable(rows)`, keyed by the note's NFC text with whitespace collapsed, with `kindOf(text): NoteKind?`.
  - `fun attachNotes(result: BuildResult, kinds: NoteKindTable): Prayer`:
    - fills `Prayer.notes` and `NoteRef`s;
    - sets `attachedTo` for a `WHEN` note anchored inside a `Conditional` or on its label;
    - turns each `ALT_WORDING` note into a `Choice` (D24): `book/alt-wordings.tsv` (columns: the note's text, the printed words it replaces) gives the printed words; they must follow the note's anchor exactly; `options[0]` is them and `options[1]` is the note's wording without "Some say". The note itself is dropped;
    - throws `ConversionException` listing every note whose text has no row, with the proposed kind beside each, every `ALT_WORDING` note with no `alt-wordings.tsv` row, and every row whose printed words do not follow the anchor.

- [ ] **Step 1:** Write the tests:
  - `proposals`: `Exodus 30, 7-8` → `SOURCE`; `Some say …` → `ALT_WORDING`; the summer date note → `WHEN`; `Raise the heels slightly.` → `ACTION`;
  - `unreviewedFails`: the message lists the note and its proposal;
  - `minchaAllReviewed`: the Mincha export with the committed tables converts; the summer and winter notes of both Barekhenu and Morid HaTal are `attachedTo` their conditionals;
  - `ataChonenChoice`: the fourth blessing holds a `Choice` whose `options[0]` is `דֵּעָה וּבִינָה וְהַשְׂכֵּל` and `options[1]` is `חׇכְמָה בִּינָה וָדָֽעַת`, and no `ALT_WORDING` note is left;
  - `altWordingMismatchFails`: a row whose printed words are not at the anchor fails, naming the note.
- [ ] **Step 2 (REQUIRES A HUMAN):** Run the converter once to print the proposals. The maintainer reviews them, and the table is committed.
- [ ] **Step 3:** Implement, then run the tests until they pass.
- [ ] **Step 4:** Commit `Attach footnotes by kind from a reviewed table.`, then PR.

### Task 13: Permanent ids

**Files:**
- Create `converter/…/ids/IdMap.kt` and `book/ids.tsv`.
- Test: `UT_IdMap.kt`.

**Interfaces:**
- **Produces:**
  - `fun assignIds(prayer: Prayer, previous: IdMap): IdAssignment`;
  - `data class IdAssignment(val prayer: Prayer, val map: IdMap, val added: List<String>, val removed: List<String>, val changed: List<String>)`.
- **The id map:** one row per id, with columns id, kind (section, heading, segment, note, choice, choice option), parent id, fingerprint and text.
  - The fingerprint is the text with nikud, cantillation and punctuation removed.
- **Matching, in order within the prayer:**
  1. same fingerprint;
  2. otherwise, a fingerprint at edit-distance ratio 0.9 or better with the same parent.

  A match keeps its id. A match at 2 is listed in `changed`.
- **New ids** are `<prayerId>.<nearest heading slug>.<n>`, with `n` counting within that heading, for example `mincha.ashre.3`. Heading slugs come from a `slug` column the maintainer can edit in the map; the default is a transliteration-free running number, `h7`.
- **Ids are never reused.**

- [ ] **Step 1:** Write the tests, on edited copies of Mincha built in the test:
  - `stableOnRerun`: the same export twice gives identical ids;
  - `spellingFixKeepsId`: one changed letter in a verse keeps that segment's id, listed in `changed`;
  - `insertedSegmentGetsNewId`: a new verse gets an id and everything else keeps theirs;
  - `removedListed`;
  - `idsNeverReused`: remove a verse, convert, re-add it, convert, and it gets a new id;
  - `choiceIdStable`: re-converting keeps the `Choice` and option ids, so a saved wording preference still applies.
- [ ] **Step 2:** Run, implement, and run again until the tests pass.
- [ ] **Step 3:** Commit `Give sections, headings, segments, notes and wording choices permanent ids.`, then PR.

### Task 14: Page map, pending links, the whole-book run and the report

**Files:**
- Create `converter/…/links/PageMap.kt` and `converter/…/Main.kt`.
- Create `book/page-map.tsv`, `book/pending-links.tsv` and `book/contents.tsv`.
- Test: `UT_PageMap.kt` and `UT_Convert.kt`.

**Interfaces:**
- **Produces:**
  - `fun resolveLinks(prayers: List<Prayer>, refs: List<PageRef>, pages: PageMap): LinkResult`, with `PageRef` from Task 11;
  - `data class LinkResult(val prayers: List<Prayer>, val pending: List<PageRef>, val newlyResolved: List<PageRef>)`;
  - `fun main(args: Array<String>)`:
    - reads every `sources/*.rtf` listed in `book/contents.tsv`, whose columns are file, prayerId, title, service and section path, for example `Weekday/Mincha`;
    - runs Tasks 10 to 13 for each;
    - resolves links;
    - writes `generated/book.json`, `generated/<prayerId>.json`, `book/ids.tsv` and `book/pending-links.tsv`;
    - writes `generated/report.md`: ids added, removed and changed, links newly resolved, links still pending;
    - exits non-zero on any `ConversionException`.
- **Page references:** "page N", "pg. N" and "(See page N)" are recognized. "Next page" and "top of next page" resolve to the next segment after the rubric, within the same prayer.
- **The page map:** each row is a page and the id of the first unit on that page. Its pages are filled in by hand from the 507-page edition's PDF.
- **Resolving a reference:**
  - a page with a row whose id exists becomes a `Link` to it;
  - a page with no row, or whose id is not converted yet, stays a pending link;
  - a page with a row whose prayer is converted but whose id is unknown throws `ConversionException`.
- **"Skip to" / "go to" rubrics** whose condition the rules evaluate (the Tachanun skip) are not links. `labels.tsv` gives them a condition, and the resolver drops them (D19).
- **The Gradle task** is `./gradlew :converter:run`, with the working directory at the repository root.

- [ ] **Step 1:** Write the tests:
  - `pendingWhenTargetMissing`;
  - `resolvesWhenTargetConverted`: add a second invented prayer and its page row, and the reference moves from pending to `newlyResolved`;
  - `unknownIdInConvertedPrayerFails`;
  - `nextPageResolves`;
  - `convertWholeBook`: running `main` on the repository writes a `book.json` whose sections include `Weekday/Mincha`, and a `mincha.json` that `BookJson.decodePrayer` reads.
- [ ] **Step 2 (REQUIRES A HUMAN):** Fill `page-map.tsv` for Mincha's pages, and the pages Mincha refers to that are already converted (none). The maintainer checks it against the PDF.
- [ ] **Step 3:** Implement, then run the tests until they pass.
- [ ] **Step 4:** Run `./gradlew :converter:run` and commit the generated files.
- [ ] **Step 5 (REQUIRES A HUMAN):** The maintainer reads `generated/report.md`.
- [ ] **Step 6:** Commit `Resolve page references, convert the whole book, and write the report.`, then PR.

---

## Milestone E: The reader (public repository, `sidur` flavor)

### Task 15: Compose in `:ZehutYosef`, the book loader, and a first screen

**Files:**
- Modify `gradle/libs.versions.toml`, adding:
  - the `kotlin-compose` plugin (version `kotlin`);
  - `androidx-compose-bom`;
  - `compose-material3`;
  - `compose-ui-tooling-preview`;
  - `activity-compose`;
  - `lifecycle-viewmodel-compose`.

  Use the current stable versions, chosen when the task runs.
- Modify `ZehutYosef/build.gradle.kts`: apply the compose plugin, add those dependencies, and add `implementation(project(":PrayerEngine"))`.
- Modify `ZehutYosef/src/sidur/AndroidManifest.xml`: the launcher becomes `.reader.ReaderActivity`. `ZehutYosefActivity` stays declared, not as the launcher.
- Create `ZehutYosef/src/sidur/kotlin/com/gindin/zehutyosef/reader/ReaderActivity.kt`, `BookRepository.kt`, `PrayerScreen.kt` and `ReaderTheme.kt`.
- Test: `ZehutYosef/src/testSidur/kotlin/…/reader/UT_BookRepository.kt` and `PrayerScreenSnapshotTest.kt`. The snapshot uses the sample book, with a golden under `ZehutYosef/screenshots/`.

**Interfaces:**
- **Produces:**
  - `class BookRepository(assets: AssetManager)` with `fun book(): Book` and `fun prayer(id: String): Prayer` (from `book/…` assets, via `BookJson`);
  - `@Composable fun PrayerScreen(prayer: Prayer, style: ReaderStyle)`;
  - `data class ReaderStyle(val textScale: Float = 1f, val noteStyle: NoteStyle = NoteStyle.MARKER, val theme: ThemeChoice = ThemeChoice.SYSTEM)`;
  - `enum class NoteStyle { MARKER, INLINE }`;
  - `enum class ThemeChoice { SYSTEM, LIGHT, DARK, SEPIA }`.
- **Look (design 6.4):**
  - right-to-left Hebrew;
  - bold runs bold;
  - centered headings;
  - rubrics as small muted left-to-right English;
  - a `Response` (D25) in parentheses, in the muted color, with the content description "Congregation responds" before its text;
  - space between paragraphs;
  - Taamey Frank CLM, loaded from `assets/fonts/TaameyFrankCLM-Medium.ttf`. (The reader offers all four bundled fonts, with Taamey Frank CLM as the default and a size factor per font; Task 20.)
- **Base size:** at `textScale = 1`, a typical Mincha line holds 9 to 10 words on a 411 dp-wide screen (D6).

- [ ] **Step 1:** Write the tests:
  - `UT_BookRepository.loadsSampleBook`;
  - `PrayerScreenSnapshotTest`: `lightDefault`, `darkDefault` and `largestText` (textScale 2.0).
- [ ] **Step 2:** Run `./gradlew :ZehutYosef:testSidurDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Implement, and record the goldens with `recordRoborazziDebug` (a new screen; say so in the PR).
- [ ] **Step 4 (REQUIRES A HUMAN, O4):** Install `sidurDebug` with the real text on a phone. Compare Taamey Frank CLM and Shlomo at the default size, and check the density against today's Bar Mitzvah app. The maintainer picks the font and approves the density.
- [ ] **Step 5:** Run the global gates; the `barMitzvah` goldens are unchanged. Commit `Add the Compose siddur reader's first screen to the sidur app.`, then PR.

### Task 16: The day: location, sunset, nightfall and the fallback

**Files:**
- Create `ZehutYosef/src/sidur/kotlin/…/day/DayProvider.kt` and `day/Clock.kt`.
- Modify the `sidur` manifest: add `ACCESS_COARSE_LOCATION`.
- Modify `ZehutYosef/build.gradle.kts`: add `implementation(project(":ZmanAndroid"))`.
- Test: `ZehutYosef/src/testSidur/kotlin/…/day/UT_DayProvider.kt`.

**Interfaces:**
- **Consumes:**
  - `FusedLocationSource` with `request = APPROXIMATE_REQUEST` (Task 3);
  - an elevation policy that always returns 0 (sea-level sunset);
  - `HebrewCalendar.getForDate(Calendar)`;
  - `HebrewDate.getZmanim(location)` for `Zmanim.Type.Shkia` and `Zmanim.Type.TzaitHacochavim` defaults.
- **Produces:**
  - `class DayProvider(clock: Clock, location: suspend () -> ZmanimLocation?)`;
  - `suspend fun dayFor(service: Service, chosenCivilDate: LocalDate? = null): LiturgicalDay`;
  - `data class LiturgicalDay(val date: HebrewDate, val service: Service, val source: DaySource)`;
  - `enum class DaySource { LOCATION, FALLBACK_HOUR, CHOSEN_DATE }`.
- **Rules (D10, D17, O5):**
  - Time is the clock's instant in the location's time zone, or the device's time zone when there is no location.
  - **Arvit:** the next Hebrew date from sunset onward.
  - **Mincha:** the civil day's Hebrew date until nightfall (tzeit), then the next.
  - **Shacharit:** the civil day's.
  - **Without a location:** the boundary for both Arvit and Mincha is 19:00 local.
  - **A chosen civil date:** that date's Hebrew date, plus one for Arvit, and `source = CHOSEN_DATE`.
  - The location lookup times out with `FusedLocationSource.DEFAULT_TIMEOUT`, and then falls back.

- [ ] **Step 1:** Write the tests, with a fixed location (an invented point at latitude 40.0, longitude -75.0, in `America/New_York`) and fixed instants:
  - `minchaAfterSunsetBeforeTzeitOnFriday`: the date is Friday's, and `ZmanLibRules(date, MINCHA).holds(EREV_SHABBAT)`;
  - `arvitAfterSunsetOnFriday`: the date is Shabbat's;
  - `minchaAfterTzeit`: the next date;
  - `noLocationBefore19`, `noLocationAfter19`;
  - `locationTimeZoneWins`: the device is in UTC and the location in New York, and New York's sunset decides;
  - `chosenDateArvit`: a chosen Tuesday for Arvit gives Wednesday's Hebrew date;
  - `locationTimesOut`: the location never answers, and the result is `FALLBACK_HOUR`.
- [ ] **Step 2:** Run the tests. Expected: FAIL.
- [ ] **Step 3:** Implement. The permission request uses the platform dialog once, the way Zmanim does. Denying it leaves the fallback in place.
- [ ] **Step 4:** Run the tests again. Expected: PASS. Then run the global gates.
- [ ] **Step 5:** Commit `Work out the siddur's day from the user's sunset and nightfall.`, then PR.

### Task 17: Show the day's Mincha, with the date in the header

**Files:**
- Create `…/reader/ReaderViewModel.kt` and `…/reader/DateHeader.kt`.
- Modify `PrayerScreen.kt` and `ReaderActivity.kt`.
- Test: `UT_ReaderViewModel.kt` and `PrayerScreenSnapshotTest` (new cases).

**Interfaces:**
- **Consumes:** `DayProvider` (Task 16), `ZmanLibRules` and `resolve` (Tasks 5 and 6), and `BookRepository`.
- **Produces:**
  - `class ReaderViewModel(repo: BookRepository, days: DayProvider, settings: ReaderSettings)` with `val state: StateFlow<ReaderState>` and `fun chooseDate(date: LocalDate?)`;
  - `data class ReaderState(val day: LiturgicalDay, val prayer: Prayer /* resolved */, val style: ReaderStyle)`.
- **The header** shows the Hebrew date in Hebrew, formatted as `:ZmanLib`'s formatters do for today's app. Tapping it opens a Material 3 `DatePickerDialog` (Gregorian, D21). Choosing a date calls `chooseDate`, and a "today" action clears it.

- [ ] **Step 1:** Write the tests:
  - `resolvesForTheDay`: on an invented fast day, the sample book's `PUBLIC_FAST` block is present; on an ordinary Tuesday, it is absent;
  - `choosingDateReResolves`;
  - snapshots `fastDay` and `ordinaryDay`.
- [ ] **Step 2:** Run the tests. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the tests again. Expected: PASS. Record the new goldens, then run the global gates.
- [ ] **Step 5:** Commit `Show the day's prayer in the reader, with a date header and picker.`, then PR.

### Task 18: Notes: markers and the bottom sheet, or inline

**Files:**
- Create `…/reader/Notes.kt`.
- Modify `PrayerScreen.kt`.
- Test: `NotesTest.kt` (a Compose UI test under Robolectric) and snapshot cases.

**Interfaces:**
- **Produces:**
  - `NoteStyle.MARKER`, the default (D3): each `NoteRef` draws a small marker, and tapping it opens a `ModalBottomSheet` titled by kind ("Source", "How to say it", "When", "Some say") with the note's runs.
  - `NoteStyle.INLINE`: `ACTION` notes are drawn as a quiet line after the segment that holds the ref, and the other kinds stay as markers.
- The marker has `contentDescription` "Note: <kind>".

- [ ] **Step 1:** Write the tests:
  - `tapMarkerShowsNote`;
  - `sheetDismisses`;
  - `inlineShowsActionNotesInline`;
  - `inlineKeepsSourceAsMarker`;
  - snapshots `markerSheetOpen` and `inlineStyle`.
- [ ] **Step 2:** Run the tests. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the tests again. Expected: PASS. Then run the global gates.
- [ ] **Step 5:** Commit `Show notes as markers with a bottom sheet, or inline as a setting.`, then PR.

### Task 19: Table of contents and bookmarks

**Files:**
- Create `…/reader/Contents.kt`, `…/bookmarks/BookmarkStore.kt` and `…/bookmarks/Bookmarks.kt`.
- Create `ZehutYosef/src/sidur/res/xml/backup_rules.xml` and `data_extraction_rules.xml`, and reference them from the `sidur` manifest.
- Test: `UT_BookmarkStore.kt`, `ContentsTest.kt` and `BookmarksTest.kt`.

**Interfaces:**
- **Produces:**
  - `class BookmarkStore(prefs: SharedPreferences)`, file `bookmarks`, holding one JSON value `bookmarks_v1`, a list of `Bookmark`:
    - `fun all(): List<Bookmark>`;
    - `fun add(Bookmark)`;
    - `fun remove(id: String)`;
  - `data class Bookmark(val segmentId: String, val prayerId: String, val label: String, val sectionPath: List<String>)`.
- **The drawer** (`ModalNavigationDrawer`, opened from the top bar) lists `Book.sections` as a tree, then the selected prayer's headings, then the bookmarks. Choosing one scrolls the `LazyColumn` to that block.
- **Adding a bookmark:** a long press on a segment, or the top-bar bookmark button for the segment at the top of the screen. Its default label is the nearest heading.
- **A bookmark whose segment is gone** (not in the resolved prayer: removed by an export, or hidden by the custom or the day) scrolls to the nearest existing section in `sectionPath`, and shows a snackbar "That place isn't in today's text; showing <section>".
- **Backup:** the backup rules include the `bookmarks` and `reader_settings` preference files.

- [ ] **Step 1:** Write the tests:
  - `storeRoundTrips`;
  - `storeIgnoresUnknownVersionKey`;
  - `drawerJumpsToHeading`;
  - `bookmarkJumps`;
  - `missingBookmarkFallsBack` (Review Focus 3);
  - `variantHiddenFallsBack`: a bookmark on a Turkish-only segment with the Rhodesli custom.
- [ ] **Step 2:** Run the tests. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the tests again. Expected: PASS. Then run the global gates.
- [ ] **Step 5:** Commit `Add the table of contents and bookmarks to the reader.`, then PR.

### Task 20: Settings

**Files:**
- Create `…/settings/ReaderSettings.kt` and `…/settings/SettingsScreen.kt`.
- Test: `UT_ReaderSettings.kt` and `SettingsScreenTest.kt`.

**Interfaces:**
- **Produces:** `class ReaderSettings(prefs: SharedPreferences)`, file `reader_settings`, with keys suffixed `_v1`:
  - `custom: Custom`, default `RHODESLI` (O1);
  - `noteStyle: NoteStyle`, default `MARKER`;
  - `theme: ThemeChoice`, default `SYSTEM`;
  - `textScale: Float`, default 1.0, range 0.7 to 2.0;
  - `keepScreenOn: Boolean`, default true;
  - `useLocation: Boolean`, default true. When false, `DayProvider` gets no location;
  - `wordings: Map<String, String>` (D24), one key per choice, `wording_<choiceId>_v1`, default empty (the printed wording); `fun setWording(choiceId: String, optionId: String)`;
  - `val changes: Flow<ReaderStyle>`.
- **The screen** is reached from the top bar. It uses the plain Material 3 list style, and applies changes immediately.

- [ ] **Step 1:** Write the tests:
  - `defaults`;
  - `persistsEachSetting`;
  - `textScaleClamped`;
  - `switchingCustomReResolves`;
  - `locationOffUsesFallback`;
  - `wordingListsEveryChoice`: the screen's wording section lists each `Choice` in the loaded book, and picking one re-resolves the prayer;
  - `wordingFromMarker`: tapping a choice's marker in the text opens the sheet, and picking there persists the same setting.
- [ ] **Step 2:** Run the tests. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the tests again. Expected: PASS. Then run the global gates.
- [ ] **Step 5:** Commit `Add the reader's settings.`, then PR.

### Task 21: Accessibility, on-device tests, R8, and the first real build

**Files:**
- Modify the `sidur` flavor's on-device tests: `ZehutYosef/src/androidTestSidur/…/ReaderSmokeTest.kt`, which opens the reader, opens the drawer, and jumps to a heading.
- `LaunchSmokeTest` and the other existing tests are moved to `androidTestBarMitzvah` if they assume the old launcher.
- Modify `ZehutYosef/proguard-rules.pro` and `ZehutYosef/r8-kept-names.txt`: the `kotlinx.serialization` serializers of the model, if R8's output drops them. `checkR8KeptNames` decides.

- [ ] **Step 1:** Add the semantics:
  - headings are `heading()`, so TalkBack can move by heading;
  - each segment is one node;
  - the text scale follows the system font scale multiplied by `textScale`.
- [ ] **Step 2:** Add tests:
  - `largestTextApi24Test`: an on-device snapshot-free check that no text node is clipped at `textScale = 2.0` with the largest system font, in the API 24 emulator job (Review Focus 5);
  - `ReaderSmokeTest`.
- [ ] **Step 3:** Run both emulator jobs and the minified job. Expected: PASS.
- [ ] **Step 4 (REQUIRES A HUMAN):**
  - build `sidurRelease` with `zehutyosef.textDir` set, and install it on a phone;
  - read weekday Mincha against the PDF;
  - check one fast day, one Rosh Chodesh and one Erev Shabbat with the date picker;
  - switch the custom;
  - try both note styles.

  The maintainer signs off.
- [ ] **Step 5:** Update the design's status line and this plan's task status notes. Commit `Finish the Mincha reader: accessibility and on-device tests.`, then PR.

**Status (2026-12-09):** Steps 1, 2 and 5 are done; Step 3 runs in CI after the push, and Step 4 is the maintainer's. Calls made while building it, each within the design:
- Headings carry `heading()`. A paragraph is one node, as the text already drew it. The text scale already followed the system font scale, because every size is in sp, multiplied by the setting's `textScale` and the font's size factor.
- A clickable's touch bounds, and the bounds a screen reader gets for it, are widened to 48 dp by Compose, so the markers (24 dp boxes around a 10 dp dot), the top bar's buttons and the bookmark's remove button needed no change of size. `AccessibilityTest` asserts the touch bounds, the buttons' labels (all from string resources) and their roles.
- The settings screen's text size slider is labeled and says its value. While the settings are open the reader is taken out of the accessibility tree (`SettingsOverlay`), and it keeps its place in the prayer.
- `ReaderSmokeTest` replaces the launch test and also opens the drawer and jumps to a heading. `LargestTextTest.largestTextApi24Test` hosts the reader in a plain activity at font scale 2.0 and text scale 2.0 and checks the text layouts and bounds. Its host activity is declared in `androidTestSidur/AndroidManifest.xml`, and `proguard-androidTest-app.pro` keeps what the test calls directly, for the `releaseCheck` build.
- `LaunchSmokeTest`, `DrawerBackTest` and `AboutScreenTest` stay in `androidTest`: they start `ZehutYosefActivity` by class, which the `sidur` flavor still contains, so they run in both flavors.
- `checkR8KeptNames` needed no new rule: R8's output keeps what the book's JSON reading needs.
- The sidur book staging copies only `*.json` from the text repository's `generated/`, which also holds the converter's report.

---

## Order and dependencies

- Tasks 0 and 1 first.
- Then Milestone B (Tasks 2 and 3) and Milestone C (Tasks 4 to 7) in either order.
- Milestone D needs Task 4 merged (Task 9 pins it).
- Tasks 15 to 21 need C. Task 16 also needs B.
- The first real build (Task 21, Step 4) needs D.
