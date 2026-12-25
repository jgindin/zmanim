/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanim.android.di.LocationManagementPrefs
import com.gindin.zmanim.android.prefs.LocationProviders
import com.gindin.zmanlib.location.LatitudeLongitudeParser
import com.gindin.zmanlib.location.ZmanimLocation
import me.tatarka.inject.annotations.Inject

/**
 * Switches the location settings away from the device's location when the app cannot use it (the
 * user refused the permission, or Play services or the system settings are missing). The app keeps
 * working from the last fix, saved as the coordinates the user would type, or else from Jerusalem
 * as a typed place, until the user chooses another place.
 */
@Inject
class LocationFallback(private val prefs: LocationManagementPrefs) {

  fun useInsteadOfTheDevice(lastKnown: ZmanimLocation?) {
    if (lastKnown != null && !lastKnown.isInvalid) {
      useCoordinatesOf(lastKnown)
    } else {
      useJerusalem()
    }
  }

  private fun useCoordinatesOf(location: ZmanimLocation) {
    val latitude =
      LatitudeLongitudeParser.latitude(
          LatitudeLongitudeParser.Direction.NORTH,
          location.latitude.toString(),
          "",
          "",
        )
        .toFullString(false)
    val longitude =
      LatitudeLongitudeParser.longitude(
          LatitudeLongitudeParser.Direction.EAST,
          location.longitude.toString(),
          "",
          "",
        )
        .toFullString(false)

    prefs
      .edit()
      .putBoolean(LocationProviders.LATITUDE_LONGITUDE_POSITION.name, true)
      .putBoolean(LocationProviders.STATIC_POSITION.name, false)
      .putBoolean(LocationProviders.DYNAMIC_POSITION.name, false)
      .putString(LocationProviders.LatitudeLongitudeProviderOptions.LATITUDE.name, latitude)
      .putString(LocationProviders.LatitudeLongitudeProviderOptions.LONGITUDE.name, longitude)
      .apply()
  }

  private fun useJerusalem() {
    prefs
      .edit()
      .putBoolean(LocationProviders.STATIC_POSITION.name, true)
      .putBoolean(LocationProviders.DYNAMIC_POSITION.name, false)
      .putBoolean(LocationProviders.LATITUDE_LONGITUDE_POSITION.name, false)
      .putString(LocationProviders.StaticProviderOptions.PLACE.name, FALLBACK_PLACE)
      .apply()
  }

  private companion object {
    const val FALLBACK_PLACE = "Jerusalem, Israel"
  }
}
