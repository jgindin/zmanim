/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.acquirers

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.gindin.zmanim.android.location.ZmanLocationUtil
import com.gindin.zmanim.android.location.resolvers.PlaceResolution
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.location.BundledGeoidGrid
import com.gindin.zmanlib.location.SeaLevelElevationPolicy

/** Zmanim's device location source: [FusedLocationSource] wired to this app's data. */
object ZmanimLocationSource {

  /** The bundled geoid grid that corrects GPS altitudes to sea level. */
  const val GEOID_ASSET: String = "geoid/geoid.bin"

  // One per process: the grid is read once and kept in memory. Volatile because the first check
  //  reads it outside the lock: without it, another thread could see the grid before it is fully
  //  built.
  @Volatile private var geoid: BundledGeoidGrid? = null

  private fun geoid(context: Context): BundledGeoidGrid =
    geoid
      ?: synchronized(this) {
        geoid
          ?: context.applicationContext
            .let { app -> BundledGeoidGrid({ app.assets.open(GEOID_ASSET) }) }
            .also { geoid = it }
      }

  /**
   * The app's fused location source: the user's time zone override from the location preferences,
   * the location saved by the last run, and the bundled place data's elevation for a fix with no
   * altitude.
   */
  @JvmStatic
  fun create(context: Context): FusedLocationSource {
    val app = context.applicationContext
    val locationPrefs =
      app.getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE)
    return FusedLocationSource(
      client = PlayServicesFusedClient(app),
      grant = { PlayServicesFusedClient.grantOf(app) },
      playServicesAvailable = { PlayServicesFusedClient.playServicesAvailable(app) },
      elevationPolicy = SeaLevelElevationPolicy(geoid(app)),
      timeZone = { LocationAcquirer.getTimeZoneFromPrefs(locationPrefs) },
      savedLocation = { ZmanLocationUtil.load(app) },
      placeElevation = { latitude, longitude ->
        PlaceResolution.nearbyPlaceElevationMeters(app, latitude, longitude)
      },
    )
  }

  /** Forgets the shared geoid grid, so each test starts afresh. */
  @VisibleForTesting
  internal fun forgetShared() {
    synchronized(this) { geoid = null }
  }
}
