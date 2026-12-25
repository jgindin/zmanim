/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.rules

import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Service
import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.calendar.HebrewMonth
import java.util.Calendar
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tachanun on the days listed on page 43 of Zehut Yosef: none on Shabbat, Rosh Chodesh, the
 * festivals, all of Nissan, and the other days named in the tests below; none at Mincha on an erev.
 */
class UT_ZmanLibRulesTachanun {
  private fun tachanun(date: HebrewDate, service: Service) =
    ZmanLibRules(date, service, Custom.RHODESLI).holds(Rule.TACHANUN)

  @Test
  fun onShabbat() {

    val jan6In2017 = HebrewCalendar.getForDate(2017, Calendar.JANUARY, 6)
    assertTrue(tachanun(jan6In2017, Service.SHACHRIT))
    assertFalse(tachanun(jan6In2017, Service.MINCHA))
    assertFalse(tachanun(jan6In2017, Service.ARVIT))

    val jan7In2017 = HebrewCalendar.getForDate(2017, Calendar.JANUARY, 7)
    assertFalse(tachanun(jan7In2017, Service.SHACHRIT))
    assertFalse(tachanun(jan7In2017, Service.MINCHA))
    assertFalse(tachanun(jan7In2017, Service.ARVIT))
  }

  @Test
  fun onRoshChodesh() {

    // This is also Shabbat...
    val jan28In2017 = HebrewCalendar.getForDate(2017, Calendar.JANUARY, 28)
    assertFalse(tachanun(jan28In2017, Service.SHACHRIT))
    assertFalse(tachanun(jan28In2017, Service.MINCHA))
    assertFalse(tachanun(jan28In2017, Service.ARVIT))

    // Erev Rosh Chodesh
    val aug22In2017 = HebrewCalendar.getForDate(2017, Calendar.AUGUST, 21)
    assertTrue(tachanun(aug22In2017, Service.SHACHRIT))
    assertFalse(tachanun(aug22In2017, Service.MINCHA))
    assertFalse(tachanun(aug22In2017, Service.ARVIT))

    // 30 Av
    val aug23In2017 = aug22In2017.tomorrow()
    assertFalse(tachanun(aug23In2017, Service.SHACHRIT))
    assertFalse(tachanun(aug23In2017, Service.MINCHA))
    assertFalse(tachanun(aug23In2017, Service.ARVIT))

    // 1 Elul
    val aug24In2017 = aug23In2017.tomorrow()
    assertFalse(tachanun(aug24In2017, Service.SHACHRIT))
    assertFalse(tachanun(aug24In2017, Service.MINCHA))
    assertFalse(tachanun(aug24In2017, Service.ARVIT))
  }

  @Test
  fun onPurim() {

    val march12In2017 = HebrewCalendar.getForDate(2017, Calendar.MARCH, 12)
    assertFalse(tachanun(march12In2017, Service.SHACHRIT))
    assertFalse(tachanun(march12In2017, Service.MINCHA))
    assertFalse(tachanun(march12In2017, Service.ARVIT))

    // Shushan Purim
    val march13In2017 = march12In2017.tomorrow()
    assertFalse(tachanun(march13In2017, Service.SHACHRIT))
    assertFalse(tachanun(march13In2017, Service.MINCHA))
    assertFalse(tachanun(march13In2017, Service.ARVIT))

    // Feb 27, 2018 is erev Ta'anit Esther, with Purim on March 1, and Shushan Purim on the 2nd.
    val feb27In2018 = HebrewCalendar.getForDate(2018, Calendar.FEBRUARY, 27)
    assertTrue(tachanun(feb27In2018, Service.SHACHRIT))
    assertTrue(tachanun(feb27In2018, Service.MINCHA))
    assertFalse(tachanun(feb27In2018, Service.ARVIT))

    val feb28In2018 = feb27In2018.tomorrow()
    assertTrue(tachanun(feb28In2018, Service.SHACHRIT))
    assertFalse(tachanun(feb28In2018, Service.MINCHA))
    assertFalse(tachanun(feb28In2018, Service.ARVIT))

    val mar1In2018 = feb28In2018.tomorrow()
    assertFalse(tachanun(mar1In2018, Service.SHACHRIT))
    assertFalse(tachanun(mar1In2018, Service.MINCHA))
    assertFalse(tachanun(mar1In2018, Service.ARVIT))

    val mar2In2018 = mar1In2018.tomorrow()
    assertFalse(tachanun(mar2In2018, Service.SHACHRIT))
    assertFalse(tachanun(mar2In2018, Service.MINCHA))
    assertFalse(tachanun(mar2In2018, Service.ARVIT))

    // Check the 14th & 15th of Adar I in a leap year.
    //  Feb 18 is Erev Purim Katan.
    val feb18In2019 = HebrewCalendar.getForDate(2019, Calendar.FEBRUARY, 18)
    assertTrue(tachanun(feb18In2019, Service.SHACHRIT))
    assertFalse(tachanun(feb18In2019, Service.MINCHA))
    assertFalse(tachanun(feb18In2019, Service.ARVIT))

    val feb19In2019 = feb18In2019.tomorrow()
    assertFalse(tachanun(feb19In2019, Service.SHACHRIT))
    assertFalse(tachanun(feb19In2019, Service.MINCHA))
    assertFalse(tachanun(feb19In2019, Service.ARVIT))

    val feb20In2019 = feb18In2019.tomorrow()
    assertFalse(tachanun(feb20In2019, Service.SHACHRIT))
    assertFalse(tachanun(feb20In2019, Service.MINCHA))
    assertFalse(tachanun(feb20In2019, Service.ARVIT))
  }

