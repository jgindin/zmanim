/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.em
import com.gindin.prayerengine.model.Aside
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.ChoiceOption
import com.gindin.prayerengine.model.Condition
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.ConditionalRun
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Selection
import com.gindin.prayerengine.model.SelectionOption
import com.gindin.prayerengine.model.Series
import com.gindin.prayerengine.model.SeriesItem
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The text the reader builds from runs, on invented words (a, b, c ...). */
class UT_PrayerText {
  private val muted = Color.Gray

  private fun paragraph(vararg runs: Run) = Paragraph("p", listOf(Segment("s", runs.toList())))

  private fun text(vararg runs: Run): String = paragraphText(paragraph(*runs), muted).text

  private fun t(text: String) = TextRun(text)

  @Test
  fun responseGetsParenthesesAndSpacesWhereNeighborsHaveNone() {
    assertEquals("a (b) c", text(t("a"), Response(listOf(t("b"))), t("c")))
  }

  @Test
  fun responseAddsNoSpaceWhereNeighborsAlreadyHaveOne() {
    assertEquals("a (b) c", text(t("a "), Response(listOf(t("b"))), t(" c")))
  }

  @Test
  fun responseAtTheStartHasNoLeadingSpace() {
    assertEquals("(b) c", text(Response(listOf(t("b"))), t("c")))
  }

  @Test
  fun asideIsMutedInItalicsInParenthesesAndSetOffBySpaces() {
    val built = paragraphText(paragraph(t("a"), Aside(listOf(t("b"))), t("c")), muted)

    assertEquals("a (b) c", built.text)
    val aside = built.spanStyles.single { it.start == 2 }
    assertEquals(5, aside.end)
    assertEquals(muted, aside.item.color)
    assertEquals(FontStyle.Italic, aside.item.fontStyle)
  }

  @Test
  fun screenReaderHearsAnAsideAsItIsShown() {
    assertEquals("a (b) c", describe(paragraph(t("a"), Aside(listOf(t("b"))), t("c")), "Label"))
  }

  @Test
  fun variantShowsTheRhodesliWording() {
    val variant =
      Variant(
        mapOf(Custom.TURKISH to listOf(t("turkish")), Custom.RHODESLI to listOf(t("rhodesli")))
      )
    assertEquals("a rhodesli c", text(t("a"), variant, t("c")))
  }

  @Test
  fun choiceShowsTheFirstOption() {
    val choice =
      Choice(
        "ch",
        listOf(ChoiceOption("o1", listOf(t("first"))), ChoiceOption("o2", listOf(t("second")))),
      )
    assertEquals("a first c", text(t("a"), choice, t("c")))
  }

  @Test
  fun conditionalRunShowsItsWordsUntilResolved() {
    val run = ConditionalRun(Condition(rules = listOf(Rule.TEN_DAYS_OF_REPENTANCE)), listOf(t("b")))
    assertEquals("a b c", text(t("a"), run, t("c")))
  }

  @Test
  fun aChoiceInsideAnAsideIsOffered() {
    val choice = Choice("ch", listOf(ChoiceOption("o1", listOf(t("first")))))
    val prayer =
      Prayer("p", "P", Service.MINCHA, listOf(paragraph(Aside(listOf(choice)))), emptyList())
    assertEquals(listOf(choice), choicesOf(prayer))
  }

  @Test
  fun aChoiceInsideAConditionalRunIsOffered() {
    val choice = Choice("ch", listOf(ChoiceOption("o1", listOf(t("first")))))
    val run = ConditionalRun(Condition(rules = listOf(Rule.TEN_DAYS_OF_REPENTANCE)), listOf(choice))
    val prayer = Prayer("p", "P", Service.MINCHA, listOf(paragraph(run)), emptyList())
    assertEquals(listOf(choice), choicesOf(prayer))
  }

  @Test
  fun aWhoSaysLineOpensTheParagraphAfterItOnTheSameLine() {
    val who = Rubric("r", listOf(t("Hazzan")), RubricRole.WHO_SAYS)
    val built = paragraphText(paragraph(t("a")), muted, speaker = who)

    assertEquals("Hazzan a", built.text)
    val label = built.spanStyles.single { it.start == 0 }
    assertEquals(6, label.end)
    assertEquals(muted, label.item.color)
    assertEquals(FontStyle.Italic, label.item.fontStyle)
    assertTrue(label.item.fontSize.value < 1f)
    assertEquals(FontFamily.Default, label.item.fontFamily)
    assertEquals("Hazzan a", describe(paragraph(t("a")), "Label", who))
  }

