/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import me.tatarka.inject.annotations.Inject

/** Whether the user should be asked to allow notifications (`NotificationPermission`). */
fun interface NotificationQuestion {
  fun shouldAsk(): Boolean
}

/** Whether the user should be asked to allow exact alarms (`ExactAlarmPermission`). */
fun interface ExactAlarmQuestion {
  fun shouldAsk(): Boolean
}

/** The permission questions the main screen is in the middle of asking. */
data class PermissionState(
  /** The location explanation or the system's location prompt is on screen. */
  val locationQuestionActive: Boolean,
  /** The notification explanation is on screen. */
  val notificationQuestionShowing: Boolean,
  /** The exact-alarm explanation is on screen. */
  val exactAlarmQuestionShowing: Boolean,
)

/** The permission question to ask next. */
enum class PermissionStep {
  NOTIFICATIONS,
  EXACT_ALARMS,
  NONE,
}

/**
 * Decides which permission question the main screen asks next: notifications, then exact alarms,
 * each only while the user has not answered it (the two questions remember that), and never while
 * another question, the location one included, is on screen. The location question itself comes
 * from the location request's error, so it always comes first.
 */
@Inject
class PermissionSequence(
  private val notifications: NotificationQuestion,
  private val exactAlarms: ExactAlarmQuestion,
) {

  fun next(state: PermissionState): PermissionStep =
    when {
      state.locationQuestionActive ||
        state.notificationQuestionShowing ||
        state.exactAlarmQuestionShowing -> PermissionStep.NONE
      notifications.shouldAsk() -> PermissionStep.NOTIFICATIONS
      exactAlarms.shouldAsk() -> PermissionStep.EXACT_ALARMS
      else -> PermissionStep.NONE
    }
}
