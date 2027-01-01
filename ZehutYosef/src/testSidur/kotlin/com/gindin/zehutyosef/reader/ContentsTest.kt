/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Section
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.model.TextRun
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.bookmarks.BOOKMARKS_FILE
import com.gindin.zehutyosef.bookmarks.BookmarkStore
import com.gindin.zehutyosef.day.DaySource
import com.gindin.zehutyosef.day.LiturgicalDay
import com.gindin.zmanlib.calendar.HebrewCalendar
import java.time.LocalDate
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The largest system font scale Android offers. */
private const val LARGEST_FONT_SCALE = 2f

/** A prayer long enough to scroll: three headings, each over twenty invented paragraphs. */
internal val longPrayer =
  Prayer(
    id = "long",
    title = "Long prayer",
    service = Service.MINCHA,
    blocks =
      (1..3).flatMap { part ->
        listOf<com.gindin.prayerengine.model.Block>(Heading("h$part", "Invented part $part", 2)) +
          (1..20).map { n ->
            Paragraph(
              "p$part-$n",
              listOf(Segment("p$part-$n-s", listOf(TextRun("Invented line $part.$n")))),
            )
          }
      },
    notes = emptyList(),
  )

internal val longBook =
  Book(
    1,
    listOf(
      Section(
        "s-all",
        "Invented book",
        children =
          listOf(
            Section("s-1", "Invented chapter one", prayerId = "long"),
            Section("s-3", "Invented chapter three", prayerId = "long", anchorId = "h3"),
            Section("s-away", "Invented other prayer", prayerId = "away"),
          ),
      )
    ),
  )

