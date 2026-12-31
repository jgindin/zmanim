/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.Activities
import com.gindin.zmanim.android.feedback.FeedbackFragment
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanim.android.prefs.LocationProviderPreferences
import com.gindin.zmanim.android.prefs.PersonalPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_MainScreenNavigator {

  private val activity: AppCompatActivity =
    Robolectric.buildActivity(AppCompatActivity::class.java).setup().get()

  private val navigator = MainScreenNavigator(activity)

  @After
  fun stopCheckingActivities() {
    shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(false)
  }

  @Test
  fun personalSettingsOpenForAResult() {
    navigator.openPersonalSettings()

    val started = nextStartedForResult()
    assertEquals(PersonalPreferences::class.java.name, started.intent.component?.className)
    assertEquals(Activities.PERSONAL_PREFERENCS.ordinal, started.requestCode)
  }

  @Test
  fun locationSettingsOpenForAResult() {
    navigator.openLocationSettings()

    val started = nextStartedForResult()
    assertEquals(LocationProviderPreferences::class.java.name, started.intent.component?.className)
    assertEquals(Activities.EDIT_LOCATION_PREFERENCES.ordinal, started.requestCode)
  }

  @Test
  fun feedbackOpensWithTheLastKnownLocation() {
    installAnEmailApp()

    navigator.openFeedback(yonkers)
    shadowOf(activity.mainLooper).idle()

    val feedback = activity.supportFragmentManager.findFragmentByTag("feedback")
    assertTrue(feedback is FeedbackFragment)
    assertNotNull(
      "The email carries the location",
      feedback!!.requireArguments().getBundle("location"),
    )
  }

  @Test
  fun theExactAlarmPageIsTheSystemOneForThisApp() {
    navigator.openExactAlarmSettings()

    val started = shadowOf(activity).nextStartedActivity
    assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, started.action)
    assertEquals(Uri.parse("package:" + activity.packageName), started.data)
  }

  // Some builds of Android leave the page out; the alerts still arrive, only possibly late.
  @Test
  fun aMissingExactAlarmPageIsNotACrash() {
    shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)

    navigator.openExactAlarmSettings()

    assertNull(shadowOf(activity).nextStartedActivity)
  }

  private fun nextStartedForResult(): ShadowActivity.IntentForResult =
    shadowOf(activity).nextStartedActivityForResult

  private fun installAnEmailApp() {
    val emailApp =
      ResolveInfo().apply {
        activityInfo =
          ActivityInfo().apply {
            packageName = "com.example.mail"
            name = "com.example.mail.Compose"
          }
      }
    shadowOf(activity.packageManager)
      .addResolveInfoForIntent(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")), emailApp)
  }
}
