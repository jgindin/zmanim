/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_PermissionSequence {

  private val nothingOnScreen =
    PermissionState(
      locationQuestionActive = false,
      notificationQuestionShowing = false,
      exactAlarmQuestionShowing = false,
    )

  private fun sequence(askNotifications: Boolean, askExactAlarms: Boolean) =
    PermissionSequence({ askNotifications }, { askExactAlarms })

  @Test
  fun notificationsComeFirst() {
    assertEquals(
      PermissionStep.NOTIFICATIONS,
      sequence(askNotifications = true, askExactAlarms = true).next(nothingOnScreen),
    )
  }

  @Test
  fun exactAlarmsFollowOnceNotificationsAreSettled() {
    assertEquals(
      PermissionStep.EXACT_ALARMS,
      sequence(askNotifications = false, askExactAlarms = true).next(nothingOnScreen),
    )
  }

  @Test
  fun nothingWhenNeitherIsToBeAsked() {
    assertEquals(
      PermissionStep.NONE,
      sequence(askNotifications = false, askExactAlarms = false).next(nothingOnScreen),
    )
  }

  @Test
  fun nothingWhileTheLocationQuestionIsOpen() {
    val asking = nothingOnScreen.copy(locationQuestionActive = true)

    assertEquals(PermissionStep.NONE, sequence(true, true).next(asking))
    assertEquals(PermissionStep.NONE, sequence(false, true).next(asking))
  }

  @Test
  fun nothingWhileTheNotificationQuestionIsOnScreen() {
    val showing = nothingOnScreen.copy(notificationQuestionShowing = true)

    assertEquals(PermissionStep.NONE, sequence(true, true).next(showing))
    assertEquals(PermissionStep.NONE, sequence(false, true).next(showing))
  }

  @Test
  fun nothingWhileTheExactAlarmQuestionIsOnScreen() {
    val showing = nothingOnScreen.copy(exactAlarmQuestionShowing = true)

    assertEquals(PermissionStep.NONE, sequence(true, true).next(showing))
    assertEquals(PermissionStep.NONE, sequence(false, true).next(showing))
  }

  // The graph's sequence asks NotificationPermission and ExactAlarmPermission, which hold the
  // Android version rules: notifications from Android 13, exact alarms from Android 12.
  private fun graphStepOnAFreshInstall(): PermissionStep {
    ShadowAlarmManager.setCanScheduleExactAlarms(false)
    return AppGraph.from(ApplicationProvider.getApplicationContext())
      .permissionSequence
      .next(nothingOnScreen)
  }

  @Test
  fun onAndroid13TheGraphsSequenceAsksForNotifications() {
    assertEquals(PermissionStep.NOTIFICATIONS, graphStepOnAFreshInstall())
  }

  @Test
  @Config(sdk = [32])
  fun onAndroid12TheGraphsSequenceAsksForExactAlarms() {
    assertEquals(PermissionStep.EXACT_ALARMS, graphStepOnAFreshInstall())
  }

  @Test
  @Config(sdk = [30])
  fun belowAndroid12TheGraphsSequenceAsksNothing() {
    assertEquals(PermissionStep.NONE, graphStepOnAFreshInstall())
  }
}
