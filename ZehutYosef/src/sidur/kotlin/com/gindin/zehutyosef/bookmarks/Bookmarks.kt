/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.bookmarks

import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Section
import com.gindin.zehutyosef.reader.flatten

/**
 * Where [bookmark] is in [prayer], the text as shown. A segment that is not there (an export left
 * it out, or the day or the custom hides it) falls back to the nearest section of the bookmark's
 * path that is in the shown prayer, innermost first, and then to the prayer's start.
 */
fun locateBookmark(bookmark: Bookmark, prayer: Prayer, sections: List<Section>): BookmarkTarget {
  val blocks = flatten(prayer.blocks)
  val own = blocks.firstOrNull { it.holdsSegment(bookmark.segmentId) }
  return if (own != null) BookmarkTarget.Found(own.id)
  else fallbackTarget(bookmark, prayer, blocks, sections)
}

private fun fallbackTarget(
  bookmark: Bookmark,
  prayer: Prayer,
  blocks: List<Block>,
  sections: List<Section>,
): BookmarkTarget.Fallback {
  val byId = sections.flatMap { it.withDescendants() }.associateBy { it.id }
  val ids = blocks.map { it.id }.toSet()
  val nearest =
    bookmark.sectionPath.asReversed().firstNotNullOfOrNull { id ->
      val section = byId[id]
      val start =
        section
          ?.takeIf { it.prayerId == prayer.id }
          ?.let { it.anchorId ?: blocks.firstOrNull()?.id }
      if (section != null && start != null && start in ids) {
        BookmarkTarget.Fallback(start, section.title)
      } else null
    }
  return nearest ?: BookmarkTarget.Fallback(blocks.firstOrNull()?.id.orEmpty(), prayer.title)
}

/**
 * A bookmark for [segmentId] in [prayer], or null when the prayer has no such segment. Its label is
 * the nearest heading at or before the segment, or the prayer's title, and its path leads to the
 * last section of the book that starts at or before the segment.
 */
fun newBookmark(prayer: Prayer, sections: List<Section>, segmentId: String): Bookmark? {
  val blocks = flatten(prayer.blocks)
  val at = blocks.indexOfFirst { it.holdsSegment(segmentId) }
  if (at < 0) return null
  val label = blocks.take(at + 1).lastOrNull { it is Heading }.let { (it as? Heading)?.text }
  return Bookmark(
    segmentId,
    prayer.id,
    label ?: prayer.title,
    sectionPathAt(blocks, at, prayer.id, sections),
  )
}

private fun sectionPathAt(
  blocks: List<Block>,
  at: Int,
  prayerId: String,
  sections: List<Section>,
): List<String> {
  var best: List<String> = emptyList()
  var bestStart = -1
  fun visit(section: Section, path: List<String>) {
    val here = path + section.id
    if (section.prayerId == prayerId) {
      val start =
        if (section.anchorId == null) 0 else blocks.indexOfFirst { it.id == section.anchorId }
      // `>=` lets a deeper or later section win a tie.
      if (start in 0..at && start >= bestStart) {
        best = here
        bestStart = start
      }
    }
    section.children.forEach { visit(it, here) }
  }
  sections.forEach { visit(it, emptyList()) }
  return best
}

/**
 * The id of the first segment at or after block [firstIndex] of [blocks], the one at the top of the
 * screen; or the last segment before it when none follows; or null.
 */
fun topSegmentId(blocks: List<Block>, firstIndex: Int): String? {
  val paragraphs = blocks.filterIndexed { i, b -> i >= firstIndex && b is Paragraph }
  val chosen = paragraphs.firstOrNull() ?: blocks.take(firstIndex).lastOrNull { it is Paragraph }
  return (chosen as? Paragraph)?.segments?.firstOrNull()?.id
}

private fun Block.holdsSegment(segmentId: String) =
  this is Paragraph && segments.any { it.id == segmentId }

private fun Section.withDescendants(): List<Section> =
  listOf(this) + children.flatMap { it.withDescendants() }
