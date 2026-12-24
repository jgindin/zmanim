/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.service.ZmanimService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The service's work is read through the started-service intents, recorded below API 26.
 * `JobIntentService` keeps its enqueuer for the process, so it may have been made with an earlier
 * test's application. It needs no reset: below API 26 its work is a started service, which
 * Robolectric records on the running test's application whichever context starts it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class UT_ServiceLocationRefresher {

  private val application: Application = ApplicationProvider.getApplicationContext()

  @Before
  fun forgetEarlierWork() {
    shadowOf(application).clearStartedServices()
  }

  @Test
  fun aRefreshHasTheServiceFindTheLocationAfresh() {
    ServiceLocationRefresher(application).refresh()

    val started: Intent = shadowOf(application).nextStartedService
    assertEquals(ZmanimService::class.java.name, started.component?.className)
    assertEquals("FIND_LOCATION", started.action)
    assertTrue(started.getBooleanExtra("FORCE_SCHEDULE", false))
    assertEquals(null, shadowOf(application).nextStartedService)
  }
}
