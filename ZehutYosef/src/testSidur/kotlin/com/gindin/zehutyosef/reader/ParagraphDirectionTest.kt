/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.TextRun
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Which way each paragraph of a prayer reads. */
@RunWith(RobolectricTestRunner::class)
class ParagraphDirectionTest {
  @get:Rule val compose = createComposeRule()

  private fun paragraph(id: String, vararg runs: com.gindin.prayerengine.model.Run) =
    Paragraph(id, listOf(Segment("$id.s", runs.toList())))

  private fun directionOf(text: String, vararg paragraphs: Paragraph): ResolvedTextDirection {
    val prayer = Prayer("p", "P", blocks = paragraphs.toList(), notes = emptyList())
    compose.setContent { PrayerScreen(prayer, ReaderStyle()) }
    val layouts = mutableListOf<TextLayoutResult>()
    compose
      .onNodeWithText(text, substring = true)
      .fetchSemanticsNode()
      .config[SemanticsActions.GetTextLayoutResult]
      .action!!(layouts)
    return layouts.single().getParagraphDirection(0)
  }

  @Test
  fun aParagraphWithNoHebrewReadsLeftToRight() {
    assertEquals(
      ResolvedTextDirection.Ltr,
      directionOf("Invented words", paragraph("a", TextRun("Invented words in Latin letters."))),
    )
  }

  @Test
  fun aHebrewParagraphThatOpensWithAnEnglishResponseReadsRightToLeft() {
    assertEquals(
      ResolvedTextDirection.Rtl,
      directionOf(
        "אבג",
        paragraph("a", Response(listOf(TextRun("Amen", bold = true))), TextRun(" אבג דהו.")),
      ),
    )
  }
}
