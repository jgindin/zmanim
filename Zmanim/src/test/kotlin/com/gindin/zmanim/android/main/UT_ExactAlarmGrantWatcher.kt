/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import org.junit.Assert.assertEquals
import org.junit.Test

class UT_ExactAlarmGrantWatcher {

  private var allowed = false

  private var reschedules = 0

  private val watcher = ExactAlarmGrantWatcher({ allowed }, { reschedules++ })

  @Test
  fun becomingAllowedReschedulesOnce() {
    watcher.onResume()

    allowed = true
    watcher.onResume()
    assertEquals(1, reschedules)

    watcher.onResume()
    assertEquals("Already rescheduled", 1, reschedules)
  }

  @Test
  fun stayingDeniedReschedulesNothing() {
    watcher.onResume()
    watcher.onResume()

    assertEquals(0, reschedules)
  }

  // The alerts were scheduled exactly already, so there is nothing to replace.
  @Test
  fun allowedFromTheFirstResumeReschedulesNothing() {
    allowed = true

    watcher.onResume()
    watcher.onResume()

    assertEquals(0, reschedules)
  }

  @Test
  fun beingDeniedAgainAndAllowedAgainReschedulesAgain() {
    watcher.onResume()
    allowed = true
    watcher.onResume()
    allowed = false
    watcher.onResume()
    allowed = true
    watcher.onResume()

    assertEquals(2, reschedules)
  }
}
