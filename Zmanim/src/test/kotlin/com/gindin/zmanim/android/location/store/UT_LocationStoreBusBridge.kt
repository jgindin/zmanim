/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.store

import com.gindin.eventBus.EventBus
import com.gindin.zmanim.android.location.LocationAcquiredEvent
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.RequestLocationUpdateEvent
import com.gindin.zmanlib.location.ZmanimLocation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UT_LocationStoreBusBridge {

  private val store = LocationStore()

  private val bus = EventBus()

  private val heard = mutableListOf<String>()

  private val albany =
    ZmanimLocation.Builder().locationName("Albany, New York").atLatitude(42.65).build()

  private val noPermission = LocationError(LocationError.Code.NO_PERMISSIONS)

  init {
    bus.addHandler(
      object : RequestLocationUpdateEvent.Handler() {
        override fun onLocationUpdateRequested(event: RequestLocationUpdateEvent) {
          heard += "request"
        }
      }
    )
    bus.addHandler(
      object : LocationAcquiredEvent.Handler() {
        override fun onLocationAcquired(location: ZmanimLocation) {
          heard += "location ${location.locationName}"
        }

        override fun onError(error: LocationError, location: ZmanimLocation?) {
          heard += "error ${error.errorCode} ${location?.locationName}"
        }
      }
    )
  }

  private fun TestScope.startBridge() {
    LocationStoreBusBridge(store, bus, this.backgroundScope).start()
  }

  private fun runBridged(test: suspend TestScope.() -> Unit) =
    runTest(UnconfinedTestDispatcher()) {
      startBridge()
      test()
    }

  @Test
  fun nothingIsFiredForTheStoreAsItStarts() = runBridged {
    assertEquals(emptyList<String>(), heard)
  }

  @Test
  fun aRequestBeginningIsFiredBeforeItsAnswer() = runBridged {
    store.beginRequest()
    store.publishFirst(LocationAnswer.Found(albany))

    assertEquals(listOf("request", "location Albany, New York"), heard)
  }

  @Test
  fun anErrorIsFiredWithTheLastKnownLocation() = runBridged {
    store.beginRequest()
    store.publishFirst(LocationAnswer.Failed(noPermission, albany))

    assertEquals(listOf("request", "error NO_PERMISSIONS Albany, New York"), heard)
  }

  /** A fix that Play services delivers by broadcast answers whatever request is current. */
  @Test
  fun aSecondAnswerToTheSameRequestIsFiredToo() = runBridged {
    val seattle = ZmanimLocation.Builder().locationName("Seattle").atLatitude(47.62).build()
    store.beginRequest()
    store.publishFirst(LocationAnswer.Found(albany))
    store.publishFirst(LocationAnswer.Found(seattle))

    assertEquals(listOf("request", "location Albany, New York", "location Seattle"), heard)
  }

  @Test
  fun theSameAnswerToANewRequestIsFiredAgain() = runBridged {
    store.publishFirst(LocationAnswer.Found(albany))
    store.beginRequest()
    store.publishFirst(LocationAnswer.Found(albany))

    assertEquals(
      listOf("location Albany, New York", "request", "location Albany, New York"),
      heard,
    )
  }

  @Test
  fun aRequestBegunAndAnsweredBetweenTwoLooksFiresBoth() = runTest {
    // Not started yet, so the bridge first sees the request already answered.
    val bridge = LocationStoreBusBridge(store, bus, backgroundScope)
    bridge.start()
    store.beginRequest()
    store.publishFirst(LocationAnswer.Found(albany))
    testScheduler.runCurrent()

    assertEquals(listOf("request", "location Albany, New York"), heard)
  }

  @Test
  fun theSameAnswerToARequestBegunAndAnsweredBetweenTwoLooksIsFiredAgain() = runTest {
    LocationStoreBusBridge(store, bus, backgroundScope).start()
    store.publishFirst(LocationAnswer.Found(albany))
    testScheduler.runCurrent()

    store.beginRequest()
    store.publishFirst(LocationAnswer.Found(albany))
    testScheduler.runCurrent()

    assertEquals(
      listOf("location Albany, New York", "request", "location Albany, New York"),
      heard,
    )
  }
}
