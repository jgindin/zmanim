/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Service
import com.gindin.zehutyosef.day.DaySource
import com.gindin.zehutyosef.day.LiturgicalDay
import com.gindin.zmanlib.calendar.HebrewCalendar
import java.util.Calendar

/**
 * A weekday (Tuesday 8 December 2026, the fourth day of Chanukah) for tests that show the reader on
 * any day.
 */
internal val SAMPLE_DAY =
  LiturgicalDay(
    HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8),
    Service.MINCHA,
    DaySource.CHOSEN_DATE,
  )
