/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.TextRun
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A who-says line shown with the words after it. */
@RunWith(RobolectricTestRunner::class)
class WhoSaysLineTest {
  @get:Rule val compose = createComposeRule()

  @Test
  fun aWhoSaysLineIsShownOnceInItsParagraphAndNotOnALineOfItsOwn() {
    val prayer =
      Prayer(
        "p",
        "P",
        blocks =
          listOf(
            Rubric("r", listOf(TextRun("Hazzan")), RubricRole.WHO_SAYS),
            Paragraph("q", listOf(Segment("q.s", listOf(TextRun("אבג"))))),
          ),
        notes = emptyList(),
      )
    compose.setContent { PrayerScreen(prayer, ReaderStyle()) }

    compose.onAllNodesWithText("Hazzan", substring = true).assertCountEquals(1)
    compose.onAllNodesWithText("Hazzan אבג").assertCountEquals(1)
  }

  @Test
  fun aFrameShowsItsTitleAndItsWords() {
    val prayer =
      Prayer(
        "p",
        "P",
        blocks =
          listOf(
            Framed(
              "f",
              "Framed title",
              listOf(
                Rubric("r", listOf(TextRun("Hazzan")), RubricRole.WHO_SAYS),
                Paragraph("q", listOf(Segment("q.s", listOf(TextRun("אבג"))))),
              ),
            )
          ),
        notes = emptyList(),
      )
    compose.setContent { PrayerScreen(prayer, ReaderStyle()) }

    compose.onNodeWithText("Framed title").assertIsDisplayed()
    // Inside a frame too, a who-says line opens the paragraph after it.
    compose.onAllNodesWithText("Hazzan", substring = true).assertCountEquals(1)
    compose.onNodeWithText("Hazzan אבג").assertIsDisplayed()
  }
}
