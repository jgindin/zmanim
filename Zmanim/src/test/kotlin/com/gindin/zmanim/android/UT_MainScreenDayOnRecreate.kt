/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter
import com.gindin.zmanim.android.main.MainScreenViewModel
import com.gindin.zmanim.android.main.SelectedDateStore
import com.gindin.zmanlib.calendar.HebrewDate
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The main screen keeps a day the user picked when it is rotated or comes back, and moves a day the
 * user did not pick to the new today. The app's clock reads the default time zone each time it is
 * asked, so the tests move today by changing that zone: Kiritimati is 25 hours ahead of Pago Pago,
 * so its date is always a later one. The screen's state is built on the main looper, so idling the
 * looper builds it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MainLooperCalculationsApplication::class)
class UT_MainScreenDayOnRecreate {

  private val zoneBefore = TimeZone.getDefault()

  @Before
  fun startInPagoPago() {
    TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Pago_Pago"))
  }

  // The upgrade steps from a version up to 338 leave this process-wide flag set.
  @After
  fun restoreProcessWideState() {
    LocationToAddressConverter.wipeCacheOnStart = false
    TimeZone.setDefault(zoneBefore)
  }

  private fun idle() = shadowOf(Looper.getMainLooper()).idle()

  private fun ZmanimActivity.viewModel(): MainScreenViewModel =
    ViewModelProvider(this, AppGraph.from(this).mainScreenViewModelFactory)[
      MainScreenViewModel::class.java]

  private fun ZmanimActivity.today(): HebrewDate = SelectedDateStore {
    AppGraph.from(this).clock
  }
    .date
    .value

  private fun ZmanimActivity.shownDate(): HebrewDate {
    idle()
    return viewModel().state.value.date
  }

  private fun moveTodayLater() {
    TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
  }

  private fun ActivityScenario<ZmanimActivity>.pauseAndResume() {
    moveToState(Lifecycle.State.STARTED)
    moveToState(Lifecycle.State.RESUMED)
  }

  @Test
  fun recreatingTheScreenKeepsThePickedDay() {
    ActivityScenario.launch(ZmanimActivity::class.java).use { scenario ->
      lateinit var picked: HebrewDate
      scenario.onActivity { activity ->
        picked = activity.today().tomorrow()
        activity.viewModel().selectDate(picked)
        assertEquals(picked, activity.shownDate())
      }

      scenario.recreate()

      scenario.onActivity { activity -> assertEquals(picked, activity.shownDate()) }
    }
  }

  @Test
  fun aDayTheUserDidNotPickMovesToTheNewTodayOnResume() {
    ActivityScenario.launch(ZmanimActivity::class.java).use { scenario ->
      lateinit var before: HebrewDate
      scenario.onActivity { activity -> before = activity.shownDate() }

      moveTodayLater()
      scenario.pauseAndResume()

      scenario.onActivity { activity ->
        assertNotEquals(before, activity.today())
        assertEquals(activity.today(), activity.shownDate())
      }
    }
  }

  @Test
  fun aDayTheUserDidNotPickMovesToTheNewTodayOnRotation() {
    ActivityScenario.launch(ZmanimActivity::class.java).use { scenario ->
      lateinit var before: HebrewDate
      scenario.onActivity { activity -> before = activity.shownDate() }

      moveTodayLater()
      scenario.recreate()

      scenario.onActivity { activity ->
        assertNotEquals(before, activity.today())
        assertEquals(activity.today(), activity.shownDate())
      }
    }
  }

  @Test
  fun aPickedDayStaysWhenTodayMovesAndTheScreenComesBack() {
    ActivityScenario.launch(ZmanimActivity::class.java).use { scenario ->
      lateinit var picked: HebrewDate
      scenario.onActivity { activity ->
        picked = activity.today().yesterday()
        activity.viewModel().previousDay()
        assertEquals(picked, activity.shownDate())
      }

      moveTodayLater()
      scenario.pauseAndResume()

      scenario.onActivity { activity -> assertEquals(picked, activity.shownDate()) }
    }
  }
}
