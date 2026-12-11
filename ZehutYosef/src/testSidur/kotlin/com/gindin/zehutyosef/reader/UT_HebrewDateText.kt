/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Service
import com.gindin.zehutyosef.day.DaySource
import com.gindin.zehutyosef.day.LiturgicalDay
import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewMonth
import org.junit.Assert.assertEquals
import org.junit.Test

/** The date header's text: the Hebrew date in letters, then the year in digits. */
class UT_HebrewDateText {
  private fun textOf(year: Int, month: Int, day: Int) =
    hebrewDateText(
      LiturgicalDay(
        HebrewCalendar.getForJewishDate(year, month, day),
        Service.MINCHA,
        DaySource.CHOSEN_DATE,
      )
    )

  @Test
  fun tenthOfTevet() = assertEquals("י׳ טבת תשפ״ז (5787)", textOf(5787, HebrewMonth.TEVET, 10))

  @Test
  fun fifteenthIsWrittenTetVav() =
    assertEquals("ט״ו שבט תשפ״ז (5787)", textOf(5787, HebrewMonth.SHEVAT, 15))

  @Test
  fun theAdarsOfALeapYearAreNamedApart() {
    assertEquals("א׳ אדר א׳ תשפ״ז (5787)", textOf(5787, HebrewMonth.ADAR, 1))
    assertEquals("א׳ אדר ב׳ תשפ״ז (5787)", textOf(5787, HebrewMonth.ADAR_II, 1))
  }
}
