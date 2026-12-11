/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.bookmarks

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.reader.DRAWER_TAG
import com.gindin.zehutyosef.reader.PRAYER_LIST_TAG
import com.gindin.zehutyosef.reader.ReaderScreen
import com.gindin.zehutyosef.reader.ReaderStyle
import com.gindin.zehutyosef.reader.SAMPLE_DAY
import com.gindin.zehutyosef.reader.ThemeChoice
import com.gindin.zehutyosef.reader.longBook
import com.gindin.zehutyosef.reader.longPrayer
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Adding, jumping to and removing bookmarks in the reader. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class BookmarksTest {
  @get:Rule val compose = createComposeRule()

  private val context: Context = ApplicationProvider.getApplicationContext()
  private val prefs = context.getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
  private val store = BookmarkStore(prefs)

  @Before fun clean() = prefs.edit().clear().commit().let {}

  private fun show() {
    compose.setContent {
      ReaderScreen(
        book = longBook,
        prayer = longPrayer,
        style = ReaderStyle(theme = ThemeChoice.LIGHT),
        bookmarks = store,
        onOpenPrayer = { _, _ -> },
        day = SAMPLE_DAY,
      )
    }
  }

  private fun inList(text: String) =
    compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(PRAYER_LIST_TAG)))

  private fun string(id: Int, vararg args: Any): String = context.getString(id, *args)

  private fun openDrawer() =
    compose.onNodeWithContentDescription(string(R.string.reader_contents_button)).performClick()

  @Test
  fun longPressAddsBookmarkLabelledByNearestHeading() {
    show()
    inList("Invented line 1.2").performTouchInput { longClick() }
    compose.waitForIdle()
    assertEquals(
      listOf(Bookmark("p1-2-s", "long", "Invented part 1", listOf("s-all", "s-1"))),
      store.all(),
    )
    compose
      .onNodeWithText(string(R.string.reader_bookmarked, "Invented part 1"))
      .assertIsDisplayed()
  }

  @Test
  fun topBarButtonBookmarksTheSegmentAtTheTop() {
    show()
    compose.onNodeWithContentDescription(string(R.string.reader_add_bookmark)).performClick()
    compose.waitForIdle()
    // The heading is first on screen, so the first paragraph after it is the one saved.
    assertEquals("p1-1-s", store.all().single().segmentId)
  }

  @Test
  fun bookmarkJumps() {
    store.add(Bookmark("p3-15-s", "long", "Saved place", listOf("s-all", "s-3")))
    show()
    openDrawer()
    compose.onNode(hasText("Saved place") and hasAnyAncestor(hasTestTag(DRAWER_TAG))).performClick()
    compose.waitForIdle()
    inList("Invented line 3.15").assertIsDisplayed()
  }

  @Test
  fun bookmarkOfAnotherPrayerOpensThatPrayerThenScrolls() {
    store.add(Bookmark("p3-15-s", "long", "Saved place", listOf("s-all", "s-3")))
    val opened = mutableListOf<Pair<String, String?>>()
    // The reader starts on a short prayer and shows "long" only once asked to.
    var shown by mutableStateOf(longPrayer.copy(id = "intro", blocks = longPrayer.blocks.take(2)))
    compose.setContent {
      ReaderScreen(
        book = longBook,
        prayer = shown,
        style = ReaderStyle(theme = ThemeChoice.LIGHT),
        bookmarks = store,
        onOpenPrayer = { id, anchor ->
          opened += id to anchor
          if (id == "long") shown = longPrayer
        },
        day = SAMPLE_DAY,
      )
    }
    openDrawer()
    compose.onNode(hasText("Saved place") and hasAnyAncestor(hasTestTag(DRAWER_TAG))).performClick()
    compose.waitForIdle()

    assertEquals(listOf("long" to "p3-15-s"), opened)
    inList("Invented line 3.15").assertIsDisplayed()
  }

  @Test
  fun drawerListsBookmarksUnderATitle() {
    store.add(Bookmark("p1-2-s", "long", "Saved place", listOf("s-all", "s-1")))
    show()
    openDrawer()
    compose.onNodeWithText(string(R.string.reader_bookmarks)).assertIsDisplayed()
  }

  @Test
  fun missingBookmarkFallsBack() {
    store.add(Bookmark("gone-s", "long", "Vanished", listOf("s-all", "s-3")))
    show()
    openDrawer()
    compose.onNode(hasText("Vanished") and hasAnyAncestor(hasTestTag(DRAWER_TAG))).performClick()
    compose.waitForIdle()
    compose
      .onNodeWithText(string(R.string.reader_bookmark_not_in_text, "Invented chapter three"))
      .assertIsDisplayed()
    inList("Invented part 3").assertIsDisplayed()
  }

  @Test
  fun removingABookmarkDeletesIt() {
    store.add(Bookmark("p1-2-s", "long", "Saved place", listOf("s-all", "s-1")))
    show()
    openDrawer()
    compose
      .onNodeWithContentDescription(string(R.string.reader_remove_bookmark, "Saved place"))
      .performClick()
    compose.waitForIdle()
    assertEquals(emptyList<Bookmark>(), store.all())
  }
}
