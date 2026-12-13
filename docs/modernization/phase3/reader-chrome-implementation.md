# The reader's top bar, drawer and bookmarks: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Material icons, a contrasting top bar with the date in it, a drill-in drawer with the
settings pinned at its bottom, and bookmarks toggled on headings.

**Architecture:** Everything is in the `sidur` flavor's reader (`ZehutYosef/src/sidur/kotlin`).
Icons are vector drawables in `ZehutYosef/src/sidur/res/drawable`. The drawer's views are a stack
held in the reader's state and switched with `AnimatedContent`. Bookmarks keep their store and
fallback logic, keyed by a heading's id instead of a segment's.

**Tech Stack:** Kotlin, Jetpack Compose with Material 3 (BOM 2026.06.01), Robolectric Compose
tests, Roborazzi.

**Spec:** `docs/modernization/phase3/reader-chrome-design.md` (and D27 in `phase-3-design.md`).

## Global Constraints

- Each task is its own commit and its own stacked PR, on top of the PR before it (the first on
  `phase3-note-sheet-insets`). PRs merge with "Rebase and merge".
- Every clickable control has a content description and a touch target of at least 48dp
  (`AccessibilityTest`), except the drawer's heading rows, which are many and short and so 40dp. Every text color passes the 4.5:1 contrast ratio on its background.
- No real siddur text in tests or screenshots: tests read `sampleBook()`.
- Screenshot goldens change only where the task changes the look; re-record them with
  `recordRoborazziSidurDebug` and say so in the PR.
- `./gradlew --max-workers=2 ktfmtCheck detekt :ZehutYosef:testSidurDebugUnitTest
  :ZehutYosef:verifyRoborazziSidurDebug :ZehutYosef:compileSidurDebugAndroidTestKotlin` passes
  before every commit. Mutation-check every new test.
- Icons are the Material Icons' 24dp paths (Apache 2.0), as `<vector>` drawables, tinted by the
  caller; the back arrow has `android:autoMirrored="true"`.

## Review Focus

- Reopening the drawer after drilling into a view shows the first view again (Task 2 test).
- Back while the drawer shows a sub-view goes up one view and does not close the drawer or the
  app (Task 2 test).
- Removing a bookmark in the drawer's Bookmarks view empties the icon on its heading in the text
  (Task 3 test).
- A bookmarked heading that a later export or the day hides falls back to the nearest section, and
  says so (Task 3 `UT_Bookmarks` test).
- At the largest text size, a long title gives way to the date in the top bar: the title ellipsizes
  and the date stays whole (Task 1 test).

---

### Task 1: Icons, a contrasting top bar, and the date in it

**Files:**
- Create: `ZehutYosef/src/sidur/res/drawable/ic_menu.xml`, `ic_settings.xml`, `ic_bookmark.xml`,
  `ic_bookmark_border.xml`
