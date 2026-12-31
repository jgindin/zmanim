/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.location.ZmanimLocation

/**
 * What the main screen shows.
 *
 * @property header the day and the place.
 * @property items the day's entries, for the same day as [header]; empty with no place.
 * @property locating whether a request for the location waits for its answer.
 * @property date the day shown, for actions on it such as picking another day.
 * @property location the place shown, which [items] are for, or null when there is none yet.
 */
data class MainScreenState(
  val header: DayHeader,
  val items: List<DayItem>,
  val locating: Boolean,
  val date: HebrewDate,
  val location: ZmanimLocation?,
)
