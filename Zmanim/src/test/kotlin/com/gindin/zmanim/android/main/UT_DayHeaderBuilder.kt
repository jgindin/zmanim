/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.main.MainScreenFixtures.september12
import com.gindin.zmanim.android.main.MainScreenFixtures.september7
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanlib.location.ZmanimLocation
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The header's strings are the ones the main screen's date and location views showed for the same
 * days and places.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_DayHeaderBuilder {

  private val builder = DayHeaderBuilder(ApplicationProvider.getApplicationContext())

  @Test
  fun aFoundPlaceGivesTheDatesAndThePlace() {
    assertEquals(
      DayHeader(
        civilDate = "Mon, Sep 7, 2026",
        hebrewDate = "25 Elul 5786",
        dayDescription = null,
        placeName = "Yonkers, NY",
        placeDetails = yonkers.toString(),
        inIsrael = false,
      ),
      builder.build(september7, yonkers),
    )
  }

  @Test
  fun aDayWithADescriptionShowsIt() {
    val header = builder.build(september12, yonkers)

    assertEquals("Shabbat, Sep 12, 2026", header.civilDate)
    assertEquals("1 Tishrei 5787", header.hebrewDate)
    assertEquals("Shabbat / Rosh Hashana", header.dayDescription)
  }

  @Test
  fun anInvalidPlaceIsAnUnknownLocation() {
    val invalid = ZmanimLocation.Builder().invalidLocation()

    val header = builder.build(september7, invalid)

    assertEquals("Unknown Location", header.placeName)
    assertEquals(invalid.toString(), header.placeDetails)
  }

  @Test
  fun withNoPlaceThereIsNoPlaceName() {
    assertEquals(
      DayHeader(
        civilDate = "Mon, Sep 7, 2026",
        hebrewDate = "25 Elul 5786",
        dayDescription = null,
        placeName = null,
        placeDetails = "Unable to update your current location.",
        inIsrael = false,
      ),
      builder.build(september7, null),
    )
  }

  // A place carries no country, so nothing yet tells the builder a place is in Israel.
  @Test
  fun noPlaceIsKnownToBeInIsrael() {
    val jerusalem =
      ZmanimLocation.Builder()
        .locationName("Jerusalem, Israel")
        .atLatitude(31.778)
        .atLongitude(35.235)
        .inTimeZone(TimeZone.getTimeZone("Asia/Jerusalem"))
        .at(0L)
        .build()

    assertFalse(builder.build(september7, jerusalem).inIsrael)
  }
}
