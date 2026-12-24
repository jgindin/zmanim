/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import com.gindin.zmanim.android.R
import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.calendar.formatters.HebrewDateFormatter
import com.gindin.zmanlib.calendar.formatters.SecularDateFormatter
import com.gindin.zmanlib.location.ZmanimLocation
import me.tatarka.inject.annotations.Inject

/** Turns the selected day and the place shown into the main screen's [DayHeader]. */
@Inject
class DayHeaderBuilder(private val context: Context) {

  private val hebrewDateFormatter = HebrewDateFormatter.getInstance(HebrewDateFormatter.Style.SHORT)

  private val civilDateFormatter =
    SecularDateFormatter.getInstance(SecularDateFormatter.Style.DEFAULT)

  fun build(date: HebrewDate, location: ZmanimLocation?): DayHeader =
    DayHeader(
      civilDate = civilDateFormatter.format(date),
      hebrewDate = hebrewDateFormatter.format(date, location),
      dayDescription = descriptionOf(date, location).ifBlank { null },
      placeName = location?.let(::nameOf),
      placeDetails =
        location?.toString() ?: context.getString(R.string.unable_to_determine_location_error),
      // A place carries no country, so nothing tells whether it is in Israel yet.
      inIsrael = false,
    )

  // After sunset today belongs to tomorrow, so today's description is tomorrow's.
  private fun descriptionOf(date: HebrewDate, location: ZmanimLocation?): String =
    if (date.isToday() && date.isAfterSunset(location)) date.tomorrow().getDescription()
    else date.getDescription()

  private fun nameOf(location: ZmanimLocation): String =
    if (location.isInvalid) context.getString(R.string.unknown_location)
    else location.getLocationName()
}
