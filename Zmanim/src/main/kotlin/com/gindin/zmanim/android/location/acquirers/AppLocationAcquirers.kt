/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.acquirers

import android.app.Application
import com.gindin.zmanim.android.di.AppScope
import com.gindin.zmanim.android.di.LocationManagementPrefs
import com.gindin.zmanim.android.location.AcquirerType
import com.gindin.zmanim.android.location.LocationAcquirers
import java.util.EnumMap
import me.tatarka.inject.annotations.Inject

/** The app's acquirers, each made the first time it is asked for and kept after that. */
@AppScope
@Inject
class AppLocationAcquirers(
  private val application: Application,
  private val prefs: LocationManagementPrefs,
  private val router: AcquiredLocationRouter,
) : LocationAcquirers {

  private val made = EnumMap<AcquirerType, LocationAcquirer>(AcquirerType::class.java)

  @Synchronized
  override fun forType(type: AcquirerType): LocationAcquirer = made.getOrPut(type) { make(type) }

  private fun make(type: AcquirerType): LocationAcquirer =
    when (type) {
      AcquirerType.FROM_DEVICE -> DynamicLocationAcquirer(prefs, application, router)
      AcquirerType.LAT_LONG_FROM_USER ->
        LatitudeLongitudeLocationAcquirer(prefs, application, router)
      AcquirerType.NAME_FROM_USER -> StaticLocationAcquirer(prefs, application, router)
    }
}
