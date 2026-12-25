/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanlib.zman

import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.location.ZmanimLocation
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * The app turns elevation on or off on the main thread while the alarm path and the main screen
 * compute zmanim on other threads.
 */
class UT_ZmanimFactoryThreads {

  @AfterEach
  fun restoreDefaultElevationSettingAndForgetTheFactories() {
    ZmanimFactory.useElevation(false)
    ZmanimFactory.forget()
  }

  @Test
  fun switchingElevationWhileZmanimAreComputedElsewhereDoesNotFail() {
    val failure = AtomicReference<Throwable>()
    val start = CountDownLatch(1)

    val computing = thread {
      start.await()
      runCatching {
        for (day in 0 until DAYS) {
          ZmanimFactory.get(placeFor(day), dateFor(day), Zmanim.Type.Shkia).getDefault()
        }
      }
        .onFailure { failure.compareAndSet(null, it) }
    }
    val switching = thread {
      start.await()
      runCatching {
        var on = false
        while (computing.isAlive && failure.get() == null) {
          on = !on
          ZmanimFactory.useElevation(on)
        }
      }
        .onFailure { failure.compareAndSet(null, it) }
    }

    start.countDown()
    computing.join()
    switching.join()

    assertNull(failure.get())
  }

  private companion object {
    const val DAYS = 2_000

    // A new place for each computation, so that each one adds a factory while the switch walks
    //  over them.
    fun placeFor(day: Int): ZmanimLocation =
      ZmanimLocation.Builder()
        .locationName("Test $day")
        .atLatitude(40.0 + day / 10_000.0)
        .atLongitude(-74.0)
        .atElevation(100.0)
        .inTimeZone(TimeZone.getTimeZone("America/New_York"))
        .build()

    fun dateFor(day: Int) = HebrewCalendar.getForDate(2026, Calendar.JANUARY, 1 + day % 28)
  }
}
