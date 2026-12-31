/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import android.os.Looper
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanim.android.messageDisplay.DeterminingLocation
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** The main screen says it is determining the location while a request waits for its answer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_MainScreenDeterminingLocation {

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

  private fun determiningLocation() =
    ShadowDialog.getShownDialogs().filterIsInstance<DeterminingLocation>().singleOrNull()

  @Test
  fun theDialogShowsWhileARequestWaitsAndGoesWithItsAnswer() {
    ActivityScenario.launch(ZmanimActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        val store = AppGraph.from(activity).locationStore
        val request = store.beginRequest()
        idle()

        // The dialog waits a moment before showing, so a quick answer does not flash it.
        Thread.sleep(SHOW_DELAY_MILLIS)
        idle()
        assertTrue(determiningLocation()?.isShowing == true)

        store.publishFirst(LocationAnswer.Found(yonkers), request)
        idle()
        assertFalse(determiningLocation()?.isShowing == true)
      }
    }
  }

  private companion object {
    // Longer than DeterminingLocation's delay of 250 ms.
    const val SHOW_DELAY_MILLIS = 600L
  }
}
