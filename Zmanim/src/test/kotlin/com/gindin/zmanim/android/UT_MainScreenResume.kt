/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.location.ZmanimLocation
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * What the main screen does each time it resumes. The service's work is read through the
 * started-service intents, recorded below API 26.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class UT_MainScreenResume {

  private val application: Application = ApplicationProvider.getApplicationContext()

  private val place =
    ZmanimLocation.Builder()
      .locationName("Jerusalem")
      .atLatitude(31.778)
      .atLongitude(35.235)
      .inTimeZone(TimeZone.getTimeZone("Asia/Jerusalem"))
      .build()

  // The app is up to date before each test, so the upgrade steps and their notes stay out of it.
  @Before
  fun startUpToDate() {
    application
      .getSharedPreferences(ZmanimPrefs.VERSION.name, Context.MODE_PRIVATE)
      .edit()
      .putInt("lastKnownCodeVersion", BuildConfig.VERSION_CODE)
      .commit()
  }

  // The upgrade steps from a version up to 338 leave this process-wide flag set.
  @After
  fun restoreProcessWideState() {
    LocationToAddressConverter.wipeCacheOnStart = false
  }

  private fun idle() = shadowOf(Looper.getMainLooper()).idle()

  private fun startedServiceActions(): List<String?> = generateSequence {
    shadowOf(application).nextStartedService
  }
    .map { it.action }
    .toList()

  @Test
  fun resumingWithAKeptPlacePublishesItAndSchedulesTheAlertsFromIt() {
    ActivityScenario.launch(ZmanimActivity::class.java).use { scenario ->
      val store = AppGraph.from(application).locationStore
      store.publishFirst(LocationAnswer.Found(place))
      idle()
      scenario.moveToState(Lifecycle.State.CREATED)
      // Forget the work the first resume started.
      startedServiceActions()
      val request = store.state.value.request

      scenario.moveToState(Lifecycle.State.RESUMED)
      idle()

      assertEquals(request + 1, store.state.value.request)
      assertEquals(LocationAnswer.Found(place), store.state.value.answer)
      assertEquals(
        listOf<String?>("SCHEDULE_FROM_CURRENT_LOCATION"),
        startedServiceActions(),
      )
    }
  }
}
