/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.resolve
import com.gindin.prayerengine.rules.ZmanLibRules
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.bookmarks.BOOKMARKS_FILE
import com.gindin.zehutyosef.bookmarks.BookmarkStore
import com.gindin.zehutyosef.settings.ReaderSettings
import com.gindin.zehutyosef.settings.SETTINGS_LIST_TAG
import com.gindin.zehutyosef.settings.SettingsScreen
import com.gindin.zehutyosef.settings.TEXT_SIZE_TAG
import com.gindin.zmanlib.calendar.HebrewCalendar
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What a screen reader and a finger get from the reader: headings, labels and touch targets. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class AccessibilityTest {
  @get:Rule val compose = createComposeRule()

  private val context: Context
    get() = ApplicationProvider.getApplicationContext()

  private val repo by lazy { sampleBook() }
  private val raw by lazy { repo.prayer("mincha") }

  private fun string(id: Int) = context.getString(id)

  // The sample's choice shows its wording marker only once the prayer is resolved.
  private val resolved by lazy {
    raw.resolve(
      ZmanLibRules(
        HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8),
        Service.MINCHA,
        Custom.RHODESLI,
      ),
      Custom.RHODESLI,
    )
  }

  private fun showReader(prayer: Prayer = resolved) {
    val prefs = context.getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
    compose.setContent {
      ReaderScreen(
        book = repo.book(),
        prayer = prayer,
        style = ReaderStyle(theme = ThemeChoice.LIGHT),
        bookmarks = BookmarkStore(prefs),
        onOpenPrayer = { _, _ -> },
        day = SAMPLE_DAY,
        onOpenSettings = {},
        choices = choicesOf(raw).associateBy { it.id },
      )
    }
  }

  private fun assertTouchTarget(node: SemanticsNode, what: String) {
    val bounds = node.touchBoundsInRoot
    val density = compose.density.density
    assertTrue(
      "$what: touch target ${bounds.width / density} x ${bounds.height / density} dp",
      bounds.width >= MIN_TOUCH_DP * density && bounds.height >= MIN_TOUCH_DP * density,
    )
  }

  private fun assertTouchTarget(description: String) =
    assertTouchTarget(
      compose.onNodeWithContentDescription(description).fetchSemanticsNode(),
      description,
    )

  @Test
  fun headingsAreHeadings() {
    showReader()
    val headings = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    val titles =
      headings.fetchSemanticsNodes().flatMap { it.config[SemanticsProperties.Text] }.map { "$it" }
    assertEquals(listOf("Sample prayer", "Sample part one"), titles)
  }

  @Test
  fun markersHaveAFingerSizedTouchTarget() {
    showReader()
    assertTouchTarget(
      context.getString(
        R.string.reader_note_marker_description,
        string(R.string.reader_note_source),
      )
    )
    assertTouchTarget(string(R.string.reader_wording_marker_description))
  }

  @Test
  fun topBarButtonsHaveLabelsAndFingerSizedTouchTargets() {
    showReader()
    listOf(R.string.reader_contents_button).map(::string).forEach { label ->
      compose
        .onNodeWithContentDescription(label)
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
      assertTouchTarget(label)
    }
  }

  private fun bookmarkHeading(heading: String) =
    context.getString(R.string.reader_bookmark_heading, heading)

  @Test
  fun headingToggleIsLabelledAndFingerSized() {
    showReader()
    val toggle = compose.onNodeWithContentDescription(bookmarkHeading("Sample part one"))
    toggle.assert(
      SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off)
    )
    assertTouchTarget(bookmarkHeading("Sample part one"))
    toggle.performClick()
    compose.waitForIdle()
    toggle.assert(
      SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On)
    )
  }

  @Test
  fun removeBookmarkButtonHasAFingerSizedTouchTarget() {
    showReader()
    compose.onNodeWithContentDescription(bookmarkHeading("Sample part one")).performClick()
    compose.onNodeWithContentDescription(string(R.string.reader_contents_button)).performClick()
    compose.waitForIdle()
    compose.onNodeWithText(string(R.string.reader_bookmarks)).performClick()
    compose.waitForIdle()
    val remove =
      compose.onNode(
        hasContentDescription(
          context.getString(R.string.reader_remove_bookmark, "").trim(),
          substring = true,
        )
      )
    assertTouchTarget(remove.fetchSemanticsNode(), "remove bookmark")
  }

  @Test
  fun settingsBackButtonHasAFingerSizedTouchTarget() {
    val settings = ReaderSettings(context.getSharedPreferences("a11y", Context.MODE_PRIVATE))
    compose.setContent { SettingsScreen(settings, emptyList()) {} }
    assertTouchTarget(string(R.string.settings_back))
  }

  @Test
  fun textSizeSliderIsLabeledAndSaysItsValue() {
    val settings = ReaderSettings(context.getSharedPreferences("a11y", Context.MODE_PRIVATE))
    compose.setContent { SettingsScreen(settings, emptyList()) {} }
    val slider = compose.onNodeWithTag(TEXT_SIZE_TAG)
    compose.onNodeWithTag(SETTINGS_LIST_TAG).performScrollToNode(hasTestTag(TEXT_SIZE_TAG))
    val config = slider.fetchSemanticsNode().config
    assertEquals(
      listOf(string(R.string.settings_text_size)),
      config[SemanticsProperties.ContentDescription],
    )
    assertEquals("100%", config[SemanticsProperties.StateDescription])
  }

  @Test
  fun readerIsHiddenFromScreenReadersWhileSettingsAreOpen() {
    val settings = ReaderSettings(context.getSharedPreferences("a11y", Context.MODE_PRIVATE))
    var open by mutableStateOf(true)
    val prefs = context.getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
    compose.setContent {
      SettingsOverlay(
        open = open,
        reader = {
          ReaderScreen(
            book = repo.book(),
            prayer = raw,
            style = ReaderStyle(theme = ThemeChoice.LIGHT),
            bookmarks = BookmarkStore(prefs),
            onOpenPrayer = { _, _ -> },
            day = SAMPLE_DAY,
            onOpenSettings = {},
          )
        },
        overlay = { SettingsScreen(settings, emptyList()) {} },
      )
    }
    compose.onNodeWithContentDescription(string(R.string.settings_back)).assertExists()
    compose
      .onNodeWithContentDescription(string(R.string.reader_contents_button))
      .assertDoesNotExist()
    compose
      .onNode(hasText("Sample part one") and hasAnyAncestor(hasTestTag(PRAYER_LIST_TAG)))
      .assertDoesNotExist()

    open = false
    compose.waitForIdle()
    compose.onNodeWithContentDescription(string(R.string.reader_contents_button)).assertExists()
  }

  private companion object {
    const val MIN_TOUCH_DP = 48
  }
}
