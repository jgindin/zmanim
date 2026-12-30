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

/** The festival rules in 5786, outside Israel. */
class UT_ZmanLibRulesFestivals {
  private val festivalRules =
    listOf(
      Rule.SHABBAT,
      Rule.YOM_TOV,
      Rule.CHOL_HAMOED,
      Rule.PESACH,
      Rule.SHAVUOT,
      Rule.SUKKOT,
      Rule.SHEMINI_ATZERET,
      Rule.ROSH_HASHANA,
    )

  /** The festival rules that hold on [day] of [month] 5786. */
  private fun on(month: Int, day: Int): Set<Rule> {
    val rules =
      ZmanLibRules(
        HebrewCalendar.getForJewishDate(5786, month, day),
        Service.MINCHA,
        Custom.TURKISH,
      )
    return festivalRules.filter(rules::holds).toSet()
  }

  @Test
  fun roshHashanaIsYomTov() {
    // 1 Tishrei 5786 is a Tuesday.
    assertEquals(setOf(Rule.ROSH_HASHANA, Rule.YOM_TOV), on(HebrewMonth.TISHREI, 1))
    assertEquals(setOf(Rule.ROSH_HASHANA, Rule.YOM_TOV), on(HebrewMonth.TISHREI, 2))
  }

  @Test
  fun sukkotHasYomTovThenHolHaMoedThroughHoshanaRabba() {
    assertEquals(setOf(Rule.SUKKOT, Rule.YOM_TOV), on(HebrewMonth.TISHREI, 15))
    assertEquals(setOf(Rule.SUKKOT, Rule.YOM_TOV), on(HebrewMonth.TISHREI, 16))
    assertEquals(setOf(Rule.SUKKOT, Rule.CHOL_HAMOED), on(HebrewMonth.TISHREI, 18))
    // 19 Tishrei 5786 is Shabbat Hol HaMoed.
    assertEquals(
      setOf(Rule.SUKKOT, Rule.CHOL_HAMOED, Rule.SHABBAT),
      on(HebrewMonth.TISHREI, 19),
    )
    assertEquals(setOf(Rule.SUKKOT, Rule.CHOL_HAMOED), on(HebrewMonth.TISHREI, 21))
  }

  @Test
  fun sheminiAtzeretAndSimhatTorahAreOneDayInThePrayers() {
    assertEquals(setOf(Rule.SHEMINI_ATZERET, Rule.YOM_TOV), on(HebrewMonth.TISHREI, 22))
    assertEquals(setOf(Rule.SHEMINI_ATZERET, Rule.YOM_TOV), on(HebrewMonth.TISHREI, 23))
  }

  @Test
  fun pesachHasYomTovAtBothEndsAndHolHaMoedBetween() {
    assertEquals(setOf(Rule.PESACH, Rule.YOM_TOV), on(HebrewMonth.NISSAN, 15))
    // 17 Nissan 5786 is Shabbat Hol HaMoed.
    assertEquals(
      setOf(Rule.PESACH, Rule.CHOL_HAMOED, Rule.SHABBAT),
      on(HebrewMonth.NISSAN, 17),
    )
    assertEquals(setOf(Rule.PESACH, Rule.CHOL_HAMOED), on(HebrewMonth.NISSAN, 18))
    assertEquals(setOf(Rule.PESACH, Rule.YOM_TOV), on(HebrewMonth.NISSAN, 22))
  }

  @Test
  fun shavuotIsYomTov() {
    assertEquals(setOf(Rule.SHAVUOT, Rule.YOM_TOV), on(HebrewMonth.SIVAN, 6))
    // 7 Sivan 5786 is a Saturday.
    assertEquals(setOf(Rule.SHAVUOT, Rule.YOM_TOV, Rule.SHABBAT), on(HebrewMonth.SIVAN, 7))
  }

  @Test
  fun anOrdinaryDayHasNoneAndShabbatOnlyShabbat() {
    // 10 Cheshvan 5786 is a Saturday, 11 Cheshvan a Sunday.
    assertEquals(setOf(Rule.SHABBAT), on(HebrewMonth.CHESHVAN, 10))
    assertEquals(emptySet(), on(HebrewMonth.CHESHVAN, 11))
  }
}
