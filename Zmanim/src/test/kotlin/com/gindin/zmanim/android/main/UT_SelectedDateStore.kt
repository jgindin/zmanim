/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanim.android.main.MainScreenFixtures.september
import com.gindin.zmanim.android.main.MainScreenFixtures.september12
import com.gindin.zmanim.android.main.MainScreenFixtures.september7
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class UT_SelectedDateStore {

  // 10 PM on September 7 in New York, which is already September 8 in UTC: the store must take
  //  the date in the clock's zone.
  private val clock =
    Clock.fixed(Instant.parse("2026-09-08T02:00:00Z"), ZoneId.of("America/New_York"))

  private val store = SelectedDateStore(clock)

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
  fun todayReturnsToTheClocksDate() {
    store.select(september12)
    store.today()
    assertEquals(september7, store.date.value)
  }
}
