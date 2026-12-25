/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.view.MotionEvent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_DaySwipeDetector {

  private val swipes = mutableListOf<String>()

  private val detector = DaySwipeDetector({ swipes += "next" }, { swipes += "previous" })

  private val events = mutableListOf<MotionEvent>()

  @After
  fun recycleEvents() {
    events.forEach { it.recycle() }
  }

  @Test
  fun aLeftFlingIsTheNextDay() {
    assertTrue(fling(fromX = 400f, toX = 200f, xVelocity = -1000f, yVelocity = 100f))
    assertEquals(listOf("next"), swipes)
  }

  @Test
  fun aRightFlingIsThePreviousDay() {
    assertTrue(fling(fromX = 200f, toX = 400f, xVelocity = 1000f, yVelocity = 100f))
    assertEquals(listOf("previous"), swipes)
  }

  @Test
  fun exactlyTheMinimumDistanceCounts() {
    assertTrue(fling(fromX = 320f, toX = 200f, xVelocity = -1000f, yVelocity = 0f))
    assertEquals(listOf("next"), swipes)
  }

  @Test
  fun aShortFlingIsNeither() {
    assertFalse(fling(fromX = 319f, toX = 200f, xVelocity = -1000f, yVelocity = 0f))
    assertFalse(fling(fromX = 200f, toX = 319f, xVelocity = 1000f, yVelocity = 0f))
    assertEquals(emptyList<String>(), swipes)
  }

  // Far enough sideways, but not faster across than up or down: a scroll of the list, not a swipe.
  @Test
  fun aFlingNoFasterAcrossThanUpOrDownIsNeither() {
    assertFalse(fling(fromX = 400f, toX = 200f, xVelocity = -500f, yVelocity = 1500f))
    assertFalse(fling(fromX = 200f, toX = 400f, xVelocity = 500f, yVelocity = -500f))
    assertEquals(emptyList<String>(), swipes)
  }

  // The platform passes no first event when it lost the start of the gesture, so there is no
  //  distance to measure.
  @Test
  fun aFlingWithNoFirstEventIsNeither() {
    assertFalse(detector.onFling(null, event(MotionEvent.ACTION_UP, 200f), -1000f, 0f))
    assertEquals(emptyList<String>(), swipes)
  }

  private fun fling(fromX: Float, toX: Float, xVelocity: Float, yVelocity: Float): Boolean =
    detector.onFling(
      event(MotionEvent.ACTION_DOWN, fromX),
      event(MotionEvent.ACTION_UP, toX),
      xVelocity,
      yVelocity,
    )

  private fun event(action: Int, x: Float): MotionEvent =
    MotionEvent.obtain(0L, 0L, action, x, 300f, 0).also { events += it }
}
