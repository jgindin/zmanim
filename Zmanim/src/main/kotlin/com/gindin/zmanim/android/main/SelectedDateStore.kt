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

/**
 * The day the main screen shows. It starts at today and moves as the user picks or swipes; until
 * the user does, [followToday] keeps it at today. [clock] is asked when the store is made, with the
 * screen's ViewModel, and on each [followToday] while no day is picked, so that today is the date
 * in the time zone the device is in then.
 */
@Inject
class SelectedDateStore(private val clock: () -> Clock) {

  private val selected = MutableStateFlow(todayByTheClock())

  // Whether the user chose the day shown, by picking it or by moving to the next or previous day.
  private var picked = false

  val date: StateFlow<HebrewDate> = selected.asStateFlow()

  fun select(date: HebrewDate) {
    picked = true
    selected.value = date
  }

  fun next() {
    picked = true
    selected.update { it.tomorrow() }
  }

  fun previous() {
    picked = true
    selected.update { it.yesterday() }
  }

  /**
   * Moves to today by the clock unless the user chose a day, so a screen left open past midnight or
   * through a change of time zone shows the new today, and a chosen day stays.
   */
  fun followToday() {
    if (!picked) {
      selected.value = todayByTheClock()
    }
  }

  private fun todayByTheClock(): HebrewDate {
    val today = LocalDate.now(clock())
    // The calendar counts months from 0, as java.util.Calendar does.
    return HebrewCalendar.getForDate(today.year, today.monthValue - 1, today.dayOfMonth)
  }
}
