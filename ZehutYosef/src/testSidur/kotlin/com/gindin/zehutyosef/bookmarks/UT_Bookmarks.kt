/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.bookmarks

import com.gindin.prayerengine.model.Condition
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Section
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.resolve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where a bookmark lands, on an invented prayer. */
class UT_Bookmarks {
  private fun para(id: String) =
    Paragraph(id, listOf(Segment("$id-s", listOf(TextRun("Line $id")))))

  private val prayer =
    Prayer(
      id = "pr",
      title = "Invented prayer",
      service = Service.MINCHA,
      blocks =
        listOf(
          Heading("h1", "Invented prayer", 1),
          para("p1"),
          Heading("h2", "Second part", 2),
          para("p2"),
          Conditional(
            "c1",
            Condition(custom = Custom.TURKISH),
            listOf(Heading("h3", "Turkish only", 3), para("p3")),
          ),
          Conditional(
            "c2",
            Condition(rules = listOf(Rule.ROSH_CHODESH)),
            listOf(Heading("h4", "Rosh Chodesh only", 3), para("p4")),
          ),
        ),
      notes = emptyList(),
    )

  private val sections =
    listOf(
      Section(
        "s-top",
        "Top",
        children =
          listOf(
            Section("s-a", "Whole prayer", prayerId = "pr"),
            Section("s-b", "Second part", prayerId = "pr", anchorId = "h2"),
            Section("s-other", "Elsewhere", prayerId = "other"),
          ),
      )
    )

  private val shown = prayer.resolve({ true }, Custom.RHODESLI)

  @Test
  fun foundHeadingIsItsBlock() {
    val bookmark = Bookmark("h2", "pr", "Second part", listOf("s-top", "s-b"))
    assertEquals(BookmarkTarget.Found("h2"), locateBookmark(bookmark, shown, sections))
  }

  @Test
  fun aParagraphWithTheHeadingsIdIsNotTheHeading() {
    // Only a heading can hold a bookmark; a block of another kind with the id falls back.
    val bookmark = Bookmark("p2", "pr", "x", listOf("s-top", "s-b"))
    assertEquals(
      BookmarkTarget.Fallback("h2", "Second part"),
      locateBookmark(bookmark, shown, sections),
    )
  }

  @Test
  fun missingHeadingFallsBackToNearestSection() {
    val bookmark = Bookmark("gone", "pr", "x", listOf("s-top", "s-b"))
    val target = locateBookmark(bookmark, shown, sections) as BookmarkTarget.Fallback
    assertEquals("h2", target.blockId)
    assertEquals("Second part", target.sectionTitle)
  }

  @Test
  fun missingSectionAnchorFallsBackToTheNextSectionUp() {
    val withGoneAnchor =
      listOf(
        Section(
          "s-top",
          "Top",
          children =
            listOf(
              Section("s-a", "Whole prayer", prayerId = "pr"),
              Section("s-b", "Second part", prayerId = "pr", anchorId = "gone-anchor"),
            ),
        )
      )
    val bookmark = Bookmark("gone", "pr", "x", listOf("s-top", "s-b"))
    val target = locateBookmark(bookmark, shown, withGoneAnchor) as BookmarkTarget.Fallback
    // s-top points at no prayer, so the walk upward passes it and ends at the prayer itself.
    assertEquals("h1", target.blockId)
    assertEquals("Invented prayer", target.sectionTitle)
  }

  @Test
  fun fallbackPrefersTheInnermostSection() {
    val nested =
      listOf(
        Section(
          "s-outer",
          "Outer",
          prayerId = "pr",
          children = listOf(Section("s-inner", "Inner", prayerId = "pr", anchorId = "h2")),
        )
      )
    val bookmark = Bookmark("gone", "pr", "x", listOf("s-outer", "s-inner"))
    val target = locateBookmark(bookmark, shown, nested) as BookmarkTarget.Fallback
    assertEquals("h2", target.blockId)
    assertEquals("Inner", target.sectionTitle)
  }

  @Test
  fun headingHiddenByTheDayFallsBack() {
    // h4 is said only on Rosh Chodesh.
    val bookmark = Bookmark("h4", "pr", "Rosh Chodesh only", listOf("s-top", "s-b"))
    val weekday = prayer.resolve({ false }, Custom.RHODESLI)
    val target = locateBookmark(bookmark, weekday, sections) as BookmarkTarget.Fallback
    assertEquals("h2", target.blockId)
    assertEquals("Second part", target.sectionTitle)

    val roshChodesh = prayer.resolve({ it == Rule.ROSH_CHODESH }, Custom.RHODESLI)
    assertEquals(BookmarkTarget.Found("h4"), locateBookmark(bookmark, roshChodesh, sections))
  }

  @Test
  fun headingHiddenByTheCustomFallsBack() {
    // h3 is said only with the Turkish custom; the Rhodesli reader's text has no such heading.
    val bookmark = Bookmark("h3", "pr", "Turkish only", listOf("s-top", "s-b"))
    assertEquals(BookmarkTarget.Found("h3"), locateBookmark(bookmark, prayer, sections))
    val target = locateBookmark(bookmark, shown, sections) as BookmarkTarget.Fallback
    assertEquals("h2", target.blockId)
    assertEquals("Second part", target.sectionTitle)

    // The Turkish reader still finds it.
    val turkish = prayer.resolve({ true }, Custom.TURKISH)
    assertEquals(BookmarkTarget.Found("h3"), locateBookmark(bookmark, turkish, sections))
  }

  @Test
  fun newBookmarkIsLabelledByItsHeading() {
    assertEquals(
      Bookmark("h2", "pr", "Second part", listOf("s-top", "s-b")),
      newBookmark(shown, sections, "h2"),
    )
    assertEquals(
      Bookmark("h1", "pr", "Invented prayer", listOf("s-top", "s-a")),
      newBookmark(shown, sections, "h1"),
    )
  }

  @Test
  fun newBookmarkOfAMissingHeadingIsNull() {
    assertNull(newBookmark(shown, sections, "nope"))
    // A paragraph is not a heading.
    assertNull(newBookmark(shown, sections, "p2"))
  }
}