  @Test
  fun onlyAWhoSaysLineBeforeAParagraphJoinsIt() {
    val who = Rubric("r1", listOf(t("Hazzan")), RubricRole.WHO_SAYS)
    val instruction = Rubric("r2", listOf(t("Bow")), RubricRole.INSTRUCTION)
    val lonely = Rubric("r3", listOf(t("Congregation")), RubricRole.WHO_SAYS)
    val p1 = Paragraph("p1", listOf(Segment("s1", listOf(t("a")))))
    val p2 = Paragraph("p2", listOf(Segment("s2", listOf(t("b")))))

    val found = speakers(listOf(who, p1, instruction, p2, lonely, Heading("h", "H", 1)))

    assertEquals(mapOf("p1" to who), found)
  }

  @Test
  fun aChoiceInsideASeriesItemIsOffered() {
    val choice = Choice("ch", listOf(ChoiceOption("o1", listOf(t("first")))))
    val series = Series(listOf(SeriesItem(Condition(option = "x"), listOf(t("a")), listOf(choice))))
    val prayer =
      Prayer(
        "p",
        "P",
        Service.MINCHA,
        listOf(paragraph(series)),
        emptyList(),
        listOf(Selection("s", "S", listOf(SelectionOption("x", "X")))),
      )
    assertEquals(listOf(choice), choicesOf(prayer))
  }

  @Test
  fun aChoiceInsideAFrameIsOffered() {
    val choice = Choice("ch", listOf(ChoiceOption("o1", listOf(t("first")))))
    val prayer =
      Prayer(
        "p",
        "P",
        Service.MINCHA,
        listOf(Framed("f", null, listOf(paragraph(choice)))),
        emptyList(),
      )
    assertEquals(listOf(choice), choicesOf(prayer))
  }

  @Test
  fun aSeriesShowsEveryItemUntilResolved() {
    val series =
      Series(
        listOf(
          SeriesItem(Condition(option = "x"), listOf(t("al x")), listOf(t("ve'al x"))),
          SeriesItem(Condition(option = "y"), listOf(t("al y")), listOf(t("ve'al y"))),
        )
      )
    assertEquals("a al x, ve'al y b", text(t("a "), series, t(" b")))
  }

  @Test
  fun segmentsAreJoinedByASpace() {
    val two = Paragraph("p", listOf(Segment("s1", listOf(t("a"))), Segment("s2", listOf(t("b")))))
    assertEquals("a b", paragraphText(two, muted).text)
  }

  @Test
  fun conditionalBlocksAreFlattenedIntoTheirContents() {
    val inner = paragraph(t("x"))
    val outer = Paragraph("q", listOf(Segment("qs", listOf(t("y")))))
    val nested = Conditional("c2", Condition(rules = listOf(Rule.TACHANUN)), listOf(outer))
    val blocks =
      flatten(
        listOf(inner, Conditional("c1", Condition(rules = listOf(Rule.PURIM)), listOf(nested)))
      )
    assertEquals(listOf("p", "q"), blocks.map { it.id })
  }

  @Test
  fun screenReaderHearsTheResponseDescriptionBeforeItsText() {
    assertEquals(
      "a Invented label: b c",
      describe(paragraph(t("a"), Response(listOf(t("b"))), t("c")), "Invented label"),
    )
  }

  @Test
  fun hebrewInAnInstructionIsSetALittleSmallerThanItsEnglish() {
    val rubric =
      Rubric("r", listOf(t("Say "), t("בָּרוּךְ שֵׁם"), t(" softly")), RubricRole.INSTRUCTION)

    val text = rubricText(rubric, Color.Gray)

    val smaller = text.spanStyles.filter { it.item.fontSize == HEBREW_IN_ENGLISH.em }
    assertEquals(listOf("בָּרוּךְ שֵׁם"), smaller.map { text.text.substring(it.start, it.end) })
    assertTrue(HEBREW_IN_ENGLISH < 1f)
  }
}
