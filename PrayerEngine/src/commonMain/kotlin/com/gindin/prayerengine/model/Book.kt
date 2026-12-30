/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.model

import kotlinx.serialization.Serializable

/** The whole book: a format version and the tree of sections. */
@Serializable public data class Book(val formatVersion: Int, val sections: List<Section>)

/**
 * A table-of-contents entry, optionally pointing at a prayer and an anchor in it. A section that
 * opens a whole prayer may name the [service] the prayer is said at, so a reader can find a day's
 * services without reading every prayer.
 */
@Serializable
public data class Section(
  val id: String,
  val title: String,
  val prayerId: String? = null,
  val anchorId: String? = null,
  val children: List<Section> = emptyList(),
  val service: Service? = null,
) {
  init {
    require(service == null || (prayerId != null && anchorId == null)) {
      "Only a section that opens a whole prayer names a service: $id"
    }
  }
}

/**
 * One prayer: its blocks and the notes they refer to. [service] is the service it is said at, or
 * null for one said at any time of day, such as a blessing after food, whose conditions use no rule
 * that depends on the service ([Rule.dependsOnService]). [selections] are the questions the reader
 * asks before showing it, such as what was eaten; a condition may name only one of their options.
 */
@Serializable
public data class Prayer(
  val id: String,
  val title: String,
  val service: Service? = null,
  val blocks: List<Block>,
  val notes: List<Note>,
  val selections: List<Selection> = emptyList(),
) {
  init {
    val options = selections.flatMap { s -> s.options.map { it.id } }
    require(options.size == options.toSet().size) { "Two options share an id in prayer $id" }
    val named = mutableSetOf<String>()
    collectOptions(blocks, named)
    val unknown = named - options.toSet()
    require(unknown.isEmpty()) { "Prayer $id names options it does not declare: $unknown" }
  }
}

/**
 * A question the reader asks about a prayer, such as what was eaten, answered by choosing any of
 * its [options]; every option is chosen until the reader chooses otherwise.
 */
@Serializable
public data class Selection(val id: String, val title: String, val options: List<SelectionOption>) {
  init {
    require(options.isNotEmpty()) { "Selection $id has no options" }
    require(options.map { it.id }.toSet().size == options.size) {
      "Two options of selection $id share an id"
    }
  }
}

/** One answer to a [Selection]: the id a [Condition.option] names, and its [title]. */
@Serializable public data class SelectionOption(val id: String, val title: String)

/**
 * The heading each of the prayer's selections is asked under, by selection id: the last heading
 * before the first passage that names one of its options. It is worked out from the prayer as the
 * book has it, so it stays put whatever options the reader turns off. A selection with no heading
 * before its first passage, or whose options no passage names, has no entry.
 */
public fun Prayer.selectionHeadings(): Map<String, String> {
  val selectionOf = selections.flatMap { s -> s.options.map { it.id to s.id } }.toMap()
  val found = mutableMapOf<String, String>()
  var heading: String? = null
  fun visit(blocks: List<Block>) {
    for (block in blocks) {
      if (block is Heading) heading = block.id
      val named = mutableSetOf<String>()
      when (block) {
        is Conditional -> block.condition.option?.let(named::add)
        else -> collectOptions(listOf(block), named)
      }
      val at = heading
      if (at != null) named.mapNotNull(selectionOf::get).forEach { found.putIfAbsent(it, at) }
      if (block is Conditional) visit(block.blocks)
    }
  }
  visit(blocks)
  return found
}

private fun collectOptions(blocks: List<Block>, into: MutableSet<String>) {
  for (block in blocks) {
    when (block) {
      is Heading -> {}
      is Paragraph -> block.segments.forEach { collectOptionsInRuns(it.runs, into) }
      is Rubric -> {
        block.condition?.option?.let(into::add)
        collectOptionsInRuns(block.runs, into)
      }
      is Conditional -> {
        block.condition.option?.let(into::add)
        collectOptions(block.blocks, into)
      }
      is Framed -> collectOptions(block.blocks, into)
    }
  }
}

private fun collectOptionsInRuns(runs: List<Run>, into: MutableSet<String>) {
  for (run in runs) {
    when (run) {
      is TextRun,
      is NoteRef -> {}
      is Variant -> run.byCustom.values.forEach { collectOptionsInRuns(it, into) }
      is Response -> collectOptionsInRuns(run.runs, into)
      is Aside -> collectOptionsInRuns(run.runs, into)
      is Link -> collectOptionsInRuns(run.runs, into)
      is Choice -> run.options.forEach { collectOptionsInRuns(it.runs, into) }
      is Chosen -> collectOptionsInRuns(run.runs, into)
      is ConditionalRun -> {
        run.condition.option?.let(into::add)
        collectOptionsInRuns(run.runs, into)
      }
      is Series ->
        run.items.forEach { item ->
          item.condition.option?.let(into::add)
          collectOptionsInRuns(item.first, into)
          collectOptionsInRuns(item.following, into)
        }
    }
  }
}
