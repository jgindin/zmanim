/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.TextRun

/** The space above a block in the prayer, which tells the parts of a beracha from the berachot. */
internal enum class Gap {
  /** Nothing: the first block, and a who-says line that the paragraph after it shows. */
  NONE,

  /** A little: between an instruction and the words it is about. */
  SMALL,

  /** Above a heading, which parts it from the text before it. */
  ABOVE_HEADING,

  /** A little: between a heading and the text it labels. */
  BELOW_HEADING,

  /** Half a line: between two paragraphs that do not close a beracha, such as its parts. */
  HALF_LINE,

  /** A whole line: after a paragraph that closes a beracha. */
  LINE,

  /** Between any other two blocks. */
  BLOCK,
}

/**
 * The [Gap] above each of [blocks], in order. A who-says line in [speakers] is shown by the
 * paragraph after it, so it takes no space and that paragraph is spaced from the block before it.
 */
internal fun gapsBefore(blocks: List<Block>, speakers: Map<String, Rubric>): List<Gap> {
  val shownBySpeaker = speakers.values.toSet()
  var previous: Block? = null
  return blocks.map { block ->
    if (block in shownBySpeaker) return@map Gap.NONE
    val gap = gapBetween(previous, block)
    previous = block
    gap
  }
}

private fun gapBetween(previous: Block?, block: Block): Gap =
  when {
    previous == null -> Gap.NONE
    block is Heading -> Gap.ABOVE_HEADING
    previous is Heading -> Gap.BELOW_HEADING
    previous is Rubric && block is Paragraph -> Gap.SMALL
    previous is Paragraph && block is Paragraph ->
      if (closesABeracha(previous)) Gap.LINE else Gap.HALF_LINE
    else -> Gap.BLOCK
  }

/**
 * Whether [paragraph] ends with a beracha's closing: its last sentence starts with "ברוך אתה". The
 * pointing is ignored, and so are the responses and asides after it, such as "Amen".
 */
internal fun closesABeracha(paragraph: Paragraph): Boolean {
  val words = paragraph.segments.joinToString(" ") { plainWords(it.runs) }.unpointed().trim()
  val opening = words.lastIndexOf(BARUKH_ATA)
  if (opening < 0) return false
  return words.substring(opening).trimEnd(*SENTENCE_ENDS).none { it in SENTENCE_ENDS }
}

// A response, an aside or a note's marker shows no words of its own here (see [shown]).
private fun plainWords(runs: List<Run>): String =
  runs.joinToString("") { run ->
    if (run is TextRun) run.text else plainWords(run.shown().orEmpty())
  }

/** [this] without its vowels and cantillation marks, which a closing may be printed with or not. */
private fun String.unpointed(): String = filterNot {
  Character.getType(it) == Character.NON_SPACING_MARK.toInt()
}

private const val BARUKH_ATA = "ברוך אתה"
private val SENTENCE_ENDS = charArrayOf(':', '׃', '.')
