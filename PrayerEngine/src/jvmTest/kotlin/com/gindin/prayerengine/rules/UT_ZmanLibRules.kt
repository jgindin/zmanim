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

class UT_ZmanLibRules {
  private fun rules(date: HebrewDate, service: Service) =
    ZmanLibRules(date, service, Custom.RHODESLI)

  @Test
  fun may_30_2015() {
    val rules = rules(HebrewCalendar.getForDate(2015, Calendar.MAY, 30), Service.ARVIT)
    assertTrue(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertTrue(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun sept_16_2015() {
    val rules = rules(HebrewCalendar.getForDate(2015, Calendar.SEPTEMBER, 16), Service.MINCHA)
    assertTrue(rules.holds(Rule.BAREKHENU_SUMMER))
    assertTrue(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertTrue(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertTrue(rules.holds(Rule.PUBLIC_FAST))
    assertTrue(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun sept_11_2015() {
    // Friday in late Elul
    val rules = rules(HebrewCalendar.getForDate(2015, Calendar.SEPTEMBER, 11), Service.MINCHA)
    assertTrue(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertTrue(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertTrue(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun sept_9_2018() {
    // Erev Rosh Hashana
    val rules = rules(HebrewCalendar.getForDate(2018, Calendar.SEPTEMBER, 9), Service.MINCHA)
    assertTrue(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertTrue(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun sept_18_2018() {
    // Erev Yom Kippur
    val rules = rules(HebrewCalendar.getForDate(2018, Calendar.SEPTEMBER, 18), Service.MINCHA)
    assertTrue(rules.holds(Rule.BAREKHENU_SUMMER))
    assertTrue(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertTrue(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun dec_3_2018() {
    // 1st day of Chanukah
    val rules = rules(HebrewCalendar.getForDate(2018, Calendar.DECEMBER, 3), Service.MINCHA)
    assertTrue(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertTrue(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertFalse(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun dec_9_2018() {
    // 8th day of Chanukah and Rosh Chodesh
    val rules = rules(HebrewCalendar.getForDate(2018, Calendar.DECEMBER, 9), Service.MINCHA)
    assertFalse(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertTrue(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertFalse(rules.holds(Rule.MORID_HATAL))
    assertTrue(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun feb_18_2019() {
    // Erev Purim katan
    val rules = rules(HebrewCalendar.getForDate(2019, Calendar.FEBRUARY, 18), Service.MINCHA)
    assertFalse(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertFalse(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun feb_19_2019() {
    // Purim Katan
    val rules = rules(HebrewCalendar.getForDate(2019, Calendar.FEBRUARY, 19), Service.MINCHA)
    assertFalse(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertFalse(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun mar_20_2019() {
    // Erev Purim
    val rules = rules(HebrewCalendar.getForDate(2019, Calendar.MARCH, 20), Service.MINCHA)
    assertFalse(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertFalse(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertTrue(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun oct_25_2016() {
    // Simchat Torah
    val rules = rules(HebrewCalendar.getForDate(2016, Calendar.OCTOBER, 25), Service.MINCHA)
    assertTrue(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertFalse(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun nov_30_2016() {
    // Just some date that's making sure we're in the new Hebrew year before the new secular year.
    //  It happens to be erev Rosh Chodesh, though, so no Tachanun!
    val rules = rules(HebrewCalendar.getForDate(2016, Calendar.NOVEMBER, 30), Service.MINCHA)
    assertTrue(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertFalse(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertFalse(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun dec_14_2016() {
    // Just some date that's making sure we're in the new Hebrew year before the new secular year.
    val rules = rules(HebrewCalendar.getForDate(2016, Calendar.DECEMBER, 14), Service.MINCHA)
    assertFalse(rules.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(rules.holds(Rule.HANUKKAH))
    assertFalse(rules.holds(Rule.EREV_SHABBAT))
    assertFalse(rules.holds(Rule.PURIM))
    assertFalse(rules.holds(Rule.MORID_HATAL))
    assertFalse(rules.holds(Rule.ROSH_CHODESH))
    assertFalse(rules.holds(Rule.PUBLIC_FAST))
    assertTrue(rules.holds(Rule.TACHANUN))
  }

  @Test
  fun aug_19_2016() {
    // Erev Tu B'Av
    var day = rules(HebrewCalendar.getForDate(2016, Calendar.AUGUST, 18), Service.MINCHA)
    assertTrue(day.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(day.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(day.holds(Rule.HANUKKAH))
    assertFalse(day.holds(Rule.EREV_SHABBAT))
    assertFalse(day.holds(Rule.PURIM))
    assertTrue(day.holds(Rule.MORID_HATAL))
    assertFalse(day.holds(Rule.ROSH_CHODESH))
    assertFalse(day.holds(Rule.PUBLIC_FAST))
    assertFalse(day.holds(Rule.TACHANUN))
    // Tu B'Av
    day = rules(HebrewCalendar.getForDate(2016, Calendar.AUGUST, 19), Service.SHACHRIT)
    assertTrue(day.holds(Rule.BAREKHENU_SUMMER))
    assertFalse(day.holds(Rule.TEN_DAYS_OF_REPENTANCE))
    assertFalse(day.holds(Rule.HANUKKAH))
    assertTrue(day.holds(Rule.EREV_SHABBAT))
    assertFalse(day.holds(Rule.PURIM))
    assertTrue(day.holds(Rule.MORID_HATAL))
    assertFalse(day.holds(Rule.ROSH_CHODESH))
    assertFalse(day.holds(Rule.PUBLIC_FAST))
    assertFalse(day.holds(Rule.TACHANUN))
  }

  @Test
  fun tenDays_1Tishrei5779() {
    // 1 Tishrei 5779 is 10 Sep 2018 (Rosh Hashana).
    val first = HebrewCalendar.getForJewishDate(5779, HebrewMonth.TISHREI, 1)
    assertTrue(rules(first, Service.SHACHRIT).holds(Rule.TEN_DAYS_OF_REPENTANCE))
  }

  @Test
  fun tenDays_10Tishrei5779() {
    val tenth = HebrewCalendar.getForJewishDate(5779, HebrewMonth.TISHREI, 10)
    assertTrue(rules(tenth, Service.SHACHRIT).holds(Rule.TEN_DAYS_OF_REPENTANCE))
  }

  @Test
  fun tenDays_11Tishrei5779() {
    val eleventh = HebrewCalendar.getForJewishDate(5779, HebrewMonth.TISHREI, 11)
    assertFalse(rules(eleventh, Service.SHACHRIT).holds(Rule.TEN_DAYS_OF_REPENTANCE))
  }

  @Test
  fun roshChodesh_1Tevet5779() {
    // 1 Tevet 5779 is 9 Dec 2018.
    val date = HebrewCalendar.getForJewishDate(5779, HebrewMonth.TEVET, 1)
    assertTrue(rules(date, Service.SHACHRIT).holds(Rule.ROSH_CHODESH))
  }

  @Test
  fun hanukkah_25Kislev5779() {
    // 25 Kislev 5779 is 3 Dec 2018.
    val date = HebrewCalendar.getForJewishDate(5779, HebrewMonth.KISLEV, 25)
    assertTrue(rules(date, Service.MINCHA).holds(Rule.HANUKKAH))
  }

  @Test
  fun purim_14Adar5778() {
    // 14 Adar 5778 is 1 Mar 2018.
    val date = HebrewCalendar.getForJewishDate(5778, HebrewMonth.ADAR, 14)
    assertTrue(rules(date, Service.SHACHRIT).holds(Rule.PURIM))
  }

  @Test
  fun publicFast_10Tevet5779() {
    // 10 Tevet 5779 is 18 Dec 2018, a Tuesday.
    val fast = HebrewCalendar.getForJewishDate(5779, HebrewMonth.TEVET, 10)
    assertTrue(rules(fast, Service.SHACHRIT).holds(Rule.PUBLIC_FAST))
  }

  @Test
  fun publicFast_11Tevet5779() {
    val after = HebrewCalendar.getForJewishDate(5779, HebrewMonth.TEVET, 11)
    assertFalse(rules(after, Service.SHACHRIT).holds(Rule.PUBLIC_FAST))
  }

  @Test
  fun erevShabbat_friday_dec_14_2018() {
    val friday = HebrewCalendar.getForDate(2018, Calendar.DECEMBER, 14)
    assertTrue(rules(friday, Service.MINCHA).holds(Rule.EREV_SHABBAT))
  }

  @Test
  fun erevShabbat_thursday_dec_13_2018() {
    val thursday = HebrewCalendar.getForDate(2018, Calendar.DECEMBER, 13)
    assertFalse(rules(thursday, Service.MINCHA).holds(Rule.EREV_SHABBAT))
  }

  @Test
  fun moridHaTal_15Nissan_dependsOnService_5778() {
    // 15 Nissan 5778 is 31 Mar 2018: Morid HaTal starts at Mussaf, so Shachrit omits it.
    val pesach = HebrewCalendar.getForJewishDate(5778, HebrewMonth.NISSAN, 15)
    assertFalse(rules(pesach, Service.SHACHRIT).holds(Rule.MORID_HATAL))
    assertTrue(rules(pesach, Service.MINCHA).holds(Rule.MORID_HATAL))
    assertTrue(rules(pesach, Service.ARVIT).holds(Rule.MORID_HATAL))
  }

  @Test
  fun moridHaTal_22Tishrei_dependsOnService_5779() {
    // 22 Tishrei 5779 is 1 Oct 2018: only Shachrit still says it.
    val date = HebrewCalendar.getForJewishDate(5779, HebrewMonth.TISHREI, 22)
    assertTrue(rules(date, Service.SHACHRIT).holds(Rule.MORID_HATAL))
    assertFalse(rules(date, Service.MINCHA).holds(Rule.MORID_HATAL))
  }

  @Test
  fun barekhenu_lastDayOfSummer_dependsOnService_dec_4_2018() {
    // The 4 Dec 2018 boundary: Shachrit and Mincha still say Barekhenu, Arvit does not.
    val date = HebrewCalendar.getForDate(2018, Calendar.DECEMBER, 4)
    assertTrue(rules(date, Service.SHACHRIT).holds(Rule.BAREKHENU_SUMMER))
    assertTrue(rules(date, Service.MINCHA).holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules(date, Service.ARVIT).holds(Rule.BAREKHENU_SUMMER))
  }

  @Test
  fun barekhenu_endOfSummerBeforeCivilLeapYear_dec_5_2019() {
    // 2020 is a leap year, so the last day of Barekhenu in 2019 is 5 Dec, not 4 Dec.
    val dec4 = HebrewCalendar.getForDate(2019, Calendar.DECEMBER, 4)
    val dec5 = HebrewCalendar.getForDate(2019, Calendar.DECEMBER, 5)
    assertTrue(rules(dec4, Service.ARVIT).holds(Rule.BAREKHENU_SUMMER))
    assertFalse(rules(dec5, Service.ARVIT).holds(Rule.BAREKHENU_SUMMER))
    assertTrue(rules(dec5, Service.MINCHA).holds(Rule.BAREKHENU_SUMMER))
    assertTrue(rules(dec5, Service.SHACHRIT).holds(Rule.BAREKHENU_SUMMER))
  }
}