  @Test
  fun allOfNissan() {

    var date = HebrewCalendar.getForJewishDate(5777, HebrewMonth.ADAR, 29)
    assertTrue(tachanun(date, Service.SHACHRIT))
    assertFalse(tachanun(date, Service.MINCHA))
    assertFalse(tachanun(date, Service.ARVIT))

    while (date.hebrewDayOfMonth < 30) {
      date = date.tomorrow()
      assertFalse(tachanun(date, Service.SHACHRIT), date.toString())
      assertFalse(tachanun(date, Service.MINCHA), date.toString())
      assertFalse(tachanun(date, Service.ARVIT), date.toString())
    }
  }

  @Test
  fun yomHaZikaron_yomHaAtzmaut() {

    val apr30In2017 = HebrewCalendar.getForDate(2017, Calendar.APRIL, 30)
    assertTrue(tachanun(apr30In2017, Service.SHACHRIT))
    assertFalse(tachanun(apr30In2017, Service.MINCHA))
    assertFalse(tachanun(apr30In2017, Service.ARVIT))

    val may1In2017 = apr30In2017.tomorrow()
    assertFalse(tachanun(may1In2017, Service.SHACHRIT))
    assertFalse(tachanun(may1In2017, Service.MINCHA))
    assertFalse(tachanun(may1In2017, Service.ARVIT))

    val may2In2017 = may1In2017.tomorrow()
    assertFalse(tachanun(may2In2017, Service.SHACHRIT))
    assertFalse(tachanun(may2In2017, Service.MINCHA))
    assertFalse(tachanun(may2In2017, Service.ARVIT))
  }

  @Test
  fun pesachSheni() {

    val may9In2017 = HebrewCalendar.getForDate(2017, Calendar.MAY, 9)
    assertTrue(tachanun(may9In2017, Service.SHACHRIT))
    assertFalse(tachanun(may9In2017, Service.MINCHA))
    assertFalse(tachanun(may9In2017, Service.ARVIT))

    val may10In2017 = may9In2017.tomorrow()
    assertFalse(tachanun(may10In2017, Service.SHACHRIT))
    assertFalse(tachanun(may10In2017, Service.MINCHA))
    assertFalse(tachanun(may10In2017, Service.ARVIT))
  }

  @Test
  fun lagLaOmer() {

    val may14In2017 = HebrewCalendar.getForDate(2017, Calendar.MAY, 14)
    assertFalse(tachanun(may14In2017, Service.SHACHRIT))
    assertFalse(tachanun(may14In2017, Service.MINCHA))
    assertFalse(tachanun(may14In2017, Service.ARVIT))
  }

  @Test
  fun yomYerushalyim() {

    val may23In2017 = HebrewCalendar.getForDate(2017, Calendar.MAY, 23)
    assertTrue(tachanun(may23In2017, Service.SHACHRIT))
    assertFalse(tachanun(may23In2017, Service.MINCHA))
    assertFalse(tachanun(may23In2017, Service.ARVIT))

    val may24In2017 = may23In2017.tomorrow()
    assertFalse(tachanun(may24In2017, Service.SHACHRIT))
    assertFalse(tachanun(may24In2017, Service.MINCHA))
    assertFalse(tachanun(may24In2017, Service.ARVIT))
  }

  @Test
  fun first12DaysOfSivan() {

    var date = HebrewCalendar.getForJewishDate(5777, HebrewMonth.IYAR, 29)
    assertTrue(tachanun(date, Service.SHACHRIT))
    assertFalse(tachanun(date, Service.MINCHA))
    assertFalse(tachanun(date, Service.ARVIT))

    do {
      date = date.tomorrow()
      assertFalse(tachanun(date, Service.SHACHRIT), date.toString())
      assertFalse(tachanun(date, Service.MINCHA), date.toString())
      assertFalse(tachanun(date, Service.ARVIT), date.toString())
    } while (date.hebrewDayOfMonth < 12)

    date = date.tomorrow()
    assertTrue(tachanun(date, Service.SHACHRIT))
    assertTrue(tachanun(date, Service.MINCHA))
    assertFalse(tachanun(date, Service.ARVIT))
  }

