/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.book

import com.gindin.prayerengine.BookJson
import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.ConditionalRun
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Link
import com.gindin.prayerengine.model.NoteKind
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.Section
import com.gindin.prayerengine.model.Series
import com.gindin.prayerengine.model.SpeakerRole
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant
import java.io.File
import kotlin.reflect.KClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The invented sample book that the `sidur` flavor bundles when the real text is absent. Every word
 * in it is made up; none of it is siddur text.
 */
class UT_SampleBook {
  // Unit tests run with the module directory as the working directory.
  private val dir = File("sample-book")

  private fun prayer(): Prayer = BookJson.decodePrayer(File(dir, "mincha.json").readText())

  private fun allBlocks(blocks: List<Block>): List<Block> = blocks.flatMap {
    listOf(it) +
      when (it) {
        is Conditional -> allBlocks(it.blocks)
        is Framed -> allBlocks(it.blocks)
        else -> emptyList()
      }
  }

  private fun allRuns(runs: List<Run>): List<Run> = runs.flatMap { run ->
    listOf(run) +
      when (run) {
        is Variant -> run.byCustom.values.flatMap { allRuns(it) }
        is Response -> allRuns(run.runs)
        is Link -> allRuns(run.runs)
        is Choice -> run.options.flatMap { allRuns(it.runs) }
        is ConditionalRun -> allRuns(run.runs)
        is Series -> run.items.flatMap { allRuns(it.first) + allRuns(it.following) }
        else -> emptyList()
      }
  }

  private fun runsOf(prayer: Prayer): List<Run> {
    val blocks = allBlocks(prayer.blocks)
    val fromBlocks = blocks.flatMap {
      when (it) {
        is Paragraph -> it.segments.flatMap { s -> s.runs }
        is Rubric -> it.runs
        else -> emptyList()
      }
    }
    return allRuns(fromBlocks + prayer.notes.flatMap { it.runs })
  }

  @Test
  fun sampleBookDecodes() {
    val book = BookJson.decodeBook(File(dir, "book.json").readText())
    val prayer = prayer()
    assertEquals("mincha", prayer.id)
    assertTrue(
      "a section should point at the sample prayer",
      flatten(book.sections).any { it.prayerId == prayer.id },
    )
  }

  private fun flatten(sections: List<Section>): List<Section> = sections.flatMap {
    listOf(it) + flatten(it.children)
  }

  @Test
  fun sampleBookCoversEveryKind() {
    val prayer = prayer()
    val blocks = allBlocks(prayer.blocks)
    val runs = runsOf(prayer)

    val blockKinds = blocks.map { it::class }.toSet()
    assertEquals(
      setOf<KClass<*>>(Heading::class, Paragraph::class, Rubric::class, Conditional::class),
      blockKinds,
    )

    // `Chosen` is left out: it is what the resolver produces for a Choice, never stored in a book.
    val expectedRuns =
      setOf<KClass<*>>(
        TextRun::class,
        NoteRef::class,
        Variant::class,
        Response::class,
        Link::class,
        Choice::class,
        ConditionalRun::class,
      )
    assertEquals(expectedRuns, runs.map { it::class }.toSet())

    val conditions =
      blocks.mapNotNull { (it as? Conditional)?.condition } +
        blocks.mapNotNull { (it as? Rubric)?.condition }
    assertEquals(
      "every rule",
      Rule.entries.toSet(),
      conditions.flatMap { it.rules }.toSet(),
    )
    assertTrue("a condition naming several rules", conditions.any { it.rules.size > 1 })
    assertEquals(
      "both speaker roles",
      SpeakerRole.entries.toSet(),
      conditions.mapNotNull { it.role }.toSet(),
    )
    assertEquals(
      "both customs, in conditions",
      Custom.entries.toSet(),
      conditions.mapNotNull { it.custom }.toSet(),
    )
    assertTrue("a negated condition", conditions.any { it.negated })

    assertEquals(
      RubricRole.entries.toSet(),
      blocks.mapNotNull { (it as? Rubric)?.role }.toSet(),
    )
    assertEquals(NoteKind.entries.toSet(), prayer.notes.map { it.kind }.toSet())

    val conditionalIds = blocks.filterIsInstance<Conditional>().map { it.id }.toSet()
    assertTrue(
      "a WHEN note attached to a conditional",
      prayer.notes.any { it.kind == NoteKind.WHEN && it.attachedTo in conditionalIds },
    )
    assertTrue("a pending link", runs.any { it is Link && it.targetId == null })
    assertTrue(
      "a choice with two options",
      runs.any { it is Choice && it.options.size == 2 },
    )
    assertTrue(
      "a variant for both customs",
      runs.any { it is Variant && it.byCustom.keys == Custom.entries.toSet() },
    )
  }
}
