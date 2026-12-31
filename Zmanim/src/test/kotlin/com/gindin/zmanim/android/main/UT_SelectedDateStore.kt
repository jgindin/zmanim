/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanim.android.main.MainScreenFixtures.september
import com.gindin.zmanim.android.main.MainScreenFixtures.september12
import com.gindin.zmanim.android.main.MainScreenFixtures.september7
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class UT_SelectedDateStore {

  // 10 PM on September 7 in New York, which is already September 8 in UTC: the store must take
  //  the date in the clock's zone.
  private val clock =
    Clock.fixed(Instant.parse("2026-09-08T02:00:00Z"), ZoneId.of("America/New_York"))

  private val store = SelectedDateStore { clock }

  @Test
  fun startsAtTheClocksDate() {
    assertEquals(september7, store.date.value)
  }

  @Test
  fun nextAndPreviousMoveByOneDay() {
    store.next()
    assertEquals(september(8), store.date.value)

    store.next()
    assertEquals(september(9), store.date.value)

    store.previous()
    store.previous()
    store.previous()
    assertEquals(september(6), store.date.value)
  }

  @Test
  fun selectShowsTheChosenDay() {
    store.select(september12)
    assertEquals(september12, store.date.value)
  }

  @Test
  fun startsAtTheDateInTheZoneTheDeviceIsIn() {
    // In New York it is still September 7; in Jerusalem the same instant is already September 8.
    val store = SelectedDateStore {
      Clock.fixed(Instant.parse("2026-09-08T02:00:00Z"), ZoneId.of("Asia/Jerusalem"))
    }

    assertEquals(september(8), store.date.value)
  }

  @Test
  fun anUnpickedDayFollowsTodayPastMidnight() {
    var now = Instant.parse("2026-09-08T02:00:00Z")
    val store = SelectedDateStore { Clock.fixed(now, ZoneId.of("America/New_York")) }

    now = now.plus(Duration.ofHours(4))
    store.followToday()

    assertEquals(september(8), store.date.value)
  }

  @Test
  fun aPickedDayStaysWhenTodayMoves() {
    var now = Instant.parse("2026-09-08T02:00:00Z")
    val picks =
      listOf<SelectedDateStore.() -> Unit>({ select(september12) }, { next() }, { previous() })
    val expected = listOf(september12, september(8), september(6))

    picks.zip(expected).forEach { (pick, day) ->
      val store = SelectedDateStore { Clock.fixed(now, ZoneId.of("America/New_York")) }
      store.pick()
      now = now.plus(Duration.ofDays(2))
      store.followToday()
      assertEquals(day, store.date.value)
      now = Instant.parse("2026-09-08T02:00:00Z")
    }
  }
}
