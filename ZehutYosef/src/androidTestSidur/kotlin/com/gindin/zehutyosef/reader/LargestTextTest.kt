/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gindin.prayerengine.model.Service
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.bookmarks.BOOKMARKS_FILE
import com.gindin.zehutyosef.bookmarks.BookmarkStore
import com.gindin.zehutyosef.day.DaySource
import com.gindin.zehutyosef.day.LiturgicalDay
import com.gindin.zmanlib.calendar.HebrewCalendar
import java.util.Calendar
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The reader at its largest: the user's text scale at its maximum (2.0) on top of the largest
 * system font scale. Nothing the reader draws in the prayer may be cut off, and the top bar's
 * buttons must still be on screen. It checks the text layouts and bounds, not a picture, so it
 * needs no golden. It runs in every emulator job, the API 24 one included, and sets the font scale
 * in the composition rather than changing the device's setting. Only the items composed on the
 * first screenful are checked, since the list is lazy.
 */
@RunWith(AndroidJUnit4::class)
class LargestTextTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun largestTextApi24Test() {
    val activity = compose.activity
    val prefs = activity.getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
    val repository = BookRepository(activity.assets)
    val book = repository.book()
    val prayer = repository.prayer("mincha")
    // Tuesday 8 December 2026, the fourth day of Chanukah.
    val day =
      LiturgicalDay(
        HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8),
        Service.MINCHA,
        DaySource.CHOSEN_DATE,
      )
    compose.setContent {
      val density = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(density.density, FONT_SCALE)) {
        ReaderScreen(
          book = book,
          prayer = prayer,
          style =
            ReaderStyle(TEXT_SCALE, NoteStyle.MARKER, ThemeChoice.LIGHT, ReaderFont.TAAMEY_FRANK),
          bookmarks = BookmarkStore(prefs),
          onOpenPrayer = { _, _ -> },
          day = day,
          chosenDate = null,
          onChooseDate = {},
          onOpenSettings = {},
          choices = emptyMap(),
          onPickWording = { _, _ -> },
        )
      }
    }

    listOf(
        R.string.reader_contents_button,
        R.string.reader_add_bookmark,
        R.string.reader_settings_button,
      )
      .forEach { compose.onNodeWithContentDescription(activity.getString(it)).assertIsDisplayed() }

    val root = compose.onRoot().fetchSemanticsNode()
    val texts =
      compose
        .onAllNodes(hasAnyAncestor(hasTestTag(PRAYER_LIST_TAG)) and hasText("", substring = true))
        .fetchSemanticsNodes()
    assertTrue("The prayer list drew no text", texts.isNotEmpty())
    texts.forEach { node ->
      // boundsInRoot is clipped to the ancestors, so a line that runs off the screen would still
      // fit;
      //  the unclipped position and size are what show it.
      val left = node.positionInRoot.x
      val right = left + node.size.width
      val shown = node.config[SemanticsProperties.Text].joinToString("") { "$it" }.take(30)
      assertTrue("\"$shown\" starts off screen", left >= 0f)
      assertTrue("\"$shown\" ends off screen", right <= root.size.width)
      val layout = mutableListOf<TextLayoutResult>()
      val measured =
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layout)
      assertTrue("\"$shown\" has no text layout", measured == true && layout.isNotEmpty())
      assertTrue("\"$shown\" is cut off", layout.none { it.hasVisualOverflow })
    }
  }

  private companion object {
    const val FONT_SCALE = 2f
    const val TEXT_SCALE = 2f
  }
}
