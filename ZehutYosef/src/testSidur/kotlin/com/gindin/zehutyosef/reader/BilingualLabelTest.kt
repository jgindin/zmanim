/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.TextRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An instruction made of a Hebrew label and its English, spread across its line. */
@RunWith(RobolectricTestRunner::class)
class BilingualLabelTest {
  @get:Rule val compose = createComposeRule()

  private fun parts(text: String) =
    bilingualParts(AnnotatedString(text))?.let { (hebrew, english) -> hebrew.text to english.text }

  @Test
  fun aHebrewLabelAndItsEnglishArePartedWhereTheWordsChangeScript() {
    assertEquals("אבג דהו" to "At an invented meal", parts("אבג דהו At an invented meal"))
    // Punctuation stays with the words it follows, and an English part may come first.
    assertEquals("אבג:" to "(Before an invented food)", parts("אבג: (Before an invented food)"))
    assertEquals("אבג" to "An invented label", parts("An invented label אבג"))
  }

  @Test
  fun anInstructionThatMixesTheScriptsIsNotParted() {
    assertNull(parts("Say אבג after the invented line"))
    assertNull(parts("An invented instruction"))
    assertNull(parts("אבג דהו"))
  }

  @Test
  fun theHebrewStandsAtTheLeftAndTheEnglishAtTheRight() {
    val prayer =
      Prayer(
        "p",
        "P",
        blocks =
          listOf(
            Rubric("r", listOf(TextRun("אבג דהו At an invented meal")), RubricRole.INSTRUCTION),
            Paragraph("q", listOf(Segment("q.s", listOf(TextRun("זחט"))))),
          ),
        notes = emptyList(),
      )
    compose.setContent { PrayerScreen(prayer, ReaderStyle()) }

    val list = compose.onNodeWithTag(PRAYER_LIST_TAG).getBoundsInRoot()
    val hebrew = compose.onNodeWithText("אבג דהו").getBoundsInRoot()
    val englishNode = compose.onNodeWithText("At an invented meal")
    val english = englishNode.getBoundsInRoot()
    assertTrue(hebrew.left < list.left + 24.dp)
    assertTrue(english.right > list.right - 24.dp)
    assertTrue(hebrew.top < english.bottom && english.top < hebrew.bottom)
    // The English ends at the right edge of its space, not just its box.
    val layouts = mutableListOf<TextLayoutResult>()
    englishNode
      .fetchSemanticsNode()
      .config[SemanticsActions.GetTextLayoutResult]
      .action
      ?.invoke(layouts)
    val layout = layouts.single()
    assertEquals(layout.size.width.toFloat(), layout.getLineRight(0), 1f)
    assertTrue(layout.getLineLeft(0) > 0f)
  }
}
