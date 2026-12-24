/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.location.CachedLocationUsage
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.LocationRequester
import com.gindin.zmanim.android.location.ZmanLocationUtil
import com.gindin.zmanim.android.location.acquirers.LocationAcquirer
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.location.ZmanimLocation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

/**
 * A cold start of the app's process from work the system kept: an alarm check's intent, or one the
 * released app queued under an action this version no longer has. Each test's application, and so
 * the app's graph, is built afresh.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_ZmanimService {

  private val context = ApplicationProvider.getApplicationContext<Application>()

  private val store = AppGraph.from(context).locationStore

  private val acquirer = Mockito.mock(LocationAcquirer::class.java)

  private lateinit var service: ServiceController<ZmanimService>

  @Before
  fun startTheService() {
    // As with no location permission: the request's answer is an error with no location.
    Mockito.doAnswer {
        store.publishFirst(
          LocationAnswer.Failed(LocationError(LocationError.Code.NO_PERMISSIONS), null)
        )
        null
      }
      .`when`(acquirer)
      .acquire(Mockito.any())

    val prefs =
      context.getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE)
    service = ServiceWithRequester.create(LocationRequester(prefs, store) { acquirer })
  }

  @After
  fun stopTheService() {
    service.destroy()
  }

  private fun handle(action: String, configure: Intent.() -> Unit = {}) {
    val work = Intent(context, ZmanimService::class.java).setAction(action).apply(configure)
    service.get().onHandleWork(work)
  }

  @Test
  fun workUnderAnActionFromTheReleasedAppIsIgnored() {
    val albany = ZmanimLocation.Builder().locationName("Albany, New York").atLatitude(42.65).build()

    handle("LOCATION_ACQUIRED") { putExtra("LOCATION", ZmanLocationUtil.toBundle(albany)) }

    Mockito.verifyNoInteractions(acquirer)
    assertEquals(0L, store.state.value.request)
  }

  @Test
  fun aForcedAlarmCheckAsksForAFreshLocation() {
    handle(ZmanimService.Actions.SCHEDULE_ALARM.name) { putExtra("FORCE_SCHEDULE", true) }

    Mockito.verify(acquirer).acquire(CachedLocationUsage.NEVER)
  }

  @Test
  fun thePeriodicAlarmCheckAcceptsARecentLocation() {
    handle(ZmanimService.Actions.SCHEDULE_ALARM.name)

    Mockito.verify(acquirer).acquire(CachedLocationUsage.PREFER)
  }
}
