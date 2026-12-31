/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.di

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.main.MainScreenFixtures.september7
import com.gindin.zmanim.android.main.MainScreenViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_AppGraphClock {

  private val application = ApplicationProvider.getApplicationContext<Application>()

  private val zoneBefore = TimeZone.getDefault()

  @After
  fun restoreTheZone() {
    TimeZone.setDefault(zoneBefore)
  }

  // Fourteen hours ahead of UTC, so that neither UTC nor the zone the tests run in passes for it.
  @Test
  fun theGraphsClockIsTheSystemClockInTheDevicesZone() {
    TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))

    val clock = AppGraph.from(application).clock

    assertEquals(ZoneId.of("Pacific/Kiritimati"), clock.zone)
    val offBy = Duration.between(Instant.now(), clock.instant()).abs()
    assertTrue("off by $offBy", offBy < Duration.ofMinutes(1))
  }

  @Test
  fun aTestComponentReplacesTheClockForWhatReadsItFromTheGraph() {
    // Noon in New York on September 7, 2026.
    val fixed = Clock.fixed(Instant.parse("2026-09-07T16:00:00Z"), ZoneId.of("America/New_York"))
    val component = FixedClockComponent::class.create(application, fixed)
    val viewModels = ViewModelStore()

    val viewModel =
      ViewModelProvider(viewModels, component.mainScreenViewModelFactory)[
        MainScreenViewModel::class.java]

    assertSame(fixed, component.clock)
    assertEquals(september7, viewModel.state.value.date)
    viewModels.clear()
  }
}
