/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.messageDisplay

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [TimerShowDelay] runs on real timer threads. Each test waits only on an action that does run, so
 * a correct delay passes as soon as it has run.
 */
class UT_TimerShowDelay {

  private val delay = TimerShowDelay()

  @Test
  fun theActionRunsOnceTheDelayHasPassed() {
    val ran = CountDownLatch(1)

    delay.schedule(SHORT_MILLIS) { ran.countDown() }

    assertTrue(ran.await(TEST_TIME_LIMIT_SECONDS, TimeUnit.SECONDS))
  }

  /**
   * The cancel comes in the statement right after the schedule, so a correct delay could run the
   * action first only if this thread stalled for [CANCELLED_MILLIS] between the two. A later action
   * that is left to run shows when the cancelled one would have run by.
   */
  @Test
  fun aCancelledActionNeverRuns() {
    val cancelledRuns = CountDownLatch(1)
    val laterRan = CountDownLatch(1)

    delay.schedule(CANCELLED_MILLIS) { cancelledRuns.countDown() }.run()
    delay.schedule(LATER_MILLIS) { laterRan.countDown() }

    assertTrue(laterRan.await(TEST_TIME_LIMIT_SECONDS, TimeUnit.SECONDS))
    assertEquals(1L, cancelledRuns.count)
  }

  private companion object {
    const val SHORT_MILLIS = 50L
    const val CANCELLED_MILLIS = 500L
    const val LATER_MILLIS = 700L
    const val TEST_TIME_LIMIT_SECONDS = 10L
  }
}
