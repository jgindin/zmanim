/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.ChoiceOption
import com.gindin.prayerengine.model.Condition
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant
import org.junit.Assert.assertEquals
import org.junit.Test

/** The section and the words around each choice, from an invented prayer. */
class UT_WordingContext {
  private fun choice(id: String) =
    Choice(
      id,
      listOf(
        ChoiceOption("$id-a", listOf(TextRun("alpha"))),
        ChoiceOption("$id-b", listOf(TextRun("beta"))),
      ),
    )

  private fun prayer(vararg blocks: com.gindin.prayerengine.model.Block) =
    Prayer("p", "Invented prayer", Service.MINCHA, blocks.toList(), emptyList())

  @Test
  fun aChoiceHasUpToFourWordsOnEachSideAndItsHeading() {
    val found =
      choicesInContext(
        prayer(
          Heading("h", "Invented part", 2),
          Paragraph(
            "p1",
            listOf(
              Segment("s1", listOf(TextRun("one two three four five "), NoteRef("n"))),
              Segment("s2", listOf(choice("c"), TextRun(" six seven eight nine ten"))),
            ),
          ),
        )
      )

    assertEquals(
      listOf(
        ChoiceInContext(
          choice("c"),
          "Invented part",
          both("…two three four five "),
          both(" six seven eight nine…"),
        )
      ),
      found,
    )
  }

  private fun both(words: String) = Custom.entries.associateWith { words }

  @Test
  fun theWordsAroundFollowEachCustom() {
    val variant =
      Variant(
        mapOf(
          Custom.RHODESLI to listOf(TextRun("rhodes")),
          Custom.TURKISH to listOf(TextRun("turkish words")),
        )
      )
    val found =
      choicesInContext(
        prayer(Paragraph("p1", listOf(Segment("s1", listOf(TextRun("one"), variant, choice("c"))))))
      )

    assertEquals(
      mapOf(Custom.RHODESLI to "one rhodes ", Custom.TURKISH to "one turkish words "),
      found.single().before,
    )
    assertEquals(emptyMap<Custom, String>(), found.single().after)
  }

  @Test
  fun aShortParagraphHasNoEllipsis() {
    val found =
      choicesInContext(
        prayer(
          Paragraph(
            "p1",
            listOf(Segment("s1", listOf(TextRun("one "), choice("c"), TextRun(" two")))),
          )
        )
      )

    assertEquals(listOf(ChoiceInContext(choice("c"), null, both("one "), both(" two"))), found)
  }

  @Test
  fun theWordsKeepNoSpaceWhereTheTextHasNone() {
    val found =
      choicesInContext(
        prayer(
          Paragraph(
            "p1",
            listOf(Segment("s1", listOf(TextRun("one two-"), choice("c"), TextRun(", three.")))),
          )
        )
      )

    assertEquals(
      listOf(ChoiceInContext(choice("c"), null, both("one two-"), both(", three."))),
      found,
    )
  }

  @Test
  fun segmentsArePartedByASpaceAsTheReaderPartsThem() {
    val found =
      choicesInContext(
        prayer(
          Paragraph(
            "p1",
            listOf(
              Segment("s1", listOf(TextRun("one:"))),
              Segment("s2", listOf(choice("c"))),
              Segment("s3", listOf(TextRun("two."))),
            ),
          )
        )
      )

    assertEquals(listOf(ChoiceInContext(choice("c"), null, both("one: "), both(" two."))), found)
  }

  @Test
  fun theLatestHeadingNamesTheSectionInsideConditionals() {
    val found =
      choicesInContext(
        prayer(
          Heading("h1", "First", 2),
          Heading("h2", "Second", 2),
          Conditional(
            "if",
            Condition(listOf(Rule.TACHANUN)),
            listOf(Paragraph("p1", listOf(Segment("s1", listOf(choice("c")))))),
          ),
        )
      )

    assertEquals(listOf(ChoiceInContext(choice("c"), "Second")), found)
  }

  @Test
  fun aChoiceOutsideAParagraphHasNoContext() {
    val found =
      choicesInContext(
        prayer(
          Heading("h", "Invented part", 2),
          Rubric("r", listOf(TextRun("say "), choice("c")), RubricRole.INSTRUCTION),
        )
      )

    assertEquals(listOf(ChoiceInContext(choice("c"))), found)
  }

  @Test
  fun aChoiceInsideAFrameHasItsSectionToo() {
    val found =
      choicesInContext(
        prayer(
          Heading("h", "Invented part", 2),
          Framed("f", "Frame", listOf(Paragraph("p1", listOf(Segment("s1", listOf(choice("c"))))))),
        )
      )

    assertEquals("Invented part", found.single().section)
  }
}
