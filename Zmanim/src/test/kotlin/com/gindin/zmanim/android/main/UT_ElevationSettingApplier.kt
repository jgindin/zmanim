/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_ElevationSettingApplier {

  private val prefs =
    ApplicationProvider.getApplicationContext<Context>()
      .getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE)

  private val applied = mutableListOf<Boolean>()

  private val applier = ElevationSettingApplier(prefs) { applied += it }

  @Before
  fun startWithNoSetting() {
    prefs.edit().clear().commit()
  }

  @Test
  fun withNoSettingElevationIsLeftOut() {
    applier.start()

    assertEquals(listOf(false), applied)
  }

  @Test
  fun startingAppliesTheSettingAsItIsThen() {
    prefs.edit().putBoolean("USE_ELEVATION", true).commit()

    applier.start()

    assertEquals(listOf(true), applied)
  }

  @Test
  fun eachChangeToTheSettingIsApplied() {
    applier.start()

    prefs.edit().putBoolean("USE_ELEVATION", true).commit()
    prefs.edit().putBoolean("USE_ELEVATION", false).commit()

    assertEquals(listOf(false, true, false), applied)
  }

  @Test
  fun removingTheSettingLeavesElevationOut() {
    prefs.edit().putBoolean("USE_ELEVATION", true).commit()
    applier.start()

    prefs.edit().remove("USE_ELEVATION").commit()

    assertEquals(listOf(true, false), applied)
  }

  @Test
  fun clearingTheSettingsLeavesElevationOut() {
    prefs.edit().putBoolean("USE_ELEVATION", true).commit()
    applier.start()

    prefs.edit().clear().commit()

    assertEquals(listOf(true, false), applied)
  }

  @Test
  fun otherLocationSettingsDoNotReapplyIt() {
    applier.start()

    prefs.edit().putString("PLACE_ELEVATION", "800").commit()

    assertEquals(listOf(false), applied)
  }
}
