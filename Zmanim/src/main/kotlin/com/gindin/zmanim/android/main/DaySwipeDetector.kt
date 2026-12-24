/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.view.GestureDetector
import android.view.MotionEvent
import kotlin.math.abs

/**
 * Turns a horizontal fling into the next day (swiping left) or the previous day (swiping right). A
 * fling counts when the finger moved at least [SWIPE_MIN_DISTANCE] pixels across the screen and
 * moved faster across than up or down; anything else is left to the views, the list's scrolling
 * included.
 */
class DaySwipeDetector(private val onNext: () -> Unit, private val onPrevious: () -> Unit) :
  GestureDetector.SimpleOnGestureListener() {

  override fun onFling(
    e1: MotionEvent?,
    e2: MotionEvent,
    velocityX: Float,
    velocityY: Float,
  ): Boolean {
    // The platform passes no first event when it lost the start of the gesture.
    val xDiff = if (e1 == null) 0f else e1.rawX - e2.rawX
    val isSwipe = abs(xDiff) >= SWIPE_MIN_DISTANCE && abs(velocityX) > abs(velocityY)
    if (isSwipe) {
      if (xDiff > 0) onNext() else onPrevious()
    }
    return isSwipe
  }

  private companion object {
    const val SWIPE_MIN_DISTANCE = 120
  }
}
