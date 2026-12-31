/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.unit.dp
import com.gindin.prayerengine.model.Condition
import com.gindin.prayerengine.model.ConditionalRun
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.TextRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The space above each block, on invented words. */
class UT_Gap {
  private var next = 0

  private fun paragraph(vararg runs: Run) =
    Paragraph("p${next++}", listOf(Segment("s$next", runs.toList())))

  private fun words(text: String) = paragraph(TextRun(text))

  private fun instruction() = Rubric("r${next++}", listOf(TextRun("Stand")), RubricRole.INSTRUCTION)

  @Test
  fun aParagraphEndingWithAClosingClosesABeracha() {
    assertTrue(closesABeracha(words("אבג דהו. בָּרוּךְ אַתָּה יְיָ, מְחַיֵּה הַמֵּתִים:")))
    assertTrue(closesABeracha(words("ברוך אתה יי, גואל ישראל")))
  }

  @Test
  fun aClosingFollowedByAnotherSentenceDoesNotCloseIt() {
    assertFalse(closesABeracha(words("בָּרוּךְ אַתָּה יְיָ, מְחַיֵּה הַמֵּתִים: אבג דהו:")))
    assertFalse(closesABeracha(words("אבג דהו:")))
  }

  @Test
  fun theResponseAfterAClosingIsIgnored() {
    val closing =
      paragraph(TextRun("בָּרוּךְ אַתָּה יְיָ, אבג:"), Response(listOf(TextRun("אָמֵן:"))))
    assertTrue(closesABeracha(closing))
  }

  @Test
  fun aClosingInsideAWordingForTheDayCounts() {
    val tenDays =
      ConditionalRun(
        Condition(rules = listOf(Rule.TEN_DAYS_OF_REPENTANCE)),
        listOf(TextRun("בָּרוּךְ אַתָּה יְיָ, הַמֶּלֶךְ הַקָּדוֹשׁ:")),
      )
    assertTrue(closesABeracha(paragraph(TextRun("אבג: "), tenDays)))
  }

  @Test
  fun partsOfABerachaAreHalfALineApartAndBerachotALine() {
    val start = words("אַתָּה גִבּוֹר:")
    val middle = words("מַשִּׁיב הָרוּחַ:")
    val closing = words("בָּרוּךְ אַתָּה יְיָ, מְחַיֵּה הַמֵּתִים:")
    val nextOne = words("אַתָּה קָדוֹשׁ:")

    assertEquals(
      listOf(Gap.NONE, Gap.HALF_LINE, Gap.HALF_LINE, Gap.LINE),
      gapsBefore(listOf(start, middle, closing, nextOne), emptyMap()),
    )
  }

  @Test
  fun anInstructionIsCloseToItsWordsAndAHeadingToWhatFollowsIt() {
    val heading = Heading("h", "H", 1)
    val first = instruction()
    val text = words("אבג:")
    val second = instruction()

    assertEquals(
      listOf(Gap.NONE, Gap.BELOW_HEADING, Gap.SMALL, Gap.BLOCK, Gap.ABOVE_HEADING),
      gapsBefore(listOf(heading, first, text, second, Heading("h2", "H", 2)), emptyMap()),
    )
  }

  @Test
  fun aHeadingRightAfterAnotherKeepsItsSpaceAbove() {
    assertEquals(
      listOf(Gap.NONE, Gap.ABOVE_HEADING),
      gapsBefore(listOf(Heading("h1", "H", 1), Heading("h2", "H", 2)), emptyMap()),
    )
  }

  @Test
  fun aWhoSaysLineShownByItsParagraphTakesNoSpace() {
    val before = words("בָּרוּךְ אַתָּה יְיָ, אבג:")
    val who = Rubric("who", listOf(TextRun("Hazzan")), RubricRole.WHO_SAYS)
    val after = words("אבג")

    assertEquals(
      listOf(Gap.NONE, Gap.NONE, Gap.LINE),
      gapsBefore(listOf(before, who, after), mapOf(after.id to who)),
    )
  }

  @Test
  fun aHeadingIsSetRightAboveWhatItLabels() {
    assertEquals(gapSize(Gap.SMALL, line = 27.dp), gapSize(Gap.BELOW_HEADING, line = 27.dp))
  }

  @Test
  fun paragraphsArePartedByHalfALineAndBerachotByAWholeOne() {
    assertEquals(13.5.dp, gapSize(Gap.HALF_LINE, line = 27.dp))
    assertEquals(27.dp, gapSize(Gap.LINE, line = 27.dp))
  }
}
