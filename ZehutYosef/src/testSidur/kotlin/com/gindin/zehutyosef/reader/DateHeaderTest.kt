/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.gindin.prayerengine.model.Service
import com.gindin.zehutyosef.day.DaySource
import com.gindin.zehutyosef.day.LiturgicalDay
import com.gindin.zmanlib.calendar.HebrewCalendar
import java.time.LocalDate
import java.util.Calendar
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Choosing a date through the top bar's date, and returning to today in the calendar. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class DateHeaderTest {
  @get:Rule val compose = createComposeRule()

  private val context: Context = ApplicationProvider.getApplicationContext()
  private val savedZone = TimeZone.getDefault()
  private val chosen = mutableListOf<LocalDate?>()

  // A zone west of UTC, where a picked day's midnight UTC is the evening before.
  @Before fun deviceIsWestOfUtc() = TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))

  @After fun restoreZone() = TimeZone.setDefault(savedZone)

  private fun show(chosenDate: LocalDate?) {
    val day =
      LiturgicalDay(
        HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 8),
        Service.MINCHA,
        DaySource.CHOSEN_DATE,
      )
    compose.setContent {
      ReaderTheme(ThemeChoice.LIGHT) { TopBarDate(day, chosenDate, { chosen += it }) }
    }
  }

  private fun pickDay15() {
    compose.waitForIdle()
    compose.onNode(hasText("December 15, 2026", substring = true)).performClick()
  }

  @Test
  fun pickingADateChoosesThatCivilDate() {
    show(LocalDate.of(2026, 12, 8))
    compose.onNodeWithTag(DATE_HEADER_TAG).performClick()
    pickDay15()
    compose.onNodeWithText(context.getString(android.R.string.ok)).performClick()
    compose.waitForIdle()

    assertEquals(listOf<LocalDate?>(LocalDate.of(2026, 12, 15)), chosen)
  }

  @Test
  fun cancelChoosesNothing() {
    show(LocalDate.of(2026, 12, 8))
    compose.onNodeWithTag(DATE_HEADER_TAG).performClick()
    pickDay15()
    compose.onNodeWithText(context.getString(android.R.string.cancel)).performClick()
    compose.waitForIdle()

    assertEquals(emptyList<LocalDate?>(), chosen)
  }

  private val today
    get() = context.getString(com.gindin.zehutyosef.R.string.reader_today)

  @Test
  fun todayInTheCalendarClearsTheChosenDate() {
    show(LocalDate.of(2026, 12, 8))
    compose.onNodeWithTag(DATE_HEADER_TAG).performClick()
    compose.onNodeWithText(today).performClick()
    compose.waitForIdle()

    assertEquals(listOf<LocalDate?>(null), chosen)
  }

  @Test
  fun noTodayButtonOutsideTheCalendar() {
    show(LocalDate.of(2026, 12, 8))
    compose.onNodeWithText(today).assertDoesNotExist()
  }

  @Test
  fun theCalendarOffersTodayOnlyForAChosenDate() {
    show(null)
    compose.onNodeWithTag(DATE_HEADER_TAG).performClick()
    compose.waitForIdle()
    compose.onNodeWithText(today).assertDoesNotExist()
  }
}
