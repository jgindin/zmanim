/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.SharedPreferences
import com.gindin.zmanim.android.di.AppScope
import com.gindin.zmanim.android.di.LocationManagementPrefs
import com.gindin.zmanim.android.prefs.LocationProviders
import me.tatarka.inject.annotations.Inject

/** Turns elevation on or off in the zmanim calculations (`ZmanimFactory.useElevation`). */
fun interface ElevationSwitch {
  fun use(elevation: Boolean)
}

/**
 * Keeps the zmanim calculations in step with the user's elevation setting, kept with the location
 * settings. The app starts it when its process starts, before anything computes zmanim, so the
 * alarm path sees the setting as well as the screens; after that it applies each change to the
 * setting as it is saved.
 *
 * One per process: the preferences hold their listeners weakly, so this object keeps its listener.
 */
@AppScope
@Inject
class ElevationSettingApplier(
  private val prefs: LocationManagementPrefs,
  private val elevation: ElevationSwitch,
) {

  // A null key means the preferences were cleared, which removes the setting too.
  private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
    if (key == null || key == USE_ELEVATION) apply()
  }

  fun start() {
    apply()
    prefs.registerOnSharedPreferenceChangeListener(listener)
  }

  private fun apply() {
    elevation.use(prefs.getBoolean(USE_ELEVATION, false))
  }

  private companion object {
    val USE_ELEVATION = LocationProviders.USE_ELEVATION.name
  }
}
