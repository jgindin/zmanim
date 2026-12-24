/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

/**
 * What the main screen shows.
 *
 * @property header the day and the place.
 * @property items the day's entries, for the same day as [header]; empty with no place.
 * @property locating whether a request for the location waits for its answer.
 */
data class MainScreenState(val header: DayHeader, val items: List<DayItem>, val locating: Boolean)