- Modify: `reader/ReaderTheme.kt` (palette), `reader/Contents.kt` (`TopBar`, `ReaderContent`),
  `reader/DateHeader.kt` (becomes the top bar's date), `res/values/strings.xml` as needed
- Test: `testSidur/.../reader/UT_ReaderColorScheme.kt`, `DateHeaderTest.kt`, `AccessibilityTest.kt`,
  `ContentsTest.kt`; goldens

**Interfaces:**
- Produces: `Palette(background, text, muted, bar, accent)`; the scheme maps `bar` to
  `primaryContainer`, `text` to `onPrimaryContainer`, and `accent` to `tertiary`.
- Produces: `@Composable internal fun TopBarDate(day: LiturgicalDay, chosenDate: LocalDate?,
  onChooseDate: (LocalDate?) -> Unit, modifier: Modifier = Modifier)` in `DateHeader.kt`, tagged
  `DATE_HEADER_TAG`; `DateHeader` is removed.

- [ ] **Step 1: Write the failing tests**
  - `UT_ReaderColorScheme.barContrastsWithThePageAndCarriesItsText`: for each `ThemeChoice` (both
    system settings), `primaryContainer != background`, and the contrast of `onPrimaryContainer` and
    `tertiary` on `primaryContainer` is at least 4.5.
  - `DateHeaderTest.todayInTheCalendarClearsTheChosenDate`: with a chosen date, tap the date, then
    the calendar's "Today" button; `onChooseDate` hears `null`. And `noTodayButtonOutsideTheCalendar`:
    with a chosen date, no node has the text "Today" until the date is tapped.
  - `ContentsTest.dateIsInTheTopBar`: the `DATE_HEADER_TAG` node's top is within the top bar (above
    the prayer list's top).
  - `AccessibilityTest.topBarButtonsHaveLabelsAndFingerSizedTouchTargets` keeps passing with icons.
  - `ContentsTest.aLongTitleGivesWayToTheDate`: at text scale 2 with a 200-character title, the
    date node's width equals its width with a short title.
- [ ] **Step 2: Run them and see the new ones fail.**
- [ ] **Step 3: Implement.** Bar colors: light `0xFFE8E8E8`, sepia `0xFFE6DABF`, dark `0xFF404040`
  (adjust if a contrast check fails). Accent: light `0xFF1A56A8`, sepia `0xFF8A4B14`, dark
  `0xFF9CC3F5`. `TopBar` is a `Row` on `primaryContainer` with `IconButton`s and `Icon`s; the title
  takes `weight(1f)` and ellipsizes; the date column is end-aligned, Hebrew date in 14sp, the day's
  description under it in 12sp in the bar's text color, both in `tertiary`/accent when `chosenDate` is
  set. The calendar's dismiss slot holds "Today" (only when a date is chosen) and "Cancel". The star
  and settings buttons stay in the bar for now, as icons.
- [ ] **Step 4: Run the tests and see them pass; re-record the goldens; check them by eye.**
- [ ] **Step 5: Commit** "Give the reader's top bar Material icons, its own color and the date."

### Task 2: A drawer of views, with the settings at its bottom

**Files:**
- Create: `reader/DrawerView.kt` (the drawer's views), `res/drawable/ic_arrow_back.xml`,
  `ic_chevron_right.xml`
- Modify: `reader/Contents.kt` (drawer content moves out; settings leaves the top bar)
- Test: `ContentsTest.kt`, `BookmarksTest.kt`, `AccessibilityTest.kt`; goldens

**Interfaces:**
- Produces: `internal sealed interface DrawerView { data object Main; data object Bookmarks;
  data class Sections(val parentId: String?) }`.
- Produces: `internal fun prayerTitle(sections: List<Section>, prayerId: String): String?`: the
  title of the first section, depth first, whose `prayerId` is that id and has no `anchorId`.
- Consumes: `ReaderActions` (`toc` is replaced by the section tree, `headings`, `saved`,
  `openSection`, `openBookmark`, `remove`, `scrollTo`).

- [ ] **Step 1: Write the failing tests** (in `ContentsTest` unless named):
  - `firstViewHasBookmarksAllPrayersAndThisPrayersHeadings`: rows "Bookmarks", "All prayers", a
    caption with the prayer's title, then each heading; no top-level book section rows.
  - `allPrayersDrillsIntoTheSections`: tap "All prayers", see the top sections; tap one with
    children, see its children; tap a prayer's section, it opens.
  - `backGoesUpOneView`: drill into All prayers and one level; press Back twice; the first view
    shows and the drawer is still open.
  - `reopeningTheDrawerShowsTheFirstView`: drill into Bookmarks, close the drawer, open it; the
    first view shows.
  - `settingsIsAtTheBottomOfEveryView`: the settings row calls `onOpenSettings` from each view; its
    bottom is within 1dp of the drawer's bottom (less the navigation bar inset); the top bar has no
    settings button.
  - `BookmarksTest.bookmarksViewListsLabelAndPrayer`, `bookmarksViewSaysHowToAddOne` (empty),
    `bookmarksRowCountsThem`.
  - `UT_PrayerTitle` for `prayerTitle`.
- [ ] **Step 2: Run them and see them fail.**
- [ ] **Step 3: Implement.** A `var view by remember { mutableStateOf<List<DrawerView>>(listOf(Main)) }`
  stack in `ReaderContent`, reset to `[Main]` when `drawerState.isClosed`; `BackHandler(enabled =
  drawerState.isOpen && stack.size > 1)` pops it. `AnimatedContent` slides forward views in from the
  end and back views in from the start. Sub-views have a header row with the back arrow and the
  view's name. Rows are 48dp tall (the first view's headings 40dp) with 16sp text and no extra padding; a row with children shows the
  chevron. Settings is a row with `ic_settings`, outside the scrolling list, under a divider.
- [ ] **Step 4: Run the tests and see them pass; re-record the goldens.**
- [ ] **Step 5: Commit** "Show the reader's drawer as views: this prayer, bookmarks and all prayers, with the settings at the bottom."

### Task 3: Bookmarks on headings

**Files:**
- Modify: `bookmarks/BookmarkStore.kt`, `bookmarks/Bookmarks.kt`, `reader/PrayerScreen.kt`,
  `reader/Contents.kt`, `reader/DrawerView.kt`, `res/values/strings.xml`
- Test: `UT_Bookmarks.kt`, `UT_BookmarkStore.kt`, `BookmarksTest.kt`, `AccessibilityTest.kt`,
  `UT_SegmentAt.kt` (deleted with `segmentIdAt` if nothing else uses it); goldens

**Interfaces:**
- Produces: `data class Bookmark(val headingId: String, val prayerId: String, val label: String,
  val sectionPath: List<String>)`, stored under `bookmarks_v2` with the JSON key `headingId`;
  `BookmarkStore.remove(headingId: String)`.
- Produces: `fun newBookmark(prayer: Prayer, sections: List<Section>, headingId: String): Bookmark?`
  (label is the heading's text) and `locateBookmark` finding the heading's block.
- Produces: `PrayerScreen`/`PrayerContent` take `bookmarked: Set<String>? = null` and
  `onToggleBookmark: (headingId: String) -> Unit = {}` in place of `onLongPressSegment`; with
  `bookmarked == null` headings have no toggle.

- [ ] **Step 1: Write the failing tests**
  - `UT_Bookmarks`: `foundHeadingIsItsBlock`, `missingHeadingFallsBackToNearestSection` (and the
    other fallback cases rewritten for headings), `newBookmarkIsLabelledByItsHeading`,
    `newBookmarkOfAMissingHeadingIsNull`.
  - `UT_BookmarkStore.readsAndWritesV2AndIgnoresV1`.
  - `BookmarksTest.headingToggleSavesAndShowsFilled`, `headingToggleAgainRemoves`,
    `removingInTheDrawerEmptiesTheHeadingsIcon`, `longPressSavesNothing`, `noBookmarkButtonInTopBar`.
  - `AccessibilityTest.headingToggleIsLabelledAndFingerSized`: content description "Bookmark
    <heading>", toggleable state on/off, 48dp target.
- [ ] **Step 2: Run them and see them fail.**
- [ ] **Step 3: Implement.** A heading is a `Box`: the text centered with 48dp padding on both
  sides, and an `IconToggleButton` at the physical right (`Alignment.CenterStart` under the
  right-to-left layout) showing `ic_bookmark` or `ic_bookmark_border` in `onSurfaceVariant`, the outline at 40% alpha.
  `ReaderActions.toggle(headingId)` adds or removes and updates `saved`; no snackbar. Remove the
  star, `saveTop`, `topSegmentId`, the long-press gesture and the "Bookmarked" string. The fallback
  snackbar stays.
- [ ] **Step 4: Run the tests and see them pass; re-record the goldens; update
  `ReaderSmokeTest`/`LargestTextTest` if they used the star.**
- [ ] **Step 5: Commit** "Bookmark a heading with the toggle beside it, not a paragraph with a long press."

### Task 4: Check on the emulator

- [ ] Build and install the debug APK with `adb install -r` (the user's data stays), run the
  on-device reader tests with `am instrument`, and check each change by eye in light, dark and
  sepia. Screenshots of the real text stay in the private repository's `.superpowers/sdd/converter/emu/`.
