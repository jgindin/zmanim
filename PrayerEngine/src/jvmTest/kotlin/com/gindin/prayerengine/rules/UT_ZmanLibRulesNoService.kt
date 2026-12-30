/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.rules

import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.dependsOnService
import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The rules for a prayer said at any time of day, such as a blessing after food. */
class UT_ZmanLibRulesNoService {
  // 1 Tevet 5786 is Rosh Chodesh and a day of Hanukkah.
  private val rules =
    ZmanLibRules(HebrewCalendar.getForJewishDate(5786, HebrewMonth.TEVET, 1), null, Custom.TURKISH)

  @Test
  fun dayRulesAreAnswered() {
    assertEquals(true, rules.holds(Rule.ROSH_CHODESH))
    assertEquals(true, rules.holds(Rule.HANUKKAH))
    assertEquals(false, rules.holds(Rule.PURIM))
  }

  @Test
  fun aRuleThatDependsOnTheServiceIsNotAnswered() {
    for (rule in Rule.entries.filter { it.dependsOnService }) {
      assertFailsWith<IllegalArgumentException>(rule.name) { rules.holds(rule) }
    }
  }

  @Test
  fun theRulesThatDependOnTheServiceAreTachanunBarekhenuAndMoridHaTal() {
    assertEquals(
      setOf(Rule.TACHANUN, Rule.BAREKHENU_SUMMER, Rule.MORID_HATAL),
      Rule.entries.filter { it.dependsOnService }.toSet(),
    )
  }
}
