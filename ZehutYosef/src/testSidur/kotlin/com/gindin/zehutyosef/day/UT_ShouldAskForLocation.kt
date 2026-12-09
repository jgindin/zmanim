/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.day

import com.gindin.zmanim.android.location.acquirers.LocationGrant
import org.junit.Assert.assertEquals
import org.junit.Test

/** The siddur asks for location only when it has none and has not asked before. */
class UT_ShouldAskForLocation {
  @Test
  fun asksOnlyWithNoAccessAndNoEarlierAsk() {
    val expected =
      mapOf(
        (LocationGrant.NONE to false) to true,
        (LocationGrant.NONE to true) to false,
        (LocationGrant.APPROXIMATE to false) to false,
        (LocationGrant.APPROXIMATE to true) to false,
        (LocationGrant.PRECISE to false) to false,
        (LocationGrant.PRECISE to true) to false,
      )

    for ((input, answer) in expected) {
      assertEquals("$input", answer, shouldAskForLocation(input.first, input.second))
    }
  }

  @Test
  fun asksAgainWithTheDialogUnlessThePlatformWillNotShowIt() {
    assertEquals(
      LocationRequest.DIALOG,
      howToAskForLocation(alreadyAsked = false, showRationale = false),
    )
    assertEquals(
      LocationRequest.DIALOG,
      howToAskForLocation(alreadyAsked = true, showRationale = true),
    )
    assertEquals(
      LocationRequest.APP_SETTINGS,
      howToAskForLocation(alreadyAsked = true, showRationale = false),
    )
  }
}
