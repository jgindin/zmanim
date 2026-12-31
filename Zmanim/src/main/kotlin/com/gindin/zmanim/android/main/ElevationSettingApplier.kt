/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanim.android.di.LocationManagementPrefs
import com.gindin.zmanim.android.prefs.LocationProviders
import me.tatarka.inject.annotations.Inject

/** Turns elevation on or off in the zmanim calculations (`ZmanimFactory.useElevation`). */
fun interface ElevationSwitch {
  fun use(elevation: Boolean)
}

/**
 * Applies the user's elevation setting, kept with the location settings, to the zmanim
 * calculations. The main screen applies it each time it resumes, which covers the user coming back
 * from the settings.
 */
@Inject
class ElevationSettingApplier(
  private val prefs: LocationManagementPrefs,
  private val elevation: ElevationSwitch,
) {

  fun apply() {
    elevation.use(prefs.getBoolean(LocationProviders.USE_ELEVATION.name, false))
  }
}
