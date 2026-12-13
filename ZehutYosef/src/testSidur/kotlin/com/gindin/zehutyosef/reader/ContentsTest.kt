/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
import java.util.Calendar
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
  @get:Rule val compose = createComposeRule()

  private val opened = mutableListOf<Pair<String, String?>>()

  private fun show() {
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
      compose.onNodeWithText("Invented title", substring = true).getUnclippedBoundsInRoot().width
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

  @Test
  fun drawerListsSectionsAsATree() {
    show()
    compose.onNodeWithContentDescription(contentsButton).performClick()
    compose
      .onNode(
        hasText(string(R.string.reader_contents_title)) and hasAnyAncestor(hasTestTag(DRAWER_TAG))
      )
      .assertIsDisplayed()
    compose.onNodeWithText("Invented book").assertIsDisplayed()
    compose.onNodeWithText("Invented chapter one").assertIsDisplayed()
  }

  @Test
  fun drawerNamesTheHeadingsOfThisPrayer() {
    show()
    compose.onNodeWithContentDescription(contentsButton).performClick()
    compose.onNodeWithText(string(R.string.reader_in_this_prayer)).assertIsDisplayed()
  }

  @Test
  fun sectionWithAnAnchorInThisPrayerScrolls() {
    show()
    compose.onNodeWithContentDescription(contentsButton).performClick()
    compose.onNodeWithText("Invented chapter three").performClick()
    compose.waitForIdle()
    inList("Invented part 3").assertIsDisplayed()
  }

  @Test
  fun sectionOfAnotherPrayerAsksToOpenIt() {
    show()
    compose.onNodeWithContentDescription(contentsButton).performClick()
    compose.onNodeWithText("Invented other prayer").performClick()
    compose.waitForIdle()
    org.junit.Assert.assertEquals(listOf("away" to null), opened)
  }
}
