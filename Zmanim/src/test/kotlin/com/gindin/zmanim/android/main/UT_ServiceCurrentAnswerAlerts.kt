/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.service.ZmanimService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The service's work is read through the started-service intents, recorded below API 26. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class UT_ServiceCurrentAnswerAlerts {

  private val application: Application = ApplicationProvider.getApplicationContext()

  @Before
  fun forgetEarlierWork() {
    shadowOf(application).clearStartedServices()
  }

  @Test
  fun theServiceSchedulesFromTheCurrentAnswerWithoutForcing() {
    ServiceCurrentAnswerAlerts(application).schedule()

    val started: Intent = shadowOf(application).nextStartedService
    assertEquals(ZmanimService::class.java.name, started.component?.className)
    assertEquals("SCHEDULE_FROM_CURRENT_LOCATION", started.action)
    assertFalse(started.hasExtra("FORCE_SCHEDULE"))
    assertEquals(null, shadowOf(application).nextStartedService)
  }
}
