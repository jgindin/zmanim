/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.acquirers

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.location.AcquirerType
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class UT_AppLocationAcquirers {

  private val application = ApplicationProvider.getApplicationContext<Application>()

  private val acquirers =
    AppLocationAcquirers(
      application,
      application.getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE),
      AppGraph.from(application).acquiredLocationRouter,
    )

  @Test
  fun eachWayOfFindingTheLocationHasItsAcquirer() {
    assertTrue(acquirers.forType(AcquirerType.FROM_DEVICE) is DynamicLocationAcquirer)
    assertTrue(acquirers.forType(AcquirerType.NAME_FROM_USER) is StaticLocationAcquirer)
    assertTrue(
      acquirers.forType(AcquirerType.LAT_LONG_FROM_USER) is LatitudeLongitudeLocationAcquirer
    )
  }

  @Test
  fun anAcquirerIsMadeOnceAndKept() {
    assertSame(
      acquirers.forType(AcquirerType.FROM_DEVICE),
      acquirers.forType(AcquirerType.FROM_DEVICE),
    )
  }
}
