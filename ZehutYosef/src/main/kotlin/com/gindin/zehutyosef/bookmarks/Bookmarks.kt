/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.bookmarks

import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Section
import com.gindin.zehutyosef.reader.flatten

/**
 * Where [bookmark] is in [prayer], the text as shown. A heading that is not there (an export left
 * it out, or the day or the custom hides it) falls back to the nearest section of the bookmark's
 * path that is in the shown prayer, innermost first, and then to the prayer's start.
 */
fun locateBookmark(bookmark: Bookmark, prayer: Prayer, sections: List<Section>): BookmarkTarget {
  val blocks = flatten(prayer.blocks)
  val own = blocks.firstOrNull { it is Heading && it.id == bookmark.headingId }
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
 * A bookmark for the heading [headingId] in [prayer], or null when the prayer has no such heading.
 * Its label is the heading's text, and its path leads to the last section of the book that starts
 * at or before the heading.
 */
fun newBookmark(prayer: Prayer, sections: List<Section>, headingId: String): Bookmark? {
  val blocks = flatten(prayer.blocks)
  val at = blocks.indexOfFirst { it is Heading && it.id == headingId }
  if (at < 0) return null
  val heading = blocks[at] as Heading
  return Bookmark(
    headingId,
    prayer.id,
    heading.text,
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

private fun Section.withDescendants(): List<Section> =
  listOf(this) + children.flatMap { it.withDescendants() }
