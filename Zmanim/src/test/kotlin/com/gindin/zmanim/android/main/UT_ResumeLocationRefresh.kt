/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.location.acquirers.AcquiredLocationRouter
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanim.android.main.MainScreenFixtures.yonkers
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_ResumeLocationRefresh {

  private val store = LocationStore()

  private val router =
    AcquiredLocationRouter(ApplicationProvider.getApplicationContext<Application>(), store)

  /** The store's answer each time the alerts were asked to be scheduled. */
  private val answersWhenScheduled = mutableListOf<LocationAnswer?>()

  private val refresh =
    ResumeLocationRefresh(router) { answersWhenScheduled += store.state.value.answer }

  // The alerts are scheduled from the store's current answer, so the kept location must be there
  //  first.
  @Test
  fun theAlertsAreScheduledFromTheKeptLocation() {
    refresh.refresh(yonkers)

    assertEquals(listOf<LocationAnswer?>(LocationAnswer.Found(yonkers)), answersWhenScheduled)
    assertEquals(LocationAnswer.Found(yonkers), store.state.value.answer)
  }

  @Test
  fun eachRefreshSchedulesOnce() {
    refresh.refresh(yonkers)
    refresh.refresh(yonkers)

    assertEquals(2, answersWhenScheduled.size)
  }
}
