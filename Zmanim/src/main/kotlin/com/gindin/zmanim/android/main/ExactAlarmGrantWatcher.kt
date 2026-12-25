/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

/** Whether the system lets the app set exact alarms (`ExactAlarmPermission`). */
fun interface ExactAlarmAccess {
  fun allowed(): Boolean
}

/**
 * Notices, each time the main screen resumes, that exact alarms became allowed while the user was
 * away (on the system page, typically), and then has the alerts scheduled again: the ones queued
 * while exact alarms were denied are inexact, and scheduling them again replaces them with exact
 * ones right away instead of at the next periodic check. `ZmanimReceiver` does the same when the
 * system announces the change, which it does not do on every Android version or when the access
 * comes from battery optimization.
 *
 * It remembers only what it saw at the last resume, so one is made for each activity; the first
 * resume reschedules nothing.
 */
class ExactAlarmGrantWatcher(
  private val exactAlarms: ExactAlarmAccess,
  private val reschedule: () -> Unit,
) {

  private var allowedWhenLastResumed: Boolean? = null

  fun onResume() {
    val allowed = exactAlarms.allowed()
    if (allowedWhenLastResumed == false && allowed) {
      reschedule()
    }
    allowedWhenLastResumed = allowed
  }
}
