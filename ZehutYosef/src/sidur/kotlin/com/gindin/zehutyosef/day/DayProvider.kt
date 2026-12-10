/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.day

import com.gindin.prayerengine.model.Service
import com.gindin.zmanim.android.location.acquirers.FusedLocationSource
import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.location.ZmanimLocation
import com.gindin.zmanlib.zman.Zmanim
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlinx.coroutines.withTimeoutOrNull

/** Where a [LiturgicalDay] came from. */
enum class DaySource {
  /** The user's sunset (Arvit) or nightfall (Mincha) at their location. */
  LOCATION,

  /** There was no location, or no sunset there, so the day changes at 19:00 local time. */
  FALLBACK_HOUR,

  /** The user chose the civil date. */
  CHOSEN_DATE,
}

/**
 * The Hebrew day whose rules apply to [service], and how it was worked out. [changesAt] is the next
 * moment the answer can change (the service's boundary, the fallback hour or midnight), or null for
 * a chosen date, which does not change.
 */
data class LiturgicalDay(
  val date: HebrewDate,
  val service: Service,
  val source: DaySource,
  val changesAt: Instant? = null,
)

/**
 * Works out which Hebrew day a service belongs to.
 *
 * The Hebrew day starts at sunset, but Mincha still belongs to the day that is ending until
 * nightfall, so the day a service belongs to depends on the service. [clock] says when it is now
 * (and the device's time zone, which is used when there is no location); [location] gives the
 * user's location, or null when there is none. A location that takes longer than [timeout] is
 * treated as none.
 */
class DayProvider(
  private val clock: Clock,
  private val location: suspend () -> ZmanimLocation?,
  private val timeout: Duration = FusedLocationSource.DEFAULT_TIMEOUT,
) {

  /**
   * The day for [service]: the civil date's Hebrew date, or the next one once the service's
   * boundary has passed. A [chosenCivilDate] replaces the clock: it gives that date's Hebrew date,
   * and the next one for Arvit, which is said at the start of the day.
   */
  suspend fun dayFor(service: Service, chosenCivilDate: LocalDate? = null): LiturgicalDay =
    if (chosenCivilDate != null) chosenDay(service, chosenCivilDate) else clockDay(service)

  private fun chosenDay(service: Service, civil: LocalDate): LiturgicalDay {
    val date = hebrewDateOf(civil)
    val shown = if (service == Service.ARVIT) date.tomorrow() else date
    return LiturgicalDay(shown, service, DaySource.CHOSEN_DATE)
  }

  private suspend fun clockDay(service: Service): LiturgicalDay {
    val place = placeOrNull()
    val zone = place?.timeZone?.toZoneId() ?: clock.zone
    val now = ZonedDateTime.ofInstant(clock.instant(), zone)
    val date = hebrewDateOf(now.toLocalDate())
    val midnight = now.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
    if (service == Service.SHACHRIT) return LiturgicalDay(date, service, sourceOf(place), midnight)
    val boundary = place?.let { boundaryOf(service, date, it) }
    val source = if (boundary == null) DaySource.FALLBACK_HOUR else DaySource.LOCATION
    val changes = boundary ?: now.toLocalDate().atTime(FALLBACK_HOUR).atZone(zone).toInstant()
    val after = now.toInstant() >= changes
    return LiturgicalDay(
      if (after) date.tomorrow() else date,
      service,
      source,
      if (after) midnight else changes,
    )
  }

  // Any failure to get the location (a permission revoked mid-request, Play services failing) means
  //  there is none; the reader must still open, on the fallback hour.
  @Suppress("TooGenericExceptionCaught", "SwallowedException")
  private suspend fun placeOrNull(): ZmanimLocation? =
    try {
      withTimeoutOrNull(timeout) { location() }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      null
    }

  private fun sourceOf(place: ZmanimLocation?) =
    if (place == null) DaySource.FALLBACK_HOUR else DaySource.LOCATION

  /**
   * Sunset (Arvit) or nightfall (Mincha) on [date] at [place]; null when the sun does not set or
   * the stars do not come out there that day.
   */
  private fun boundaryOf(service: Service, date: HebrewDate, place: ZmanimLocation): Instant? {
    val type = if (service == Service.ARVIT) Zmanim.Type.Shkia else Zmanim.Type.TzaitHacochavim
    val time = date.getZmanim(place).findType(type)?.getDefault()?.getTime() ?: return null
    return Instant.ofEpochMilli(time.timeInMillis)
  }

  private fun hebrewDateOf(civil: LocalDate): HebrewDate =
    // Calendar months count from zero.
    HebrewCalendar.getForDate(civil.year, civil.monthValue - 1, civil.dayOfMonth)

  companion object {
    /** When the day changes for Arvit and Mincha if there is no location to say. */
    val FALLBACK_HOUR: LocalTime = LocalTime.of(19, 0)
  }
}
