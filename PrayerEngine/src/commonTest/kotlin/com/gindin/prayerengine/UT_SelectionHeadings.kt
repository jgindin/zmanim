/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine

import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Condition
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.ConditionalRun
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Selection
import com.gindin.prayerengine.model.SelectionOption
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.selectionHeadings
import kotlin.test.Test
import kotlin.test.assertEquals

/** The heading each selection is asked under, on invented prayers. */
class UT_SelectionHeadings {
  private val food =
    Selection("food", "Food", listOf(SelectionOption("a", "A"), SelectionOption("b", "B")))
  private val drink = Selection("drink", "Drink", listOf(SelectionOption("c", "C")))

  private fun text(id: String) = Paragraph(id, listOf(Segment("$id.s", listOf(TextRun("x")))))

  private fun prayer(vararg blocks: Block) =
    Prayer(
      "p",
      "P",
      blocks = blocks.toList(),
      notes = emptyList(),
      selections = listOf(food, drink),
    )

  @Test
  fun aSelectionIsAskedUnderTheHeadingBeforeItsFirstPassage() {
    val p =
      prayer(
        Heading("h1", "One", 1),
        text("t1"),
        Heading("h2", "Two", 1),
        Conditional("c1", Condition(rules = listOf(Rule.SHABBAT)), listOf(text("t2"))),
        Conditional("c2", Condition(option = "b"), listOf(text("t3"))),
        Heading("h3", "Three", 1),
        Conditional("c3", Condition(option = "a"), listOf(text("t4"))),
      )

    assertEquals(mapOf("food" to "h2"), p.selectionHeadings())
  }

  @Test
  fun anOptionInsideAParagraphCountsAndEachSelectionHasItsOwnHeading() {
    val inline =
      Paragraph(
        "t2",
        listOf(
          Segment("t2.s", listOf(ConditionalRun(Condition(option = "c"), listOf(TextRun("y")))))
        ),
      )
    val p =
      prayer(
        Heading("h1", "One", 1),
        Conditional("c4", Condition(option = "a"), listOf(text("t1"))),
        Heading("h2", "Two", 1),
        inline,
      )

    assertEquals(mapOf("food" to "h1", "drink" to "h2"), p.selectionHeadings())
  }

  @Test
  fun aPassageInsideAFrameCounts() {
    val p =
      prayer(
        Heading("h1", "One", 1),
        Framed("f", null, listOf(Conditional("c0", Condition(option = "c"), listOf(text("t1"))))),
      )

    assertEquals(mapOf("drink" to "h1"), p.selectionHeadings())
  }

  @Test
  fun aHeadingInsideAConditionalCountsButNoHeadingMeansNoEntry() {
    val p =
      prayer(
        Conditional("c5", Condition(option = "c"), listOf(text("t0"))),
        Conditional(
          "c6",
          Condition(rules = listOf(Rule.SHABBAT)),
          listOf(
            Heading("h1", "One", 2),
            Conditional("c7", Condition(option = "a"), listOf(text("t1"))),
          ),
        ),
      )

    assertEquals(mapOf("food" to "h1"), p.selectionHeadings())
  }
}
