/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine.rules

import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.model.dependsOnService
import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.calendar.HebrewMonth
import java.util.Calendar

private const val LAST_DAY_OF_TEN_DAYS = 10
private const val FIRST_DAY_OF_SUMMER = 16
private const val LAST_ELUL_DAY = 29
private const val PESACH_DAY = 15
private const val SHMINI_ATZERET_DAY = 22
private const val DEC_END_OF_SUMMER = 4
private const val DEC_END_OF_SUMMER_BEFORE_LEAP_YEAR = 5
private const val FIRST_OMER_DAY = 16
private const val LAST_OMER_DAY = 5

/**
 * Answers the day rules for [date] and [service] from `:ZmanLib`'s Hebrew calendar, for the
 * reader's [custom] where a rule depends on it. With no [service], for a prayer said at any time of
 * day, a rule that depends on the service ([Rule.dependsOnService]) cannot be answered.
 */
public class ZmanLibRules(
  private val date: HebrewDate,
  private val service: Service?,
  private val custom: Custom,
) : RuleEvaluator {
  private val details = date.getDetails()

  override fun holds(rule: Rule): Boolean {
    require(service != null || !rule.dependsOnService) { "$rule depends on the service" }
    return answer(rule)
  }

  private fun answer(rule: Rule): Boolean =
    when (rule) {
      Rule.TACHANUN -> tachanun()
      Rule.BAREKHENU_SUMMER -> barekhenu()
      Rule.MORID_HATAL -> moridHaTal()
      Rule.TEN_DAYS_OF_REPENTANCE -> tenDaysOfRepentance()
      Rule.ROSH_CHODESH -> details.isRoshChodesh()
      Rule.HANUKKAH -> details.isChanukah()
      Rule.PURIM -> details.isPurim()
      Rule.PUBLIC_FAST -> details.isTaanit()
      Rule.EREV_SHABBAT -> date.dayOfWeek == Calendar.FRIDAY
      Rule.BAREKHI_NAFSHI -> barekhiNafshi()
      Rule.OMER -> omer()
      Rule.SHABBAT,
      Rule.YOM_TOV,
      Rule.CHOL_HAMOED,
      Rule.PESACH,
      Rule.SHAVUOT,
      Rule.SUKKOT,
      Rule.SHEMINI_ATZERET,
      Rule.ROSH_HASHANA -> festival(rule)
    }

  // Hoshana Rabba is a day of Hol HaMoed in the prayers, though the calendar names it an erev.
  private fun festival(rule: Rule): Boolean =
    when (rule) {
      Rule.SHABBAT -> details.isShabbat()
      Rule.YOM_TOV -> details.isYomTov()
      Rule.CHOL_HAMOED -> details.isCholHaMoed() || details.isSukkot() && !details.isYomTov()
      Rule.PESACH -> details.isPesach()
      Rule.SHAVUOT -> details.isShavuot()
      Rule.SUKKOT -> details.isSukkot()
      Rule.SHEMINI_ATZERET -> details.isShminiAtzeret() || details.isSimchatTorah()
      Rule.ROSH_HASHANA -> details.isRoshHashana()
      else -> error("Not a festival rule: $rule")
    }

  // The second night of a two-day Rosh Chodesh is the one whose day before is Rosh Chodesh too.
  private fun barekhiNafshi(): Boolean =
    details.isRoshChodesh() &&
      (custom == Custom.RHODESLI || !date.yesterday().getDetails().isRoshChodesh())

  private fun omer(): Boolean =
    when (date.hebrewMonth) {
      HebrewMonth.NISSAN -> date.hebrewDayOfMonth >= FIRST_OMER_DAY
      HebrewMonth.IYAR -> true
      HebrewMonth.SIVAN -> date.hebrewDayOfMonth <= LAST_OMER_DAY
      else -> false
    }

  // Barekhenu runs from 16 Nissan through 4 December (5 December when the next civil year is a leap
  //  year); Arvit stops the evening before the last day.
  private fun barekhenu(): Boolean {
    val nextYear = HebrewCalendar.getForDate(date.gregorianYear + 1, Calendar.JANUARY, 1)
    val endOfSummer =
      HebrewCalendar.getForDate(
        date.gregorianYear,
        Calendar.DECEMBER,
        if (nextYear.isGregorianLeapYear()) DEC_END_OF_SUMMER_BEFORE_LEAP_YEAR
        else DEC_END_OF_SUMMER,
      )
    var startOfSummer =
      HebrewCalendar.getForJewishDate(date.hebrewYear, HebrewMonth.NISSAN, FIRST_DAY_OF_SUMMER)

    // In the new Hebrew year but the old civil year, the summer started in the previous Hebrew
    // year.
    if (startOfSummer.gregorianYear != date.gregorianYear) {
      startOfSummer =
        HebrewCalendar.getForJewishDate(
          date.hebrewYear - 1,
          HebrewMonth.NISSAN,
          FIRST_DAY_OF_SUMMER,
        )
    }

    if (date < startOfSummer) return false
    return if (service == Service.ARVIT) date < endOfSummer else date <= endOfSummer
  }

  // Morid HaTal runs from the first day of Pesach to Shmini Atzeret. The edge days depend on the
  //  service: on 15 Nissan Shachrit omits it while Mincha and Arvit say it, and on 22 Tishrei only
  //  Shachrit says it.
  private fun moridHaTal(): Boolean {
    var endOfYear =
      HebrewCalendar.getForJewishDate(date.hebrewYear, HebrewMonth.ELUL, LAST_ELUL_DAY)

    // In the new Hebrew year but the old civil year, the last Elul is the previous Hebrew year's.
    if (endOfYear.gregorianYear != date.gregorianYear) {
      endOfYear =
        HebrewCalendar.getForJewishDate(date.hebrewYear - 1, HebrewMonth.ELUL, LAST_ELUL_DAY)
    }

    val firstDayOfPesach: HebrewDate
    val shminiAtzeret: HebrewDate
    if (date <= endOfYear) {
      firstDayOfPesach =
        HebrewCalendar.getForJewishDate(date.hebrewYear, HebrewMonth.NISSAN, PESACH_DAY)
      shminiAtzeret =
        HebrewCalendar.getForJewishDate(
          date.hebrewYear + 1,
          HebrewMonth.TISHREI,
          SHMINI_ATZERET_DAY,
        )
    } else {
      firstDayOfPesach =
        HebrewCalendar.getForJewishDate(date.hebrewYear - 1, HebrewMonth.NISSAN, PESACH_DAY)
      shminiAtzeret =
        HebrewCalendar.getForJewishDate(date.hebrewYear, HebrewMonth.TISHREI, SHMINI_ATZERET_DAY)
    }

    return when {
      date > firstDayOfPesach && date < shminiAtzeret -> true
      date.compareTo(firstDayOfPesach) == 0 -> service != Service.SHACHRIT
      date.compareTo(shminiAtzeret) == 0 -> service == Service.SHACHRIT
      else -> false
    }
  }

  // See page 43 of Zehut Yosef. Never at night.
  private fun tachanun(): Boolean =
    service != Service.ARVIT &&
      details.sayTachanun() &&
      (service != Service.MINCHA || !skipsMinchaBeforeNoTachanunDay())

  // Mincha skips it before a day without it, except that the day before the erev of Rosh Hashana
  //  or Yom Kippur still has it.
  private fun skipsMinchaBeforeNoTachanunDay(): Boolean {
    val tomorrowDate = date.tomorrow()
    if (tomorrowDate.getDetails().sayTachanun()) return false
    val dayAfterTomorrow = tomorrowDate.tomorrow().getDetails()
    return !(dayAfterTomorrow.isRoshHashana() || dayAfterTomorrow.isYomKippur())
  }

  private fun tenDaysOfRepentance(): Boolean =
    date.hebrewMonth == HebrewMonth.TISHREI && date.hebrewDayOfMonth in 1..LAST_DAY_OF_TEN_DAYS
}