  @Test
  fun onShavuot() {

    val may30In2017 = HebrewCalendar.getForDate(2017, Calendar.MAY, 30)
    assertFalse(tachanun(may30In2017, Service.SHACHRIT))
    assertFalse(tachanun(may30In2017, Service.MINCHA))
    assertFalse(tachanun(may30In2017, Service.ARVIT))

    val may31In2017 = may30In2017.tomorrow()
    assertFalse(tachanun(may31In2017, Service.SHACHRIT))
    assertFalse(tachanun(may31In2017, Service.MINCHA))
    assertFalse(tachanun(may31In2017, Service.ARVIT))

    val june1In2017 = may31In2017.tomorrow()
    assertFalse(tachanun(june1In2017, Service.SHACHRIT))
    assertFalse(tachanun(june1In2017, Service.MINCHA))
    assertFalse(tachanun(june1In2017, Service.ARVIT))
  }

  @Test
  fun tishaBAv() {

    val jul31In2017 = HebrewCalendar.getForDate(2017, Calendar.JULY, 31)
    assertTrue(tachanun(jul31In2017, Service.SHACHRIT))
    assertFalse(tachanun(jul31In2017, Service.MINCHA))
    assertFalse(tachanun(jul31In2017, Service.ARVIT))

    val aug1In2017 = jul31In2017.tomorrow()
    assertFalse(tachanun(aug1In2017, Service.SHACHRIT))
    assertFalse(tachanun(aug1In2017, Service.MINCHA))
    assertFalse(tachanun(aug1In2017, Service.ARVIT))
  }

  @Test
  fun tuBAv() {

    val aug6In2017 = HebrewCalendar.getForDate(2017, Calendar.AUGUST, 6)
    assertTrue(tachanun(aug6In2017, Service.SHACHRIT))
    assertFalse(tachanun(aug6In2017, Service.MINCHA))
    assertFalse(tachanun(aug6In2017, Service.ARVIT))

    val aug7In2017 = aug6In2017.tomorrow()
    assertFalse(tachanun(aug7In2017, Service.SHACHRIT))
    assertFalse(tachanun(aug7In2017, Service.MINCHA))
    assertFalse(tachanun(aug7In2017, Service.ARVIT))
  }

  @Test
  fun onRoshHashana() {

    // The 28th of Elul...still have tachanun
    val sept19In2017 = HebrewCalendar.getForDate(2017, Calendar.SEPTEMBER, 19)
    assertTrue(tachanun(sept19In2017, Service.SHACHRIT))
    assertTrue(tachanun(sept19In2017, Service.MINCHA))
    assertFalse(tachanun(sept19In2017, Service.ARVIT))

    // The 29th, however, we don't...
    val sept20In2017 = sept19In2017.tomorrow()
    assertFalse(tachanun(sept20In2017, Service.SHACHRIT))
    assertFalse(tachanun(sept20In2017, Service.MINCHA))
    assertFalse(tachanun(sept20In2017, Service.ARVIT))

    // ..of course not on Rosh Hashana...
    val sept21In2017 = sept20In2017.tomorrow()
    assertFalse(tachanun(sept21In2017, Service.SHACHRIT))
    assertFalse(tachanun(sept21In2017, Service.MINCHA))
    assertFalse(tachanun(sept21In2017, Service.ARVIT))

    val sept22In2017 = sept21In2017.tomorrow()
    assertFalse(tachanun(sept22In2017, Service.SHACHRIT))
    assertFalse(tachanun(sept22In2017, Service.MINCHA))
    assertFalse(tachanun(sept22In2017, Service.ARVIT))
  }

  @Test
  fun onYomKippur() {

    val sept17In2018 = HebrewCalendar.getForDate(2018, Calendar.SEPTEMBER, 17)
    assertTrue(tachanun(sept17In2018, Service.SHACHRIT))
    assertTrue(tachanun(sept17In2018, Service.MINCHA))
    assertFalse(tachanun(sept17In2018, Service.ARVIT))

    // Erev Yom Kippur -- no tachanun
    val sept18In2018 = sept17In2018.tomorrow()
    assertFalse(tachanun(sept18In2018, Service.SHACHRIT))
    assertFalse(tachanun(sept18In2018, Service.MINCHA))
    assertFalse(tachanun(sept18In2018, Service.ARVIT))

    // And not on Kippur!
    val sept19In2018 = sept18In2018.tomorrow()
    assertFalse(tachanun(sept19In2018, Service.SHACHRIT))
    assertFalse(tachanun(sept19In2018, Service.MINCHA))
    assertFalse(tachanun(sept19In2018, Service.ARVIT))
  }

  @Test
  fun theRestOfTishri() {

    var date = HebrewCalendar.getForDate(2018, Calendar.SEPTEMBER, 19)
    while (date.hebrewMonth == HebrewMonth.TISHREI) {

      assertFalse(tachanun(date, Service.SHACHRIT))
      assertFalse(tachanun(date, Service.MINCHA))
      assertFalse(tachanun(date, Service.ARVIT))

      date = date.tomorrow()
    }
  }
}
