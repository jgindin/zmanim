/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.day

import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.rules.ZmanLibRules
import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.location.ZmanimLocation
import com.gindin.zmanlib.zman.Zmanim
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Calendar
import java.util.TimeZone
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The day for each service, at an invented point in New York. On Friday 2026-12-11 there, sunset is
 * 16:34 and nightfall 17:19 (the zmanim library's defaults).
 */
class UT_DayProvider {
  private val newYork = ZoneId.of("America/New_York")
  private val utc = ZoneId.of("UTC")

  private val place =
    ZmanimLocation.Builder()
      .atLatitude(40.0)
      .atLongitude(-75.0)
      .atElevation(0.0)
      .inTimeZone(TimeZone.getTimeZone(newYork))
      .build()

  private val friday = HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 11)
  private val shabbat = HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 12)

  /** A clock that reads [hour]:[minute] on [day] December 2026 in [zone]. */
  private fun clockAt(day: Int, hour: Int, minute: Int, zone: ZoneId = newYork): Clock =
    Clock.fixed(ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant(), zone)

  private fun provider(clock: Clock, location: suspend () -> ZmanimLocation? = { place }) =
    DayProvider(clock, location)

  @Test
  fun minchaAfterSunsetBeforeTzeitOnFriday() = runTest {
    val day = provider(clockAt(11, 16, 50)).dayFor(Service.MINCHA)

    assertEquals(friday, day.date)
    assertEquals(DaySource.LOCATION, day.source)
    assertTrue(ZmanLibRules(day.date, Service.MINCHA, Custom.RHODESLI).holds(Rule.EREV_SHABBAT))
  }

  @Test
  fun arvitAfterSunsetOnFriday() = runTest {
    val day = provider(clockAt(11, 16, 50)).dayFor(Service.ARVIT)

    assertEquals(shabbat, day.date)
    assertEquals(DaySource.LOCATION, day.source)
  }

  @Test
  fun arvitBeforeSunsetOnFriday() = runTest {
    assertEquals(friday, provider(clockAt(11, 16, 0)).dayFor(Service.ARVIT).date)
  }

  @Test
  fun minchaAfterTzeit() = runTest {
    assertEquals(shabbat, provider(clockAt(11, 17, 30)).dayFor(Service.MINCHA).date)
  }

  @Test
  fun shacharitIsTheCivilDaysEvenAfterDark() = runTest {
    assertEquals(friday, provider(clockAt(11, 22, 0)).dayFor(Service.SHACHRIT).date)
  }

  @Test
  fun noLocationBefore19() = runTest {
    val provider = provider(clockAt(11, 18, 59)) { null }

    for (service in listOf(Service.MINCHA, Service.ARVIT)) {
      val day = provider.dayFor(service)
      assertEquals(friday, day.date)
      assertEquals(DaySource.FALLBACK_HOUR, day.source)
    }
  }

  @Test
  fun noLocationAfter19() = runTest {
    val provider = provider(clockAt(11, 19, 0)) { null }

    for (service in listOf(Service.MINCHA, Service.ARVIT)) {
      val day = provider.dayFor(service)
      assertEquals(shabbat, day.date)
      assertEquals(DaySource.FALLBACK_HOUR, day.source)
    }
  }

  @Test
  fun locationTimeZoneWins() = runTest {
    // 16:50 in New York is 21:50 on a device in UTC, which the 19:00 fallback would call night.
    assertEquals(friday, provider(clockAt(11, 21, 50, utc)).dayFor(Service.MINCHA).date)
    // Friday 22:00 in New York is already Saturday 03:00 on the device.
    assertEquals(friday, provider(clockAt(12, 3, 0, utc)).dayFor(Service.SHACHRIT).date)
  }

  @Test
  fun chosenDateArvit() = runTest {
    // Tuesday 2026-12-08, with the clock somewhere else entirely.
    val day = provider(clockAt(11, 12, 0)).dayFor(Service.ARVIT, LocalDate.of(2026, 12, 8))

    assertEquals(HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 9), day.date)
    assertEquals(DaySource.CHOSEN_DATE, day.source)
  }

  @Test
  fun aPrayerWithNoServiceChangesDayAtSunset() = runTest {
    assertEquals(friday, provider(clockAt(11, 16, 0)).dayFor(null).date)
    assertEquals(shabbat, provider(clockAt(11, 16, 50)).dayFor(null).date)
  }

  @Test
  fun aPrayerWithNoServiceOnAChosenDateIsThatDate() = runTest {
    val day = provider(clockAt(11, 12, 0)).dayFor(null, LocalDate.of(2026, 12, 8))

    assertEquals(HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8), day.date)
  }

  @Test
  fun chosenDateMinchaIsThatDate() = runTest {
    val day = provider(clockAt(11, 12, 0)).dayFor(Service.MINCHA, LocalDate.of(2026, 12, 8))

    assertEquals(HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8), day.date)
    assertEquals(DaySource.CHOSEN_DATE, day.source)
  }

  @Test
  fun locationTimesOut() = runTest {
    // After nightfall by the location, before 19:00 by the clock: only the fallback says Friday.
    val day = provider(clockAt(11, 17, 30)) { awaitCancellation() }.dayFor(Service.MINCHA)

    assertEquals(friday, day.date)
    assertEquals(DaySource.FALLBACK_HOUR, day.source)
  }

  @Test
  fun noSunsetFallsBackToTheHour() = runTest {
    // At 89 degrees north in midsummer the sun does not set, so there is no boundary to compare.
    val arctic =
      ZmanimLocation.Builder()
        .atLatitude(89.0)
        .atLongitude(0.0)
        .atElevation(0.0)
        .inTimeZone(TimeZone.getTimeZone(utc))
        .build()
    val midsummer = HebrewCalendar.getForDate(2026, Calendar.JUNE, 21)

    for (service in listOf(Service.MINCHA, Service.ARVIT)) {
      val evening = provider(clockAtJune(20, 0), arctic).dayFor(service)
      assertEquals(midsummer.tomorrow(), evening.date)
      assertEquals(DaySource.FALLBACK_HOUR, evening.source)

      val noon = provider(clockAtJune(12, 0), arctic).dayFor(service)
      assertEquals(midsummer, noon.date)
      assertEquals(DaySource.FALLBACK_HOUR, noon.source)
    }
  }

  private fun clockAtJune(hour: Int, minute: Int): Clock =
    Clock.fixed(ZonedDateTime.of(2026, 6, 21, hour, minute, 0, 0, utc).toInstant(), utc)

  private fun provider(clock: Clock, place: ZmanimLocation) = DayProvider(clock, { place })

  @Test
  fun locationThatFailsFallsBackToTheHour() = runTest {
    val day =
      provider(clockAt(11, 17, 30)) { throw IllegalStateException("revoked") }
        .dayFor(Service.MINCHA)

    assertEquals(friday, day.date)
    assertEquals(DaySource.FALLBACK_HOUR, day.source)
  }

  @Test
  fun cancellationIsNotSwallowed() = runTest {
    var thrown: Throwable? = null
    try {
      provider(clockAt(11, 17, 30)) { throw CancellationException("cancelled") }
        .dayFor(Service.MINCHA)
    } catch (e: CancellationException) {
      thrown = e
    }

    assertTrue(thrown is CancellationException)
  }

  /** [hour]:[minute] on [day] December 2026 in New York, as an instant. */
  private fun at(day: Int, hour: Int, minute: Int) =
    ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, newYork).toInstant()

  private fun nightfallOn(date: HebrewDate) =
    Instant.ofEpochMilli(
      date
        .getZmanim(place)
        .findType(Zmanim.Type.TzaitHacochavim)!!
        .getDefault()!!
        .getTime()!!
        .timeInMillis
    )

  @Test
  fun minchaChangesAtNightfallAndThenAtMidnight() = runTest {
    val nightfall = nightfallOn(friday)

    assertEquals(nightfall, provider(clockAt(11, 12, 0)).dayFor(Service.MINCHA).changesAt)
    assertEquals(at(12, 0, 0), provider(clockAt(11, 17, 30)).dayFor(Service.MINCHA).changesAt)
  }

  @Test
  fun fallbackChangesAt19AndThenAtMidnight() = runTest {
    assertEquals(
      at(11, 19, 0),
      provider(clockAt(11, 12, 0)) { null }.dayFor(Service.MINCHA).changesAt,
    )
    assertEquals(
      at(12, 0, 0),
      provider(clockAt(11, 19, 0)) { null }.dayFor(Service.MINCHA).changesAt,
    )
  }

  @Test
  fun shacharitChangesAtMidnight() = runTest {
    assertEquals(at(12, 0, 0), provider(clockAt(11, 22, 0)).dayFor(Service.SHACHRIT).changesAt)
  }

  @Test
  fun aChosenDateDoesNotChange() = runTest {
    val day = provider(clockAt(11, 12, 0)).dayFor(Service.MINCHA, LocalDate.of(2026, 12, 8))

    assertNull(day.changesAt)
  }

  // ---- The service for the time of day ----

  /** [opinion]'s time on 11 December at [place], in New York. */
  private fun timeOf(opinion: Opinion): ZonedDateTime {
    val time =
      friday.getZmanim(place).findType(opinion.type)!!.getByName(opinion.name)!!.getTime()!!
    return Instant.ofEpochMilli(time.timeInMillis).atZone(newYork)
  }

  private fun clockNear(opinion: Opinion, minutes: Long): Clock {
    val at = timeOf(opinion).plusMinutes(minutes)
    return Clock.fixed(at.toInstant(), newYork)
  }

  @Test
  fun theServiceNowFollowsDawnMinchaGedolaAndBeinHashmashot() = runTest {
    assertEquals(Service.ARVIT, provider(clockAt(11, 0, 30)).serviceNow())
    assertEquals(Service.ARVIT, provider(clockNear(DayProvider.DAWN, -1)).serviceNow())
    assertEquals(Service.SHACHRIT, provider(clockNear(DayProvider.DAWN, 1)).serviceNow())
    assertEquals(Service.SHACHRIT, provider(clockNear(DayProvider.MINCHA_GEDOLA, -1)).serviceNow())
    assertEquals(Service.MINCHA, provider(clockNear(DayProvider.MINCHA_GEDOLA, 1)).serviceNow())
    assertEquals(Service.MINCHA, provider(clockNear(DayProvider.BEIN_HASHMASHOT, -1)).serviceNow())
    assertEquals(Service.ARVIT, provider(clockNear(DayProvider.BEIN_HASHMASHOT, 1)).serviceNow())
    assertEquals(Service.ARVIT, provider(clockAt(11, 23, 59)).serviceNow())
  }

  @Test
  fun theServicesAreBoundedByTheChosenOpinions() {
    assertEquals(Opinion(Zmanim.Type.Alot, "16.1 deg"), DayProvider.DAWN)
    assertEquals(Opinion(Zmanim.Type.MinchaGedola, "GR'A"), DayProvider.MINCHA_GEDOLA)
    assertEquals(Opinion(Zmanim.Type.BeinHashmashot, "13.5 Minutes"), DayProvider.BEIN_HASHMASHOT)
    // 13.5 minutes before nightfall at 7.083°: 16:57 that day, 23 minutes after the 16:34 sunset.
    assertEquals(
      LocalTime.of(16, 57),
      timeOf(DayProvider.BEIN_HASHMASHOT).toLocalTime().withSecond(0).withNano(0),
    )
  }

  @Test
  fun withNoLocationTheServiceNowChangesAt5NoonAnd19() = runTest {
    assertEquals(Service.ARVIT, provider(clockAt(11, 4, 59)) { null }.serviceNow())
    assertEquals(Service.SHACHRIT, provider(clockAt(11, 5, 0)) { null }.serviceNow())
    assertEquals(Service.SHACHRIT, provider(clockAt(11, 11, 59)) { null }.serviceNow())
    assertEquals(Service.MINCHA, provider(clockAt(11, 12, 0)) { null }.serviceNow())
    assertEquals(Service.MINCHA, provider(clockAt(11, 18, 59)) { null }.serviceNow())
    assertEquals(Service.ARVIT, provider(clockAt(11, 19, 0)) { null }.serviceNow())
  }

  @Test
  fun theServiceNowUsesThePlacesTimeZone() = runTest {
    // 02:00 on the 12th in London is 21:00 on the 11th in New York: evening there, though the
    //  12th has not reached midday in London.
    assertEquals(Service.ARVIT, provider(clockAt(12, 2, 0, utc)).serviceNow())
  }
}
