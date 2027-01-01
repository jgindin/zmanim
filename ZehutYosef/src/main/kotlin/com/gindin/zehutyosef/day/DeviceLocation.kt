/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.day

import android.Manifest
import android.content.Context
import com.gindin.zmanim.android.location.acquirers.FusedLocationSource
import com.gindin.zmanim.android.location.acquirers.LocationGrant
import com.gindin.zmanim.android.location.acquirers.PlayServicesFusedClient
import com.gindin.zmanlib.location.ElevationPolicy
import com.gindin.zmanlib.location.LocationQuery
import com.gindin.zmanlib.location.LocationState
import com.gindin.zmanlib.location.ZmanimLocation
import java.util.TimeZone
import kotlinx.coroutines.flow.first

/** The permission the siddur asks for: approximate location is all that sunset needs. */
const val LOCATION_PERMISSION: String = Manifest.permission.ACCESS_COARSE_LOCATION

/** Whether the siddur has to ask the user for location access, as opposed to using what it has. */
fun shouldAskForLocation(grant: LocationGrant, alreadyAsked: Boolean): Boolean =
  grant == LocationGrant.NONE && !alreadyAsked

/** How to ask the user for location access that is missing. */
enum class LocationRequest {
  /** The platform's permission dialog. */
  DIALOG,

  /** The app's page in the system settings, because the platform will not show the dialog. */
  APP_SETTINGS,
}

/**
 * How to ask for location access again. The platform shows its dialog for a first request and for
 * one that [showRationale] says the user can still be asked about; after that it shows none, and
 * only the system settings can grant the access. [alreadyAsked] is whether the dialog was shown
 * before.
 */
fun howToAskForLocation(alreadyAsked: Boolean, showRationale: Boolean): LocationRequest =
  if (!alreadyAsked || showRationale) LocationRequest.DIALOG else LocationRequest.APP_SETTINGS

/**
 * The device's location, for [DayProvider]: one balanced-power fix, or null when the user has not
 * allowed it or the device cannot give one. The elevation is zero because the day changes at the
 * sunset that is seen at sea level, not from a hilltop.
 */
fun deviceLocation(context: Context): suspend () -> ZmanimLocation? {
  val app = context.applicationContext
  return {
    val source =
      FusedLocationSource(
        client = PlayServicesFusedClient(app),
        grant = { PlayServicesFusedClient.grantOf(app) },
        playServicesAvailable = { PlayServicesFusedClient.playServicesAvailable(app) },
        elevationPolicy = ElevationPolicy { 0.0 },
        timeZone = { TimeZone.getDefault() },
        savedLocation = { null },
        request = FusedLocationSource.APPROXIMATE_REQUEST,
      )
    when (val state = source.locations(LocationQuery(acceptRecent = true)).first()) {
      is LocationState.Resolving -> state.fix
      is LocationState.Resolved -> state.location
      is LocationState.Unavailable -> null
    }
  }
}
