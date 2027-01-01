/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class UT_ScreenCorners {
  @Test
  fun aRoundedCornerLargerThanTheNavigationBarSetsTheClearance() {
    assertEquals(40.dp, clearance(inset = 16.dp, corner = 40.dp))
  }

  @Test
  fun aNavigationBarTallerThanTheCornersSetsTheClearance() {
    assertEquals(48.dp, clearance(inset = 48.dp, corner = 20.dp))
  }

  @Test
  fun whatIsAlreadyPaddedForTheNavigationBarLeavesTheRestOfTheCorner() {
    assertEquals(24.dp, beyondInset(inset = 16.dp, corner = 40.dp))
  }

  @Test
  fun aNavigationBarTallerThanTheCornersLeavesNothingMore() {
    assertEquals(0.dp, beyondInset(inset = 48.dp, corner = 20.dp))
  }
}