/** The drawer: sections, the prayer's headings and bookmarks, and jumping to a heading. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class ContentsTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

  private val opened = mutableListOf<Pair<String, String?>>()

  private fun show(
    today: List<TodayPrayer> = emptyList(),
    chosenDate: LocalDate? = null,
    listsAllPrayers: Boolean = true,
  ) {
    val prefs =
      ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
    compose.setContent {
      ReaderScreen(
        book = longBook,
        prayer = longPrayer,
        style = ReaderStyle(theme = ThemeChoice.LIGHT),
        bookmarks = BookmarkStore(prefs),
        onOpenPrayer = { id, anchor -> opened += id to anchor },
        day = SAMPLE_DAY,
        chosenDate = chosenDate,
        today = today,
        listsAllPrayers = listsAllPrayers,
      )
    }
  }

  private fun string(id: Int): String =
    ApplicationProvider.getApplicationContext<Context>().getString(id)

  private val contentsButton
    get() = string(R.string.reader_contents_button)

  private fun inList(text: String) =
    compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(PRAYER_LIST_TAG)))

  @Test
  fun drawerJumpsToHeading() {
    show()
    inList("Invented part 3").assertDoesNotExist()
    compose.onNodeWithContentDescription(contentsButton).performClick()
    compose
      .onNode(hasText("Invented part 3") and hasAnyAncestor(hasTestTag(DRAWER_TAG)))
      .performClick()
    compose.waitForIdle()
    inList("Invented part 3").assertIsDisplayed()
  }

  @Test
  fun dateIsInTheTopBar() {
    show()
    val date = compose.onNodeWithTag(DATE_HEADER_TAG).getUnclippedBoundsInRoot()
    val menu = compose.onNodeWithContentDescription(contentsButton).getUnclippedBoundsInRoot()
    val list = compose.onNodeWithTag(PRAYER_LIST_TAG).getUnclippedBoundsInRoot()
    // On the menu button's row, at the far end, and above the text.
    val middle = (date.top + date.bottom) / 2
    assertTrue(middle > menu.top && middle < menu.bottom)
    assertTrue(date.left > menu.right)
    assertTrue(date.bottom <= list.top)
  }

  /**
   * At the largest system font scale on a narrow phone, a long title ellipsizes and the date stays
   * whole: neither of its lines runs out of room. The top bar's text follows the system font scale,
   * not the reader's own text size.
   */
  @Test
  @Config(qualifiers = "w320dp-h640dp-xxhdpi")
  fun aLongTitleGivesWayToTheDate() {
    var title by mutableStateOf("Short")
    val prefs =
      ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
    // Asara B'Tevet: the date has its description under it.
    val fast = HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 20)
    val day = LiturgicalDay(fast, Service.MINCHA, DaySource.CHOSEN_DATE)
    compose.setContent {
      val density = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(density.density, LARGEST_FONT_SCALE)) {
        ReaderScreen(
          book = longBook,
          prayer = longPrayer.copy(title = title),
          style = ReaderStyle(theme = ThemeChoice.LIGHT),
          bookmarks = BookmarkStore(prefs),
          onOpenPrayer = { _, _ -> },
          day = day,
        )
      }
    }
    val short = compose.onNodeWithTag(DATE_HEADER_TAG).getUnclippedBoundsInRoot().width
    title = "Invented title ".repeat(15)
    compose.waitForIdle()

    compose.onNodeWithTag(DATE_HEADER_TAG).assertWidthIsEqualTo(short)
    // The title keeps some room, if only for its ellipsis.
    val titleWidth =
      compose
        .onNode(
          hasText("Invented title", substring = true) and !hasAnyAncestor(hasTestTag(DRAWER_TAG))
        )
        .getUnclippedBoundsInRoot()
        .width
    assertTrue("the title has no room", titleWidth > 0.dp)
    for (line in listOf(hebrewDateText(day), dayDescription(day)!!)) {
      val layouts = mutableListOf<TextLayoutResult>()
      compose.onNodeWithText(line, useUnmergedTree = true).performSemanticsAction(
        SemanticsActions.GetTextLayoutResult
      ) {
        assertTrue(it(layouts))
      }
      // A line limit cuts the text off below its last line, and an ellipsis cuts it short.
      val layout = layouts.single()
      assertFalse("\"$line\" is cut off", layout.didOverflowHeight)
      assertFalse(
        "\"$line\" is cut short",
        (0 until layout.lineCount).any(layout::isLineEllipsized),
      )
    }
  }

  @Test
  fun drawerTakesThreeQuartersOfTheWidth() {
    show()
    compose.onNodeWithContentDescription(contentsButton).performClick()
    compose.waitForIdle()

    // The screen is 411dp wide.
    compose.onNodeWithTag(DRAWER_TAG).assertWidthIsEqualTo(308.25.dp)
  }

  private fun inDrawer(text: String) =
    compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(DRAWER_TAG)))

  private fun openDrawer() {
    compose.onNodeWithContentDescription(contentsButton).performClick()
    compose.waitForIdle()
  }

  private fun tap(text: String) {
    inDrawer(text).performClick()
    compose.waitForIdle()
  }

  @Test
  fun firstViewHasBookmarksAllPrayersAndThisPrayersHeadings() {
    show()
    openDrawer()
    inDrawer(string(R.string.reader_bookmarks)).assertIsDisplayed()
    inDrawer(string(R.string.reader_all_prayers)).assertIsDisplayed()
    inDrawer("Long prayer").assertIsDisplayed()
    inDrawer("Invented part 1").assertIsDisplayed()
    inDrawer("Invented book").assertDoesNotExist()
  }

  @Test
  fun anAppThatListsNoSectionsLeavesOutAllPrayers() {
    show(listsAllPrayers = false)
    openDrawer()
    inDrawer(string(R.string.reader_bookmarks)).assertIsDisplayed()
    inDrawer("Long prayer").assertIsDisplayed()
    inDrawer(string(R.string.reader_all_prayers)).assertDoesNotExist()
  }

  @Test
  fun allPrayersDrillsIntoTheSections() {
    show()
    openDrawer()
    tap(string(R.string.reader_all_prayers))
    inDrawer("Invented book").assertIsDisplayed()
    inDrawer("Invented chapter one").assertDoesNotExist()
    inDrawer("Invented part 1").assertDoesNotExist()
    tap("Invented book")
    inDrawer("Invented chapter one").assertIsDisplayed()
    tap("Invented other prayer")
    assertEquals(listOf("away" to null), opened)
  }

  @Test
  fun headingRowsAreCompact() {
    show()
    openDrawer()
    val tops = (1..3).map { inDrawer("Invented part $it").getBoundsInRoot().top }
    assertEquals(listOf(HEADING_ROW, HEADING_ROW), tops.zipWithNext { a, b -> b - a })
  }

  @Test
  fun thisWholePrayerShowsItsContentsInTheDrawer() {
    show()
    openDrawer()
    tap(string(R.string.reader_all_prayers))
    tap("Invented book")
    tap("Invented chapter one")
    inDrawer(string(R.string.reader_all_prayers)).assertIsDisplayed()
    inDrawer("Invented part 3").assertIsDisplayed()
    assertEquals(emptyList<Pair<String, String?>>(), opened)
  }

  @Test
  fun anotherWholePrayerOpensAtItsStartWithItsContentsInTheDrawer() {
    val away = longPrayer.copy(id = "away", title = "Invented away prayer")
    var shown by mutableStateOf(longPrayer)
    compose.setContent {
      ReaderScreen(
        book = longBook,
        prayer = shown,
        style = ReaderStyle(theme = ThemeChoice.LIGHT),
        bookmarks =
          BookmarkStore(
            ApplicationProvider.getApplicationContext<Context>()
              .getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
          ),
        onOpenPrayer = { id, _ -> if (id == "away") shown = away },
        day = SAMPLE_DAY,
      )
    }
    openDrawer()
    tap("Invented part 3")
    inList("Invented part 1").assertDoesNotExist()
    openDrawer()
    tap(string(R.string.reader_all_prayers))
    tap("Invented book")
    tap("Invented other prayer")
    inDrawer("Invented away prayer").assertIsDisplayed()
    inDrawer(string(R.string.reader_all_prayers)).assertIsDisplayed()
    inList("Invented part 1").assertIsDisplayed()
  }

  /**
   * Shows the long prayer, through [setContent], with "Invented other prayer" opening a second one,
   * "away", and "Invented chapter one" the long one again.
   */
  private fun showTwoPrayers(setContent: (@Composable () -> Unit) -> Unit = compose::setContent) {
    val away = longPrayer.copy(id = "away", title = "Invented away prayer")
    var shown by mutableStateOf(longPrayer)
    setContent {
      ReaderScreen(
        book = longBook,
        prayer = shown,
        style = ReaderStyle(theme = ThemeChoice.LIGHT),
        bookmarks =
          BookmarkStore(
            ApplicationProvider.getApplicationContext<Context>()
              .getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
          ),
        onOpenPrayer = { id, _ -> shown = if (id == "away") away else longPrayer },
        day = SAMPLE_DAY,
      )
    }
  }

  /** Reads the long prayer at its third part, then opens the other prayer from All prayers. */
  private fun readPartThreeThenGoAway() {
    openDrawer()
    tap("Invented part 3")
    openDrawer()
    tap(string(R.string.reader_all_prayers))
    tap("Invented book")
    tap("Invented other prayer")
  }

  private fun pressBack() {
    compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    compose.waitForIdle()
  }

  @Test
  fun aPrayerOpenedAgainReturnsToWhereItWasRead() {
    showTwoPrayers()
    readPartThreeThenGoAway()
    inList("Invented part 1").assertIsDisplayed()

    tap(string(R.string.reader_all_prayers))
    tap("Invented book")
    tap("Invented chapter one")

    inList("Invented part 3").assertIsDisplayed()
    inList("Invented part 1").assertDoesNotExist()
  }

  @Test
  fun placesAreKeptWhenTheActivityIsRecreated() {
    val restoration = StateRestorationTester(compose)
    showTwoPrayers(restoration::setContent)
    readPartThreeThenGoAway()

    restoration.emulateSavedInstanceStateRestore()
    // The drawer stays open on the other prayer's contents.
    tap(string(R.string.reader_all_prayers))
    tap("Invented book")
    tap("Invented chapter one")

    inList("Invented part 3").assertIsDisplayed()
  }

  @Test
  fun backClosesTheDrawerThenReturnsToThePrayerLeftAtItsPlace() {
    showTwoPrayers()
    readPartThreeThenGoAway()
    inList("Invented part 1").assertIsDisplayed()

    pressBack()
    inDrawer("Invented away prayer").assertIsNotDisplayed()
    inList("Invented part 1").assertIsDisplayed()

    pressBack()
    inList("Invented part 3").assertIsDisplayed()
    inList("Invented part 1").assertDoesNotExist()
    // Back from the first place the reader showed is the system's: it leaves the app.
    assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
  }

  @Test
  fun backWithNothingToReturnToIsLeftToTheSystemUnlessTheDrawerIsOpen() {
    show()
    assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
    openDrawer()
    pressBack()
    inDrawer(string(R.string.reader_all_prayers)).assertIsNotDisplayed()
    inList("Invented part 1").assertIsDisplayed()
  }

  @Test
  fun theWayBackIsKeptWhenTheActivityIsRecreated() {
    val restoration = StateRestorationTester(compose)
    showTwoPrayers(restoration::setContent)
    readPartThreeThenGoAway()

    restoration.emulateSavedInstanceStateRestore()
    pressBack()
    pressBack()

    inList("Invented part 3").assertIsDisplayed()
  }

  @Test
  fun sectionWithAnAnchorInThisPrayerScrolls() {
    show()
    openDrawer()
    tap(string(R.string.reader_all_prayers))
    tap("Invented book")
    tap("Invented chapter three")
    inList("Invented part 3").assertIsDisplayed()
  }

  @Test
  fun backGoesUpOneView() {
    show()
    openDrawer()
    tap(string(R.string.reader_all_prayers))
    tap("Invented book")
    repeat(2) {
      compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
      compose.waitForIdle()
    }
    inDrawer(string(R.string.reader_all_prayers)).assertIsDisplayed()
    inDrawer("Invented part 1").assertIsDisplayed()
  }

  @Test
  fun theBackArrowGoesUpOneView() {
    show()
    openDrawer()
    tap(string(R.string.reader_all_prayers))
    compose
      .onNode(
        hasContentDescription(string(R.string.reader_drawer_back)) and
          hasAnyAncestor(hasTestTag(DRAWER_TAG))
      )
      .performClick()
    compose.waitForIdle()
    inDrawer("Invented part 1").assertIsDisplayed()
  }

  @Test
  fun reopeningTheDrawerShowsTheFirstView() {
    show()
    openDrawer()
    tap(string(R.string.reader_all_prayers))
    tap("Invented book")
    // A section in this prayer scrolls to it and closes the drawer.
    tap("Invented chapter three")
    openDrawer()
    inDrawer("Invented part 1").assertIsDisplayed()
    inDrawer("Invented chapter three").assertDoesNotExist()
  }

  @Test
  fun settingsIsAtTheBottomOfEveryView() {
    var settings = 0
    val prefs =
      ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
    compose.setContent {
      ReaderScreen(
        book = longBook,
        prayer = longPrayer,
        style = ReaderStyle(theme = ThemeChoice.LIGHT),
        bookmarks = BookmarkStore(prefs),
        onOpenPrayer = { _, _ -> },
        day = SAMPLE_DAY,
        onOpenSettings = { settings++ },
      )
    }
    // Only the drawer has a settings control.
    compose
      .onNodeWithContentDescription(string(R.string.reader_settings_button))
      .assertDoesNotExist()
    for (view in listOf(null, R.string.reader_all_prayers, R.string.reader_bookmarks)) {
      openDrawer()
      if (view != null) tap(string(view))
      val drawer = compose.onNodeWithTag(DRAWER_TAG).getUnclippedBoundsInRoot()
      val row = inDrawer(string(R.string.reader_settings_button))
      // Pinned to the bottom; Robolectric gives the navigation bar no inset.
      assertTrue(drawer.bottom - row.getUnclippedBoundsInRoot().bottom < 1.dp)
      row.performClick()
      compose.waitForIdle()
    }
    assertEquals(3, settings)
  }

  // ---- The Today section ----

  private val todayInLongBook =
    listOf(
      TodayPrayer(Service.MINCHA, longBook.sections[0].children[0], isNow = false),
      TodayPrayer(
        Service.ARVIT,
        Section("s-evening", "Invented evening", prayerId = "away", service = Service.ARVIT),
        isNow = true,
      ),
    )

  @Test
  fun theDrawerListsTodaysPrayersAndMarksTheOneForNow() {
    show(todayInLongBook)
    openDrawer()
    inDrawer(string(R.string.reader_today)).assertIsDisplayed()
    inDrawer("Invented chapter one").assertIsDisplayed()
    inDrawer(string(R.string.reader_now)).assertIsDisplayed()

    tap("Invented evening")

    assertEquals(listOf("away" to null), opened)
  }

  @Test
  fun withAChosenDateTheTodaySectionIsHeadedByIt() {
    show(todayInLongBook.map { it.copy(isNow = false) }, chosenDate = LocalDate.of(2026, 12, 8))
    openDrawer()
    inDrawer("Tue, Dec 8").assertIsDisplayed()
    inDrawer(string(R.string.reader_today)).assertDoesNotExist()
    inDrawer(string(R.string.reader_now)).assertDoesNotExist()
  }

  @Test
  fun todaysRowsStandOneRowApart() {
    show(todayInLongBook)
    openDrawer()
    val tops =
      listOf("Invented chapter one", "Invented evening").map { inDrawer(it).getBoundsInRoot().top }
    assertEquals(ROW, tops[1] - tops[0])
  }

  @Test
  fun aCaptionIsAsLargeAsTheRowsUnderIt() {
    show(todayInLongBook)
    openDrawer()
    val row = fontSize("Invented part 1")
    assertEquals(row, fontSize(string(R.string.reader_today)), 0f)
    assertEquals(row, fontSize("Long prayer"), 0f)
  }

  private fun fontSize(text: String): Float {
    val layouts = mutableListOf<TextLayoutResult>()
    inDrawer(text)
      .fetchSemanticsNode()
      .config[SemanticsActions.GetTextLayoutResult]
      .action
      ?.invoke(layouts)
    return layouts.single().layoutInput.style.fontSize.value
  }

  @Test
  fun withNoPrayersForTheDayThereIsNoTodaySection() {
    show()
    openDrawer()
    inDrawer(string(R.string.reader_today)).assertDoesNotExist()
  }
}

private val HEADING_ROW = 36.dp
private val ROW = 40.dp
