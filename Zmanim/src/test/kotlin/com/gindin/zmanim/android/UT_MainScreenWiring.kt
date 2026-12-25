/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import android.app.Application
import android.app.DatePickerDialog
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.ListView
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.feedback.FeedbackFragment
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.main.MainScreenFixtures.september7
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanim.android.main.MainScreenViewModel
import com.gindin.zmanim.android.prefs.LocationProviderPreferences
import com.gindin.zmanim.android.prefs.PersonalPreferences
import com.gindin.zmanim.android.service.ZmanimService
import com.gindin.zmanlib.zman.Zman
import java.util.Calendar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * What the user does on the main screen reaches what it is for, and the screen draws the result:
 * swipes, the date picker, the place, a zman's choices and the menu. Each test starts on September
 * 7 at Yonkers. The zmanim are worked out on the main looper, so idling it draws them. The
 * service's work is read through the started-service intents, recorded below API 26.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24], application = MainLooperCalculationsApplication::class)
class UT_MainScreenWiring {

  private val application: Application = ApplicationProvider.getApplicationContext()

  // Launching the main activity runs the app's upgrade steps, which leave this flag set.
  // The first run's welcome would hold the location work.
  @Before
  fun startAsAnInstalledApp() {
    InstalledApp.upToDate(application)
  }

  @After
  fun restoreProcessWideState() {
    LocationToAddressConverter.wipeCacheOnStart = false
  }

  private fun idle() = shadowOf(Looper.getMainLooper()).idle()

