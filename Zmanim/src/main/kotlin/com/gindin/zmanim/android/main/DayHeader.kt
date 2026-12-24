/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

/**
 * The top of the main screen: the day and the place.
 *
 * @property civilDate the Gregorian date, for example "Mon, Sep 7, 2026".
 * @property hebrewDate the Hebrew date, for example "25 Elul 5786".
 * @property dayDescription what the day is (a holiday, a fast), or null on an ordinary day.
 * @property placeName the place's name, or null when there is no place yet.
 * @property placeDetails what the screen shows when the user asks about the place.
 * @property inIsrael whether the place is in Israel.
 */
data class DayHeader(
  val civilDate: String,
  val hebrewDate: String,
  val dayDescription: String?,
  val placeName: String?,
  val placeDetails: String?,
  val inIsrael: Boolean,
)
