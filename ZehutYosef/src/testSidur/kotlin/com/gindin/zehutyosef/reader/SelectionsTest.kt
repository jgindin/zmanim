/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gindin.prayerengine.model.Condition
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Selection
import com.gindin.prayerengine.model.SelectionOption
import com.gindin.prayerengine.model.TextRun
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How the reader asks a prayer's selections: a chip for each option, with every one at first. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class SelectionsTest {
  @get:Rule val compose = createComposeRule()

  private fun passage(option: String) =
    Conditional(
      option,
      Condition(option = option),
      listOf(Paragraph("$option-p", listOf(Segment("$option-s", listOf(TextRun("אבג")))))),
    )

  private val prayer =
    Prayer(
      "blessing",
      "Blessing",
      blocks = listOf(passage("grains"), passage("wine")),
      notes = emptyList(),
      selections =
        listOf(
          Selection(
            "food",
            "What did you eat?",
            listOf(SelectionOption("grains", "Grains"), SelectionOption("wine", "Wine")),
          )
        ),
    )

  private var picked: Set<String>? = null

  private fun show(chosen: Set<String>?) {
    compose.setContent {
      PrayerScreen(
        prayer,
        ReaderStyle(theme = ThemeChoice.LIGHT),
        chosen = chosen,
        onChoose = { picked = it },
      )
    }
  }

  @Test
  fun everyOptionIsChosenAtFirst() {
    show(chosen = null)

    compose.onNodeWithText("What did you eat?").assertIsDisplayed()
    compose.onNodeWithText("Grains").assertIsSelected()
    compose.onNodeWithText("Wine").assertIsSelected()
  }

  @Test
  fun tappingAChosenOptionLeavesItOut() {
    show(chosen = null)

    compose.onNodeWithText("Wine").performClick()

    assertEquals(setOf("grains"), picked)
  }

  @Test
  fun tappingAnOptionNotChosenAddsIt() {
    show(chosen = setOf("wine"))
    compose.onNodeWithText("Grains").assertIsNotSelected()

    compose.onNodeWithText("Grains").performClick()

    assertEquals(setOf("wine", "grains"), picked)
  }

  @Test
  fun aPrayerWithNoSelectionsAsksNothing() {
    compose.setContent {
      PrayerScreen(prayer.copy(selections = emptyList(), blocks = emptyList()), ReaderStyle())
    }

    compose.onNodeWithText("What did you eat?").assertDoesNotExist()
  }
}
