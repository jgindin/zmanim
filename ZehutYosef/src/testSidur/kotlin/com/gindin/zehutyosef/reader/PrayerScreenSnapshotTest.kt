/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.resolve
import com.gindin.prayerengine.rules.ZmanLibRules
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.bookmarks.Bookmark
import com.gindin.zehutyosef.bookmarks.BookmarkStore
import com.gindin.zehutyosef.day.DaySource
import com.gindin.zehutyosef.day.LiturgicalDay
import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.calendar.HebrewMonth
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Roborazzi goldens of the reader's first screen, drawn from the invented sample book. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// A 411 dp wide phone, the width the reader's text density is tuned for.
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class PrayerScreenSnapshotTest {
  @get:Rule val compose = createComposeRule()

  private val prayer by lazy { sampleBook().prayer("mincha") }

  private val context: Context
    get() = ApplicationProvider.getApplicationContext()

  private fun capture(style: ReaderStyle, path: String) {
    compose.setContent { PrayerScreen(prayer, style) }
    compose.onRoot().captureRoboImage(path)
  }

  @Test
  fun lightDefault() =
    capture(ReaderStyle(theme = ThemeChoice.LIGHT), "screenshots/reader-light-default.png")

  @Test
  fun darkDefault() =
    capture(ReaderStyle(theme = ThemeChoice.DARK), "screenshots/reader-dark-default.png")

  @Test
  fun largestText() =
    capture(
      ReaderStyle(textScale = 2f, theme = ThemeChoice.LIGHT),
      "screenshots/reader-largest-text.png",
    )

  @Test
  fun markerSheetOpen() {
    compose.setContent { PrayerScreen(prayer, ReaderStyle(theme = ThemeChoice.LIGHT)) }
    compose
      .onNodeWithContentDescription(
        context.getString(
          R.string.reader_note_marker_description,
          context.getString(R.string.reader_note_source),
        )
      )
      .performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage("screenshots/reader-marker-sheet-open.png")
  }

  // The sample's choice has two wordings, so a ring follows the one shown.
  @Test
  fun wordingMarker() {
    val raw = prayer
    val resolved =
      raw.resolve(
        ZmanLibRules(
          HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8),
          Service.MINCHA,
          Custom.RHODESLI,
        ),
        Custom.RHODESLI,
      )
    compose.setContent {
      PrayerScreen(
        resolved,
        ReaderStyle(theme = ThemeChoice.LIGHT),
        choices = choicesOf(raw).associateBy { it.id },
      )
    }
    compose.onRoot().captureRoboImage("screenshots/reader-wording-marker.png")
  }

  @Test
  fun inlineStyle() =
    capture(
      ReaderStyle(noteStyle = NoteStyle.INLINE, theme = ThemeChoice.LIGHT),
      "screenshots/reader-inline-style.png",
    )

  private fun captureDay(
    date: HebrewDate,
    chosen: LocalDate?,
    path: String,
  ) {
    val day = LiturgicalDay(date, Service.MINCHA, DaySource.CHOSEN_DATE)
    val resolved =
      prayer.resolve(ZmanLibRules(date, Service.MINCHA, Custom.RHODESLI), Custom.RHODESLI)
    val prefs = context.getSharedPreferences("snapshot-bookmarks", Context.MODE_PRIVATE)
    compose.setContent {
      ReaderScreen(
        book = sampleBook().book(),
        prayer = resolved,
        style = ReaderStyle(theme = ThemeChoice.LIGHT),
        bookmarks = BookmarkStore(prefs),
        onOpenPrayer = { _, _ -> },
        day = day,
        chosenDate = chosen,
      )
    }
    compose.onRoot().captureRoboImage(path)
  }

  /** The reader with one bookmark and a settings row, its drawer open on [view] (null: first). */
  private fun captureDrawer(theme: ThemeChoice, view: Int?, path: String) {
    val date = HebrewCalendar.getForDate(2026, Calendar.NOVEMBER, 17)
    val prefs = context.getSharedPreferences("snapshot-drawer", Context.MODE_PRIVATE)
    val store = BookmarkStore(prefs)
    prefs.edit().clear().commit()
    store.add(Bookmark("h2", "mincha", "Sample part one", listOf("s-sample", "s-part")))
    compose.setContent {
      ReaderScreen(
        book = sampleBook().book(),
        prayer =
          prayer.resolve(ZmanLibRules(date, Service.MINCHA, Custom.RHODESLI), Custom.RHODESLI),
        style = ReaderStyle(theme = theme),
        bookmarks = store,
        onOpenPrayer = { _, _ -> },
        day = LiturgicalDay(date, Service.MINCHA, DaySource.CHOSEN_DATE),
        onOpenSettings = {},
      )
    }
    compose
      .onNodeWithContentDescription(context.getString(R.string.reader_contents_button))
      .performClick()
    compose.waitForIdle()
    if (view != null) {
      compose.onNodeWithText(context.getString(view)).performClick()
      compose.waitForIdle()
    }
    compose.onRoot().captureRoboImage(path)
  }

  @Test
  fun drawerFirstView() =
    captureDrawer(ThemeChoice.LIGHT, null, "screenshots/reader-drawer-first-view.png")

  @Test
  fun drawerBookmarksDark() =
    captureDrawer(
      ThemeChoice.DARK,
      R.string.reader_bookmarks,
      "screenshots/reader-drawer-bookmarks-dark.png",
    )

  @Test
  fun drawerAllPrayersSepia() =
    captureDrawer(
      ThemeChoice.SEPIA,
      R.string.reader_all_prayers,
      "screenshots/reader-drawer-all-prayers-sepia.png",
    )

  // 10 Tevet 5787 is a public fast, so the sample's fast-day passage shows.
  @Test
  fun fastDay() =
    captureDay(
      HebrewCalendar.getForJewishDate(5787, HebrewMonth.TEVET, 10),
      chosen = null,
      "screenshots/reader-fast-day.png",
    )

  // 7 Kislev 5787, a Tuesday with nothing special about it.
  @Test
  fun ordinaryDay() =
    captureDay(
      HebrewCalendar.getForDate(2026, Calendar.NOVEMBER, 17),
      chosen = null,
      "screenshots/reader-ordinary-day.png",
    )

  @Test
  fun chosenDateIsMarked() =
    captureDay(
      HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8),
      chosen = LocalDate.of(2026, 12, 8),
      "screenshots/reader-chosen-date.png",
    )

  @Test
  fun responseIsAnnouncedBeforeItsText() {
    compose.setContent { PrayerScreen(prayer, ReaderStyle(theme = ThemeChoice.LIGHT)) }
    val label = context.getString(R.string.reader_response_description)
    // The sample's second paragraph reads: words, a response, words.
    val description =
      compose
        .onNode(hasContentDescription(label, substring = true))
        .fetchSemanticsNode()
        .config[SemanticsProperties.ContentDescription]
        .single()
    val before = description.indexOf("תֵזֶעִך גֶרֹת")
    val announcement = description.indexOf(label)
    val response = description.indexOf("קָנֶטֶם שֻסֻנִם")
    assertTrue("the words before the response come first", before in 0 until announcement)
    assertTrue("the announcement comes right before the response", announcement < response)
    assertEquals(
      "$label: ",
      description.substring(announcement, response),
    )
  }
}
