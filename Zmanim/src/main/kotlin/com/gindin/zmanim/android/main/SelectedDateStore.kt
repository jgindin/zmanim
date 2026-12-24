/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewDate
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import me.tatarka.inject.annotations.Inject

/** The day the main screen shows, which starts at today and moves as the user picks or swipes. */
@Inject
class SelectedDateStore(private val clock: Clock) {

  private val selected = MutableStateFlow(todayByTheClock())

  val date: StateFlow<HebrewDate> = selected.asStateFlow()

  fun select(date: HebrewDate) {
    selected.value = date
  }

  fun next() {
    selected.update { it.tomorrow() }
  }

  fun previous() {
    selected.update { it.yesterday() }
  }

  fun today() {
    selected.value = todayByTheClock()
  }

  private fun todayByTheClock(): HebrewDate {
    val today = LocalDate.now(clock)
    // The calendar counts months from 0, as java.util.Calendar does.
    return HebrewCalendar.getForDate(today.year, today.monthValue - 1, today.dayOfMonth)
  }
}
