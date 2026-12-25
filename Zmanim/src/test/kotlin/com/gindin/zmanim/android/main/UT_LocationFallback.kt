/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.location.ZmanimLocation
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_LocationFallback {

  private val prefs =
    ApplicationProvider.getApplicationContext<Context>()
      .getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE)

  private val fallback = LocationFallback(prefs)

  @Before
  fun startWithTheDevicesLocationChosen() {
    prefs.edit().clear().putBoolean("DYNAMIC_POSITION", true).commit()
  }

  // The keys and values are the saved settings the location settings screen and the acquirers read.
  //  The coordinates are written as the parser formats them, rounding error included.
  @Test
  fun aLastFixBecomesTheCoordinatesTheAppUses() {
    fallback.useInsteadOfTheDevice(yonkers)

    assertEquals(
      mapOf(
        "DYNAMIC_POSITION" to false,
        "STATIC_POSITION" to false,
        "LATITUDE_LONGITUDE_POSITION" to true,
        "LATITUDE" to "N 40 55 52.31999999998891",
        "LONGITUDE" to "W 73 53 55.67999999997937",
      ),
      prefs.all,
    )
  }

  @Test
  fun aFixSouthAndEastKeepsItsDirections() {
    val south = ZmanimLocation.Builder().atLatitude(-33.5).atLongitude(151.25).build()

    fallback.useInsteadOfTheDevice(south)

    assertEquals("S 33 30", prefs.getString("LATITUDE", null))
    assertEquals("E 151 15", prefs.getString("LONGITUDE", null))
  }

  @Test
  fun withNoFixJerusalemBecomesThePlaceTheAppUses() {
    fallback.useInsteadOfTheDevice(null)

    assertEquals(
      mapOf(
        "DYNAMIC_POSITION" to false,
        "STATIC_POSITION" to true,
        "LATITUDE_LONGITUDE_POSITION" to false,
        "PLACE" to "Jerusalem, Israel",
      ),
      prefs.all,
    )
  }

  @Test
  fun anInvalidFixCountsAsNoFix() {
    fallback.useInsteadOfTheDevice(ZmanimLocation.Builder().invalidLocation())

    assertEquals(true, prefs.getBoolean("STATIC_POSITION", false))
    assertEquals("Jerusalem, Israel", prefs.getString("PLACE", null))
  }
}
