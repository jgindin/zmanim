/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.rules

import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Service
import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class UT_ZmanLibRulesArvit {
  private fun holds(rule: Rule, month: Int, day: Int, custom: Custom) =
    ZmanLibRules(HebrewCalendar.getForJewishDate(5786, month, day), Service.ARVIT, custom)
      .holds(rule)

  @Test
  fun barekhiNafshiOnBothNightsOfATwoDayRoshChodeshForRhodesli() {
    // Nissan has 30 days, so Rosh Chodesh Iyar is 30 Nissan and 1 Iyar.
    assertEquals(true, holds(Rule.BAREKHI_NAFSHI, HebrewMonth.NISSAN, 30, Custom.RHODESLI))
    assertEquals(true, holds(Rule.BAREKHI_NAFSHI, HebrewMonth.IYAR, 1, Custom.RHODESLI))
  }

  @Test
  fun barekhiNafshiOnlyOnTheFirstNightOfATwoDayRoshChodeshForTurkish() {
    assertEquals(true, holds(Rule.BAREKHI_NAFSHI, HebrewMonth.NISSAN, 30, Custom.TURKISH))
    assertEquals(false, holds(Rule.BAREKHI_NAFSHI, HebrewMonth.IYAR, 1, Custom.TURKISH))
  }

  @Test
  fun barekhiNafshiOnAOneDayRoshChodeshForBoth() {
    // Iyar has 29 days, so Rosh Chodesh Sivan is 1 Sivan alone.
    assertEquals(true, holds(Rule.BAREKHI_NAFSHI, HebrewMonth.SIVAN, 1, Custom.TURKISH))
    assertEquals(true, holds(Rule.BAREKHI_NAFSHI, HebrewMonth.SIVAN, 1, Custom.RHODESLI))
  }

  @Test
  fun noBarekhiNafshiOffRoshChodesh() {
    assertEquals(false, holds(Rule.BAREKHI_NAFSHI, HebrewMonth.IYAR, 2, Custom.RHODESLI))
    assertEquals(false, holds(Rule.BAREKHI_NAFSHI, HebrewMonth.NISSAN, 29, Custom.TURKISH))
  }

  @Test
  fun theOmerIsCountedFrom16NissanThrough5Sivan() {
    assertEquals(false, holds(Rule.OMER, HebrewMonth.NISSAN, 15, Custom.RHODESLI))
    assertEquals(true, holds(Rule.OMER, HebrewMonth.NISSAN, 16, Custom.RHODESLI))
    assertEquals(true, holds(Rule.OMER, HebrewMonth.IYAR, 18, Custom.RHODESLI))
    assertEquals(true, holds(Rule.OMER, HebrewMonth.SIVAN, 5, Custom.RHODESLI))
    assertEquals(false, holds(Rule.OMER, HebrewMonth.SIVAN, 6, Custom.RHODESLI))
  }
}
