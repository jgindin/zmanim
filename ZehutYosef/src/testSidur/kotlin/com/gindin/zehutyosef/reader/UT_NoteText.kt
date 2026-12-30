/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.graphics.Color
import com.gindin.prayerengine.model.Aside
import com.gindin.prayerengine.model.Note
import com.gindin.prayerengine.model.NoteKind
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.TextRun
import org.junit.Assert.assertEquals
import org.junit.Test

/** The text the inline note style builds, from invented notes. */
class UT_NoteText {
  private val muted = Color.Gray
  private val action = Note("n-action", NoteKind.ACTION, listOf(TextRun("bow")))
  private val source = Note("n-source", NoteKind.SOURCE, listOf(TextRun("src")))
  private val inline =
    NoteContext(listOf(action, source).associateBy { it.id }, NoteStyle.INLINE, emptyMap())

  private fun segment(id: String, vararg runs: Run) = Segment(id, runs.toList())

  private fun paragraphOf(vararg segments: Segment) = Paragraph("p", segments.toList())

  @Test
  fun actionInANonFinalSegmentEndsItsLine() {
    val paragraph =
      paragraphOf(
        segment("s1", TextRun("one"), NoteRef("n-action")),
        segment("s2", TextRun("two")),
      )
    assertEquals("one\nbow\ntwo", paragraphText(paragraph, muted, inline).text)
  }

  @Test
  fun actionInTheFinalSegmentLeavesNoTrailingNewline() {
    val paragraph =
      paragraphOf(segment("s1", TextRun("one")), segment("s2", TextRun("two"), NoteRef("n-action")))
    assertEquals("one two\nbow", paragraphText(paragraph, muted, inline).text)
  }

  @Test
  fun anActionInsideAnAsideIsShownToo() {
    val paragraph = paragraphOf(segment("s1", TextRun("one"), Aside(listOf(NoteRef("n-action")))))
    assertEquals("one ()\nbow", paragraphText(paragraph, muted, inline).text)
  }

  @Test
  fun segmentsWithoutActionsStaySeparatedBySpaces() {
    val paragraph =
      paragraphOf(
        segment("s1", TextRun("one"), NoteRef("n-source")),
        segment("s2", TextRun("two")),
      )
    assertEquals("one two", paragraphText(paragraph, muted, inline).text.replace("•", ""))
  }

  @Test
  fun inlineShowsAnActionNoteReferencedFromARubric() {
    val rubric = Rubric("r", listOf(TextRun("stand"), NoteRef("n-action")), RubricRole.INSTRUCTION)
    assertEquals("stand\nbow", rubricText(rubric, muted, inline).text)
  }
}
