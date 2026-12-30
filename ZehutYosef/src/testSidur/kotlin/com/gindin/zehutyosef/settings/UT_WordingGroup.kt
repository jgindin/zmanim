/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.ChoiceOption
import com.gindin.prayerengine.model.TextRun
import com.gindin.zehutyosef.reader.BookChoice
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wording choices grouped by the wordings they offer, on invented choices. */
class UT_WordingGroup {
  private fun choice(id: String, vararg words: String) =
    Choice(id, words.mapIndexed { i, w -> ChoiceOption("$id-$i", listOf(TextRun(w))) })

  @Test
  fun choicesWithTheSameWordingsAreOneGroupWhateverTheirIds() {
    val mincha = BookChoice("Mincha", choice("m1", "a", "b"))
    val arvit = BookChoice("Arvit", choice("a1", "a", "b"))

    val groups = groupWordings(listOf(mincha, arvit))

    assertEquals(listOf(listOf("m1", "a1")), groups.map { it.choiceIds })
    assertEquals(listOf("Mincha", "Arvit"), groups.single().prayerTitles)
  }

  @Test
  fun choicesWithOtherWordingsOrOrderAreGroupsOfTheirOwnInTheBooksOrder() {
    val first = BookChoice("Mincha", choice("m1", "a", "b"))
    val other = BookChoice("Mincha", choice("m2", "c", "d"))
    val reordered = BookChoice("Arvit", choice("a1", "b", "a"))
    val again = BookChoice("Arvit", choice("a2", "c", "d"))

    val groups = groupWordings(listOf(first, other, reordered, again))

    assertEquals(
      listOf(listOf("m1"), listOf("m2", "a2"), listOf("a1")),
      groups.map { it.choiceIds },
    )
  }

  @Test
  fun aPrayerIsNamedOnceThoughTwoOfItsChoicesAreInTheGroup() {
    val one = BookChoice("Mincha", choice("m1", "a", "b"))
    val two = BookChoice("Mincha", choice("m2", "a", "b"))

    assertEquals(listOf("Mincha"), groupWordings(listOf(one, two)).single().prayerTitles)
  }
}