  /** Runs [test] on the main screen once it shows September 7 at Yonkers. */
  private fun onSeptember7AtYonkers(test: (ZmanimActivity) -> Unit) {
    ActivityScenario.launch(ZmanimActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        val graph = AppGraph.from(activity)
        ViewModelProvider(activity, graph.mainScreenViewModelFactory)[
            MainScreenViewModel::class.java]
          .selectDate(september7)
        graph.locationStore.publishFirst(LocationAnswer.Found(yonkers))
        idle()
        assertEquals("Mon, Sep 7, 2026", activity.shownDate())
        test(activity)
      }
    }
  }

  private fun ZmanimActivity.shownDate() = findViewById<TextView>(R.id.secular_date).text.toString()

  /**
   * A quick swipe across [view] from [fromX] to [toX], at a height of [y] in it, as a run of
   * touches a few milliseconds apart.
   */
  private fun swipe(view: View, fromX: Float, toX: Float, y: Float) {
    val down = SystemClock.uptimeMillis()
    val xs = (0..SWIPE_STEPS).map { fromX + (toX - fromX) * it / SWIPE_STEPS }
    xs.forEachIndexed { step, x ->
      val action =
        when (step) {
          0 -> MotionEvent.ACTION_DOWN
          SWIPE_STEPS -> MotionEvent.ACTION_UP
          else -> MotionEvent.ACTION_MOVE
        }
      val event = MotionEvent.obtain(down, down + step * STEP_MILLIS, action, x, y, 0)
      view.dispatchTouchEvent(event)
      event.recycle()
    }
    idle()
  }

  // On the Hebrew date, which takes no touches itself, so the swipe reaches the screen's own view.
  @Test
  fun aLeftSwipeAcrossTheScreenShowsTheNextDay() = onSeptember7AtYonkers { activity ->
    val screen = activity.findViewById<View>(R.id.main_layout)
    val hebrewDate = activity.findViewById<View>(R.id.hebrew_date)
    val y = heightInside(screen, hebrewDate) + hebrewDate.height / 2f

    swipe(screen, fromX = 300f, toX = 20f, y = y)

    assertEquals("Tue, Sep 8, 2026", activity.shownDate())
  }

  @Test
  fun aRightSwipeAcrossTheZmanimShowsThePreviousDay() = onSeptember7AtYonkers { activity ->
    val list = activity.findViewById<ListView>(android.R.id.list)

    swipe(list, fromX = 20f, toX = 300f, y = 10f)

    assertEquals("Sun, Sep 6, 2026", activity.shownDate())
  }

  @Test
  fun theDayPickedInTheDatePickerIsShown() = onSeptember7AtYonkers { activity ->
    activity.findViewById<View>(R.id.secular_date).performClick()
    idle()
    val picker = ShadowDialog.getLatestDialog() as DatePickerDialog

    picker.updateDate(2026, Calendar.SEPTEMBER, 9)
    picker.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
    idle()

    assertEquals("Wed, Sep 9, 2026", activity.shownDate())
  }

  @Test
  fun tappingThePlaceOpensTheLocationSettings() = onSeptember7AtYonkers { activity ->
    activity.findViewById<View>(R.id.location).performClick()

    val started = shadowOf(activity).nextStartedActivityForResult
    assertEquals(LocationProviderPreferences::class.java.name, started.intent.component?.className)
    assertEquals(Activities.EDIT_LOCATION_PREFERENCES.ordinal, started.requestCode)
  }

  @Test
  fun aZmanChosenInItsDialogIsDrawnInTheList() = onSeptember7AtYonkers { activity ->
    val list = activity.findViewById<ListView>(android.R.id.list)
    assertEquals("16.1 deg" to "5:05${NNBSP}AM", list.shownAt(ALOT_ROW))

    list.performItemClick(null, ALOT_ROW, list.adapter.getItemId(ALOT_ROW))
    idle()
    val choices = ShadowDialog.getLatestDialog().findViewById<ListView>(android.R.id.list)
    val gra96 =
      (0 until choices.adapter.count).single {
        (choices.adapter.getItem(it) as Zman).name == "GR'A 96 Minutes Zmaniyot"
      }
    choices.performItemClick(null, gra96, choices.adapter.getItemId(gra96))
    idle()

    assertEquals("GR'A 96 Minutes Zmaniyot" to "4:46${NNBSP}AM", list.shownAt(ALOT_ROW))
  }

  @Test
  fun theSettingsMenuItemsOpenTheSettingsScreens() = onSeptember7AtYonkers { activity ->
    shadowOf(activity).clickMenuItem(R.id.personal_prefs)
    val personal = shadowOf(activity).nextStartedActivityForResult
    assertEquals(PersonalPreferences::class.java.name, personal.intent.component?.className)
    assertEquals(Activities.PERSONAL_PREFERENCS.ordinal, personal.requestCode)

    shadowOf(activity).clickMenuItem(R.id.location_prefs)
    val location = shadowOf(activity).nextStartedActivityForResult
    assertEquals(LocationProviderPreferences::class.java.name, location.intent.component?.className)
    assertEquals(Activities.EDIT_LOCATION_PREFERENCES.ordinal, location.requestCode)
  }

  @Test
  fun theFeedbackMenuItemOpensTheFeedbackFormWithThePlace() = onSeptember7AtYonkers { activity ->
    installAnEmailApp()

    shadowOf(activity).clickMenuItem(R.id.feedback)
    idle()

    val feedback = activity.supportFragmentManager.findFragmentByTag("feedback")
    assertTrue(feedback is FeedbackFragment)
    assertNotNull(
      "The email carries the location",
      feedback!!.requireArguments().getBundle("location"),
    )
  }

  @Test
  fun theRefreshMenuItemHasTheServiceFindTheLocationAfresh() = onSeptember7AtYonkers { activity ->
    shadowOf(application).clearStartedServices()

    shadowOf(activity).clickMenuItem(R.id.refresh)

    val started: Intent = shadowOf(application).nextStartedService
    assertEquals(ZmanimService::class.java.name, started.component?.className)
    assertEquals("FIND_LOCATION", started.action)
    assertTrue(started.getBooleanExtra("FORCE_SCHEDULE", false))
  }

  /** How far down [outer] the top of [inner], one of the views inside it, is. */
  private fun heightInside(outer: View, inner: View): Int {
    val outerAt = IntArray(2).also { outer.getLocationInWindow(it) }
    val innerAt = IntArray(2).also { inner.getLocationInWindow(it) }
    return innerAt[1] - outerAt[1]
  }

  /** The zman's name and time that the row at [position] shows. */
  private fun ListView.shownAt(position: Int): Pair<String, String> {
    val row = getChildAt(position - firstVisiblePosition)
    return row.findViewById<TextView>(R.id.zman_description).text.toString() to
      row.findViewById<TextView>(R.id.zman_time).text.toString()
  }

  private fun installAnEmailApp() {
    val emailApp =
      ResolveInfo().apply {
        activityInfo =
          ActivityInfo().apply {
            packageName = "com.example.mail"
            name = "com.example.mail.Compose"
          }
      }
    shadowOf(application.packageManager)
      .addResolveInfoForIntent(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")), emailApp)
  }

  private companion object {
    const val SWIPE_STEPS = 4
    const val STEP_MILLIS = 10L

    /** Alot Hashachar's row, the first. */
    const val ALOT_ROW = 0

    // The narrow no-break space the JDK's US time format puts before AM and PM.
    const val NNBSP = "\u202F"
  }
}
