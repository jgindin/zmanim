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
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The date header's text: the Hebrew date in letters, then the year in digits, and what is special
 * about the day under it.
 */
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

  private fun descriptionOf(year: Int, month: Int, day: Int) =
    dayDescription(
      LiturgicalDay(
        HebrewCalendar.getForJewishDate(year, month, day),
        Service.MINCHA,
        DaySource.CHOSEN_DATE,
      )
    )

  @Test
  fun aFastDayIsNamed() = assertEquals("Asara B'Tevet", descriptionOf(5787, HebrewMonth.TEVET, 10))

  @Test
  fun anOrdinaryWeekdayHasNoDescription() =
    // Tuesday 17 November 2026 (7 Kislev), with nothing special about it.
    assertNull(
      dayDescription(
        LiturgicalDay(
          HebrewCalendar.getForDate(2026, java.util.Calendar.NOVEMBER, 17),
          Service.MINCHA,
          DaySource.CHOSEN_DATE,
        )
      )
    )
}
