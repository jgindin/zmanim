/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.service

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.di.AppGraph
import com.gindin.zmanim.android.diskAccessDuring
import com.gindin.zmanim.android.location.LocationRequester
import com.gindin.zmanim.android.location.acquirers.LocationAcquirer
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.prefs.ZmanimPrefs
import com.gindin.zmanlib.location.ZmanimLocation
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

/**
 * [ZmanimService] is created on the main thread, but building what its work needs reads the
 * preferences and the saved notification files, so the service builds it on its worker thread, from
 * its first work.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_ZmanimServiceStartsOnItsWorker {

  private val context = ApplicationProvider.getApplicationContext<Application>()

  private val notificationManager =
    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

  private var schedulingsBuilt = 0

  /** A service whose alarm path's scheduling counts how often it is built. */
  private fun aService(): ServiceController<ZmanimService> {
    val store = AppGraph.from(context).locationStore
    val prefs =
      context.getSharedPreferences(ZmanimPrefs.LOCATION_MANAGEMENT.name, Context.MODE_PRIVATE)
    val acquirer = Mockito.mock(LocationAcquirer::class.java)
    val requester = LocationRequester(prefs, store) { acquirer }
    val service = ZmanimService { scheduler: (ZmanimLocation) -> Unit ->
      schedulingsBuilt++
      AlertScheduling(store, requester, scheduler = scheduler)
    }
    return ServiceController.of(service, null)
  }

  private fun channel() =
    notificationManager.getNotificationChannel(DisplayNotificationService.NOTIFICATION_CHANNEL_ID)

  private fun noAction() = Intent(context, ZmanimService::class.java)

  /**
   * StrictMode under Robolectric sees the first `getFilesDir()`, which creates the directory, so
   * the test needs it not to exist yet. The preferences directory already exists, since the
   * application reads the elevation setting when it starts, so reading the preferences is not seen
   * here; the test below shows that nothing that reads them is built until the first work.
   */
  @Test
  fun creatingTheServiceCreatesNoFilesDirectory() {
    assertFalse(File(context.applicationInfo.dataDir, "files").exists())
    val service = ServiceController.of(ZmanimService(), null)

    assertEquals(emptyList<Any>(), diskAccessDuring { service.create() })

    service.destroy()
  }

  @Test
  fun theServiceBuildsWhatItsWorkNeedsOnItsFirstWorkAndOnlyThen() {
    val service = aService().create()

    assertEquals(0, schedulingsBuilt)
    assertNull(channel())

    service.get().onHandleWork(noAction())

    assertEquals(1, schedulingsBuilt)
    assertNotNull(channel())

    service.get().onHandleWork(noAction())

    assertEquals(1, schedulingsBuilt)
    service.destroy()
  }

  /** Returning to the main screen can be a fresh service's first work. */
  @Test
  fun schedulingFromTheCurrentLocationAsTheFirstWorkBuildsWhatTheWorkNeeds() {
    val service = aService().create()
    val albany =
      ZmanimLocation.Builder()
        .locationName("Albany, New York")
        .atLatitude(42.6526)
        .atLongitude(-73.7562)
        .build()
    AppGraph.from(context).locationStore.publishFirst(LocationAnswer.Found(albany))

    service
      .get()
      .onHandleWork(noAction().setAction(ZmanimService.Actions.SCHEDULE_FROM_CURRENT_LOCATION.name))

    assertEquals(1, schedulingsBuilt)
    assertNotNull(channel())
    service.destroy()
  }

  @Test
  fun aServiceStoppedBeforeItsFirstWorkBuildsNothing() {
    aService().create().destroy()

    assertEquals(0, schedulingsBuilt)
    assertNull(channel())
  }
}
