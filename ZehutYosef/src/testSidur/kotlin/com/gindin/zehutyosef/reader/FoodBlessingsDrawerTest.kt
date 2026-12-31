/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val service =
  Section("s-svc", "Invented service", prayerId = "svc", service = Service.MINCHA)

private val blessingsBook =
  Book(
    1,
    listOf(
      Section("s-day", "Invented day", children = listOf(service)),
      Section(
        "s-food",
        "Invented blessings",
        children =
          listOf(
            Section("s-a", "Invented blessing A", prayerId = "a"),
            Section("s-b", "Invented blessing B", prayerId = "b"),
          ),
      ),
    ),
  )

private fun prayer(id: String, service: Service?, heading: String) =
  Prayer(
    id,
    id,
    service = service,
    blocks =
      listOf(
        Heading("$id-title", "$heading title", 1),
        Heading("$id-part", "$heading part", 2),
        Paragraph("$id-p", listOf(Segment("$id-s", listOf(TextRun("אבג"))))),
      ),
    notes = emptyList(),
  )

/** The drawer's entry for a group of prayers said at any time, such as the blessings on food. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class FoodBlessingsDrawerTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

  private val context: Context = ApplicationProvider.getApplicationContext()
  private val opened = mutableListOf<Pair<String, String?>>()

  private fun show(prayer: Prayer) {
    val prefs = context.getSharedPreferences(BOOKMARKS_FILE, Context.MODE_PRIVATE)
    compose.setContent {
      ReaderScreen(
        book = blessingsBook,
        prayer = prayer,
        style = ReaderStyle(theme = ThemeChoice.LIGHT),
        bookmarks = BookmarkStore(prefs),
        onOpenPrayer = { id, anchor -> opened += id to anchor },
        day = SAMPLE_DAY,
        today = listOf(TodayPrayer(Service.MINCHA, service, isNow = true)),
      )
    }
    compose
      .onNodeWithContentDescription(context.getString(R.string.reader_contents_button))
      .performClick()
    compose.waitForIdle()
  }

  private fun inDrawer(text: String) =
    compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(DRAWER_TAG)))

  @Test
  fun todayListsTheGroupAfterTheServices() {
    show(prayer("svc", Service.MINCHA, "Service"))

    val group = inDrawer("Invented blessings").apply { assertIsDisplayed() }.getBoundsInRoot()
    assertTrue(inDrawer("Invented service").getBoundsInRoot().bottom <= group.top)
    // The group's prayers wait until it is chosen; the open prayer's headings show.
    inDrawer("Invented blessing A").assertDoesNotExist()
    inDrawer("Service part").assertIsDisplayed()
  }

  @Test
  fun choosingTheGroupListsItsPrayersInPlaceOfTheHeadings() {
    show(prayer("svc", Service.MINCHA, "Service"))

    inDrawer("Invented blessings").performClick()
    compose.waitForIdle()

    inDrawer("Invented blessing A").assertIsDisplayed()
    inDrawer("Invented blessing B").assertIsDisplayed()
    inDrawer("Service part").assertDoesNotExist()
    assertEquals(emptyList<Pair<String, String?>>(), opened)

    inDrawer("Invented blessing B").performClick()
    compose.waitForIdle()
    assertEquals(listOf("b" to null), opened)
  }

  @Test
  fun aPrayerOfTheGroupShowsTheGroupsPrayersNotItsOwnHeadings() {
    show(prayer("a", null, "Blessing"))

    inDrawer("Invented blessing A").assertIsDisplayed()
    inDrawer("Invented blessing B").assertIsDisplayed()
    inDrawer("Blessing part").assertDoesNotExist()
  }

  @Test
  fun choosingAServiceListsItsHeadingsAgain() {
    show(prayer("svc", Service.MINCHA, "Service"))
    inDrawer("Invented blessings").performClick()
    compose.waitForIdle()

    inDrawer("Invented service").performClick()
    compose.waitForIdle()

    inDrawer("Service part").assertIsDisplayed()
    inDrawer("Invented blessing A").assertDoesNotExist()
  }

  @Test
  fun aChosenGroupIsForgottenOnceTheDrawerCloses() {
    show(prayer("svc", Service.MINCHA, "Service"))
    inDrawer("Invented blessings").performClick()
    compose.waitForIdle()

    compose.activity.onBackPressedDispatcher.onBackPressed()
    compose.waitForIdle()
    compose
      .onNodeWithContentDescription(context.getString(R.string.reader_contents_button))
      .performClick()
    compose.waitForIdle()

    inDrawer("Service part").assertIsDisplayed()
  }
}
