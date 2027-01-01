/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant

/** How many words of the text around a choice the settings show on each side of it. */
internal const val CONTEXT_WORDS = 4

private const val ELLIPSIS = "…"

/**
 * A [choice] and where it is: the [section] heading above it, if any, and up to [CONTEXT_WORDS]
 * words of its paragraph [before] and [after] it in each custom's wording, with an ellipsis where
 * the paragraph goes on, and with the space that parts them from the choice where the text has one
 * (none after a maqaf or before a comma). A custom with no words on a side has none in the map.
 */
data class ChoiceInContext(
  val choice: Choice,
  val section: String? = null,
  val before: Map<Custom, String> = emptyMap(),
  val after: Map<Custom, String> = emptyMap(),
)

/**
 * Every choice in [prayer] (as it stands in the book, unresolved), each once, in reading order,
 * with its context. A choice that is not directly in a paragraph's text has no words around it.
 */
internal fun choicesInContext(prayer: Prayer): List<ChoiceInContext> {
  val inText = mutableMapOf<String, ChoiceInContext>()
  ContextWalk { inText.putIfAbsent(it.choice.id, it) }.blocks(prayer.blocks)
  return choicesOf(prayer).map { inText[it.id] ?: ChoiceInContext(it) }
}

private class ContextWalk(private val emit: (ChoiceInContext) -> Unit) {
  private var section: String? = null

  fun blocks(blocks: List<Block>) {
    for (block in blocks) {
      when (block) {
        is Heading -> section = block.text.trim()
        is Paragraph -> paragraph(block)
        is Conditional -> blocks(block.blocks)
        is Framed -> blocks(block.blocks)
        is Rubric -> Unit
      }
    }
  }

  private fun paragraph(paragraph: Paragraph) {
    // The reader parts a paragraph's segments by a space.
    val runs =
      paragraph.segments.flatMapIndexed { index, segment ->
        if (index > 0) listOf(TextRun(" ")) + segment.runs else segment.runs
      }
    runs.forEachIndexed { index, run ->
      if (run is Choice) {
        val before = runs.subList(0, index)
        val after = runs.subList(index + 1, runs.size)
        emit(
          ChoiceInContext(
            run,
            section,
            byCustom { lastWords(plainText(before, it)) },
            byCustom { firstWords(plainText(after, it)) },
          )
        )
      }
    }
  }
}

private fun byCustom(words: (Custom) -> String): Map<Custom, String> =
  Custom.entries.associateWith(words).filterValues { it.isNotEmpty() }

/**
 * [runs] as plain text in [custom]'s wording, without note markers. Words of a run that stands on
 * its own are set off by spaces, as the reader sets them off.
 */
private fun plainText(runs: List<Run>, custom: Custom): String =
  runs.joinToString("") { run ->
    when (run) {
      is TextRun -> run.text
      is Variant -> " ${plainText(run.byCustom[custom].orEmpty(), custom)} "
      is Response -> " (${plainText(run.runs, custom)}) "
      is NoteRef -> ""
      else -> " ${plainText(run.shown().orEmpty(), custom)} "
    }
  }

private fun words(text: String) = text.split(Regex("\\s+")).filter { it.isNotEmpty() }

private fun lastWords(text: String): String {
  val words = words(text)
  if (words.isEmpty()) return ""
  val shown = words.takeLast(CONTEXT_WORDS).joinToString(" ")
  val gap = if (text.last().isWhitespace()) " " else ""
  return (if (words.size > CONTEXT_WORDS) "$ELLIPSIS$shown" else shown) + gap
}

private fun firstWords(text: String): String {
  val words = words(text)
  if (words.isEmpty()) return ""
  val shown = words.take(CONTEXT_WORDS).joinToString(" ")
  val gap = if (text.first().isWhitespace()) " " else ""
  return gap + if (words.size > CONTEXT_WORDS) "$shown$ELLIPSIS" else shown
}
