/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import com.gindin.zmanlib.location.ZmanimLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UT_ShownLocation {

  private val albany = ZmanimLocation.Builder().locationName("Albany, NY").atLatitude(42.65).build()

  private fun failed(lastKnown: ZmanimLocation?) =
    LocationAnswer.Failed(LocationError(LocationError.Code.PLACE_NOT_FOUND), lastKnown)

  @Test
  fun aFoundPlaceReplacesTheShownOne() {
    assertEquals(albany, shownLocationAfter(yonkers, LocationAnswer.Found(albany)))
    assertEquals(albany, shownLocationAfter(null, LocationAnswer.Found(albany)))
  }

  @Test
  fun aFailureKeepsTheShownPlace() {
    assertEquals(yonkers, shownLocationAfter(yonkers, failed(albany)))
    assertEquals(yonkers, shownLocationAfter(yonkers, failed(null)))
  }

  @Test
  fun aFailureBeforeAnyPlaceShowsNone() {
    assertNull(shownLocationAfter(null, failed(albany)))
    assertNull(shownLocationAfter(null, failed(null)))
  }

  @Test
  fun noAnswerKeepsTheShownPlace() {
    assertEquals(yonkers, shownLocationAfter(yonkers, null))
    assertNull(shownLocationAfter(null, null))
  }
}
