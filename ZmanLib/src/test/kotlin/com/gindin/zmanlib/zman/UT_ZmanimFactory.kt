/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanlib.zman

import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.location.ZmanimLocation
import java.util.Calendar
import java.util.TimeZone
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class UT_ZmanimFactory {

  @AfterEach fun forgetTheFactories() = ZmanimFactory.forget()

  @Test
  fun forgetDropsTheFactoriesSoThatTheNextAskMakesTheZmanimAgain() {
    val place =
      ZmanimLocation.Builder()
        .locationName("Test")
        .atLatitude(40.0)
        .atLongitude(-74.0)
        .inTimeZone(TimeZone.getTimeZone("America/New_York"))
        .build()
    val date = HebrewCalendar.getForDate(2026, Calendar.JANUARY, 1)
    val first = ZmanimFactory.get(place, date, Zmanim.Type.Shkia)
    assertSame(first, ZmanimFactory.get(place, date, Zmanim.Type.Shkia))

    ZmanimFactory.forget()

    assertNotSame(first, ZmanimFactory.get(place, date, Zmanim.Type.Shkia))
  }
}
