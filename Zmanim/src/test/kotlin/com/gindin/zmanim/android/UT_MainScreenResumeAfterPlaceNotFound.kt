/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.messageDisplay.DeterminingLocation
import com.gindin.zmanlib.location.ZmanimLocation
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * After a typed place is not found, the main screen keeps it and sends it to be named again each
 * time it comes back. It does not say it is determining the location for that lookup, and the
 * not-found message shows again when the place is still not found.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MainLooperDelayApplication::class)
class UT_MainScreenResumeAfterPlaceNotFound {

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

  private fun determiningLocationShows() =
    ShadowDialog.getShownDialogs().filterIsInstance<DeterminingLocation>().any { it.isShowing }

  private fun ZmanimActivity.showsNotFound(): Boolean {
    val text = getString(R.string.place_not_found, PLACE)
    val matches = ArrayList<View>()
    window.decorView.findViewsWithText(matches, text, View.FIND_VIEWS_WITH_TEXT)
    return matches.any { it.isShown && it is TextView && it.text.toString() == text }
  }

  private fun ZmanimActivity.dismissMessage() {
    val matches = ArrayList<View>()
    window.decorView.findViewsWithText(
      matches,
      getString(R.string.action_dismiss),
      View.FIND_VIEWS_WITH_TEXT,
    )
    matches.first { it.isShown }.performClick()
    idle()
  }

  @Test
  fun resumingAfterATypedPlaceIsNotFoundShowsNoDialogAndTheMessageAgain() {
    val typed = ZmanimLocation.Builder().locationName(PLACE).userName(PLACE).build()
    ActivityScenario.launch(ZmanimActivity::class.java).use { scenario ->
      val store = AppGraph.from(ApplicationProvider.getApplicationContext()).locationStore
      val request = store.beginRequest()
      store.publishFirst(LocationAnswer.Failed(notFound(), typed), request)
      scenario.onActivity { activity ->
        idle()
        assertTrue(activity.showsNotFound())
        activity.dismissMessage()
        assertFalse(activity.showsNotFound())
      }

      scenario.moveToState(Lifecycle.State.STARTED)
      scenario.moveToState(Lifecycle.State.RESUMED)
      scenario.onActivity {
        idle()
        // The dialog waits a moment before showing, so a quick answer does not flash it.
        shadowOf(Looper.getMainLooper()).idleFor(SHOW_DELAY)
      }

      assertEquals(request, store.state.value.request)
      assertFalse(determiningLocationShows())

      // The place namer's answer to the lookup the resume sent.
      store.publishFirst(LocationAnswer.Failed(notFound(), typed), request)
      scenario.onActivity { activity ->
        idle()
        assertTrue(activity.showsNotFound())
      }
    }
  }

  private fun notFound() = LocationError(LocationError.Code.PLACE_NOT_FOUND, PLACE)

  private companion object {
    const val PLACE = "Atlantis"

    // DeterminingLocation's delay, kept on the main looper, whose time the test moves on.
    val SHOW_DELAY: Duration = Duration.ofMillis(250)
  }
}
