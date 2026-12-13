/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Naming a prayer by its section in the book, for the drawer's bookmarks. */
class UT_PrayerTitle {
  private val sections =
    listOf(
      Section(
        "s-week",
        "Invented weekday",
        children =
          listOf(
            Section("s-part", "Invented part", prayerId = "mincha", anchorId = "h2"),
            Section("s-mincha", "Invented afternoon", prayerId = "mincha"),
          ),
      ),
      Section("s-night", "Invented evening", prayerId = "arvit"),
    )

  @Test
  fun aPrayerIsNamedByTheSectionThatOpensIt() {
    assertEquals("Invented afternoon", prayerTitle(sections, "mincha"))
    assertEquals("Invented evening", prayerTitle(sections, "arvit"))
  }

  @Test fun aPrayerWithNoSectionHasNoName() = assertNull(prayerTitle(sections, "shacharit"))
}
