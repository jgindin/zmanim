/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine

import com.gindin.prayerengine.model.Aside
import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.Chosen
import com.gindin.prayerengine.model.Condition
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.ConditionalRun
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Link
import com.gindin.prayerengine.model.Note
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Series
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant
import com.gindin.prayerengine.rules.RuleEvaluator

/**
 * Returns this prayer as the reader shows it for a day and a custom: passages and [ConditionalRun]s
 * whose conditions fail are gone, a [Variant] is its [custom]'s wording, and a [Choice] is a
 * [Chosen] holding the option [wordings] names by choice id (the first option when it names none
 * the choice has). A condition's option holds when it is in [chosen], or always when [chosen] is
 * null, the reader not having chosen yet. Notes attached to a conditional are dropped, since the
 * conditional has been decided, and so are the references to notes that are gone.
 */
public fun Prayer.resolve(
  rules: RuleEvaluator,
  custom: Custom,
  wordings: Map<String, String> = emptyMap(),
  chosen: Set<String>? = null,
): Prayer {
  val conditionalIds = mutableSetOf<String>()
  collectConditionalIds(blocks, conditionalIds)
  val keptNotes = notes.filter { it.attachedTo == null || it.attachedTo !in conditionalIds }
  val noteIds = keptNotes.map { it.id }.toSet()
  val resolver = Resolver(rules, custom, wordings, chosen, noteIds)
  return copy(
    blocks = resolver.blocks(blocks),
    notes = keptNotes.map { resolver.note(it) },
  )
}

private fun collectConditionalIds(blocks: List<Block>, into: MutableSet<String>) {
  for (block in blocks) {
    if (block is Conditional) {
      into.add(block.id)
      collectConditionalIds(block.blocks, into)
    }
    if (block is Framed) collectConditionalIds(block.blocks, into)
  }
}

private class Resolver(
  private val rules: RuleEvaluator,
  private val userCustom: Custom,
  private val wordings: Map<String, String>,
  private val chosen: Set<String>?,
  private val noteIds: Set<String>,
) {
  fun note(note: Note): Note = note.copy(runs = runs(note.runs))

  fun blocks(blocks: List<Block>): List<Block> = blocks.flatMap { block(it) }

  private fun block(block: Block): List<Block> =
    when (block) {
      is Heading -> listOf(block)
      is Paragraph -> listOf(block.copy(segments = block.segments.map(::segment)))
      is Rubric ->
        if (block.condition.holdsOrAbsent()) listOf(block.copy(runs = runs(block.runs)))
        else emptyList()
      is Conditional -> if (block.condition.holds()) blocks(block.blocks) else emptyList()
      // A frame with nothing left in it for the day is not shown.
      is Framed ->
        blocks(block.blocks).let { if (it.isEmpty()) it else listOf(block.copy(blocks = it)) }
    }

  private fun segment(segment: Segment): Segment = segment.copy(runs = runs(segment.runs))

  private fun runs(runs: List<Run>): List<Run> = runs.flatMap { run(it) }

  private fun run(run: Run): List<Run> =
    when (run) {
      is TextRun -> listOf(run)
      is NoteRef -> if (run.noteId in noteIds) listOf(run) else emptyList()
      is Variant -> runs(run.byCustom[userCustom].orEmpty())
      is Response -> listOf(run.copy(runs = runs(run.runs)))
      is Aside -> listOf(run.copy(runs = runs(run.runs)))
      is Link -> listOf(run.copy(runs = runs(run.runs)))
      is Chosen -> listOf(run.copy(runs = runs(run.runs)))
      is ConditionalRun -> if (run.condition.holds()) runs(run.runs) else emptyList()
      is Series -> series(run)
      is Choice -> chosen(run)
    }

  /** The option of [choice] that the user picked, or its first. */
  private fun chosen(choice: Choice): List<Run> {
    val option =
      choice.options.firstOrNull { it.id == wordings[choice.id] } ?: choice.options.firstOrNull()
    return if (option == null) emptyList()
    else listOf(Chosen(choice.id, option.id, runs(option.runs)))
  }

  /** The items of [series] that hold, joined, the first with its own words. */
  private fun series(series: Series): List<Run> =
    series.items
      .filter { it.condition.holds() }
      .flatMapIndexed { index, item ->
        if (index == 0) runs(item.first)
        else listOf(TextRun(series.separator)) + runs(item.following)
      }

  private fun Condition?.holdsOrAbsent(): Boolean = this == null || holds()

  private fun Condition.holds(): Boolean =
    (this.rules.isEmpty() || this.rules.any { this@Resolver.rules.holds(it) } != negated) &&
      (custom == null || custom == userCustom) &&
      (option == null || chosen == null || option in chosen)
}
