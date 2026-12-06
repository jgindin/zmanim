/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.gindin.zehutyosef.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How the reader shows the sample book's notes: markers with a sheet, or inline. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class NotesTest {
  @get:Rule val compose = createComposeRule()

  private val prayer by lazy { BookRepository(context.assets).prayer("mincha") }

  private val context: Context
    get() = ApplicationProvider.getApplicationContext()

  /** The accessibility label of the marker for a note of the kind named by [kind]. */
  private fun marker(@StringRes kind: Int) =
    context.getString(R.string.reader_note_marker_description, context.getString(kind))

  private fun show(noteStyle: NoteStyle) {
    compose.setContent {
      PrayerScreen(prayer, ReaderStyle(noteStyle = noteStyle, theme = ThemeChoice.LIGHT))
    }
  }

  @Test
  fun tapMarkerShowsNote() {
    show(NoteStyle.MARKER)
    compose.onNodeWithText(SOURCE_TEXT).assertDoesNotExist()
    compose.onNodeWithContentDescription(marker(R.string.reader_note_source)).performClick()
    compose.onNodeWithText(context.getString(R.string.reader_note_source)).assertIsDisplayed()
    compose.onNodeWithText(SOURCE_TEXT).assertIsDisplayed()
  }

  @Test
  fun sheetDismisses() {
    show(NoteStyle.MARKER)
    compose.onNodeWithContentDescription(marker(R.string.reader_note_source)).performClick()
    compose.onNodeWithText(SOURCE_TEXT).assertIsDisplayed()
    compose.onNodeWithContentDescription("Close sheet").performClick()
    compose.waitForIdle()
    compose.onNodeWithText(SOURCE_TEXT).assertDoesNotExist()
  }

  @Test
  fun markerStyleKeepsActionNoteBehindItsMarker() {
    show(NoteStyle.MARKER)
    compose.onNodeWithContentDescription(marker(R.string.reader_note_action)).assertExists()
    compose.onNodeWithText(ACTION_TEXT, substring = true).assertDoesNotExist()
  }

  @Test
  fun inlineShowsActionNotesInline() {
    show(NoteStyle.INLINE)
    compose.onNodeWithText(ACTION_TEXT, substring = true).assertExists()
    compose.onNodeWithContentDescription(marker(R.string.reader_note_action)).assertDoesNotExist()
  }

  @Test
  fun inlineKeepsSourceAsMarker() {
    show(NoteStyle.INLINE)
    compose.onNodeWithContentDescription(marker(R.string.reader_note_source)).assertExists()
    compose.onNodeWithContentDescription(marker(R.string.reader_note_source)).performClick()
    compose.onNodeWithText(SOURCE_TEXT).assertIsDisplayed()
  }

  private companion object {
    const val SOURCE_TEXT = "Sample source 1, 2-3"
    const val ACTION_TEXT = "Sample action: bow here in this sample"
  }
}
