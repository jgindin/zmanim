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
          Conditional("c1", Condition(custom = Custom.TURKISH), listOf(para("p3"))),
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
  fun foundSegmentIsItsBlock() {
    val bookmark = Bookmark("p2-s", "pr", "Second part", listOf("s-top", "s-b"))
    assertEquals(BookmarkTarget.Found("p2"), locateBookmark(bookmark, shown, sections))
  }

  @Test
  fun missingSegmentFallsBackToNearestSection() {
    val bookmark = Bookmark("gone-s", "pr", "x", listOf("s-top", "s-b"))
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
    val bookmark = Bookmark("gone-s", "pr", "x", listOf("s-top", "s-b"))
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
    val bookmark = Bookmark("gone-s", "pr", "x", listOf("s-outer", "s-inner"))
    val target = locateBookmark(bookmark, shown, nested) as BookmarkTarget.Fallback
    assertEquals("h2", target.blockId)
    assertEquals("Inner", target.sectionTitle)
  }

  @Test
  fun variantHiddenFallsBack() {
    // p3 is said only with the Turkish custom; the Rhodesli reader's text has no such block.
    val bookmark = Bookmark("p3-s", "pr", "Turkish only", listOf("s-top", "s-b"))
    assertEquals(BookmarkTarget.Found("p3"), locateBookmark(bookmark, prayer, sections))
    val target = locateBookmark(bookmark, shown, sections) as BookmarkTarget.Fallback
    assertEquals("h2", target.blockId)
    assertEquals("Second part", target.sectionTitle)

    // The Turkish reader still finds it.
    val turkish = prayer.resolve({ true }, Custom.TURKISH)
    assertEquals(BookmarkTarget.Found("p3"), locateBookmark(bookmark, turkish, sections))
  }

  @Test
  fun newBookmarkLabelIsNearestHeadingAndPathIsNearestSection() {
    val bookmark = newBookmark(shown, sections, "p2-s")!!
    assertEquals(Bookmark("p2-s", "pr", "Second part", listOf("s-top", "s-b")), bookmark)

    val early = newBookmark(shown, sections, "p1-s")!!
    assertEquals("Invented prayer", early.label)
    assertEquals(listOf("s-top", "s-a"), early.sectionPath)
    assertNull(newBookmark(shown, sections, "nope"))
  }

  @Test
  fun topSegmentSkipsToTheNextParagraph() {
    assertEquals("p1-s", topSegmentId(listOf(shown.blocks[0], shown.blocks[1]), 0))
    assertEquals("p2-s", topSegmentId(shown.blocks, 2))
    val lastIndex = shown.blocks.lastIndex
    assertEquals("p2-s", topSegmentId(shown.blocks, lastIndex))
    assertNull(topSegmentId(emptyList(), 0))
  }
}
