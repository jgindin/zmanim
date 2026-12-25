/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import android.os.Looper
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.main.MainScreenFixtures.september7
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanim.android.main.MainScreenViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The main screen leaves the dates off until it has a place, as when location was never allowed.
 * Its state is built on the main looper, so idling the looper builds it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MainLooperCalculationsApplication::class)
class UT_MainScreenDatesWaitForAPlace {

  // Launching the main activity runs the app's upgrade steps, which leave this flag set.
  // The first run's welcome would hold the location work this test is about.
  @Before
  fun startAsAnInstalledApp() {
    InstalledApp.upToDate(ApplicationProvider.getApplicationContext())
  }

  @After
  fun restoreProcessWideState() {
    LocationToAddressConverter.wipeCacheOnStart = false
  }

  private fun idle() = shadowOf(Looper.getMainLooper()).idle()

  private fun ZmanimActivity.text(id: Int) = findViewById<TextView>(id).text.toString()

  @Test
  fun theDatesWaitForAPlace() {
    ActivityScenario.launch(ZmanimActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        val graph = AppGraph.from(activity)
        ViewModelProvider(activity, graph.mainScreenViewModelFactory)[
            MainScreenViewModel::class.java]
          .selectDate(september7)
        idle()

        assertEquals("", activity.text(R.id.hebrew_date))
        assertEquals("", activity.text(R.id.secular_date))

        graph.locationStore.publishFirst(LocationAnswer.Found(yonkers))
        idle()

        assertEquals("25 Elul 5786", activity.text(R.id.hebrew_date))
        assertEquals("Mon, Sep 7, 2026", activity.text(R.id.secular_date))
      }
    }
  }
}
