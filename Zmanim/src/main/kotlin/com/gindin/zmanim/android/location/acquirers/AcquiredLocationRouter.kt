/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.acquirers

import android.app.Application
import com.gindin.zmanim.android.di.AppScope
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanlib.location.ZmanimLocation
import me.tatarka.inject.annotations.Inject

/**
 * Takes what an acquirer found to where it goes next. A named location is the request's answer. A
 * location without a name (a device fix, entered coordinates, a typed place) goes to the place
 * namer first, which publishes the answer once it has named the fix or found the place.
 */
@AppScope
@Inject
class AcquiredLocationRouter(
  private val application: Application,
  private val store: LocationStore,
) {

  fun acquired(location: ZmanimLocation) {
    if (location.isResolved()) {
      store.publishFirst(LocationAnswer.Found(location))
    } else {
      sendToBeNamed(location)
    }
  }

  /**
   * Takes a location the app already had, such as the one a screen kept, to where it goes next. A
   * named one is the answer to a request of its own. One still to be named, such as a typed place
   * that was not found, is sent to be named again without beginning a request, so the screen does
   * not show that it is looking for the location; its answer replaces the current one. While a
   * request waits for its answer, which is newer, the location is dropped.
   */
  fun known(location: ZmanimLocation) {
    if (location.isResolved()) {
      store.publishKnown(LocationAnswer.Found(location))
    } else if (!store.state.value.waiting) {
      sendToBeNamed(location)
    }
  }

  fun notAcquired(error: LocationError, lastKnown: ZmanimLocation?) {
    store.publishFirst(LocationAnswer.Failed(error, lastKnown))
  }

  private fun sendToBeNamed(location: ZmanimLocation) {
    LocationToAddressConverter.enqueueWork(
      application,
      location,
      LocationToAddressConverter.Actions.RESOLVE_PLACE,
    )
  }
}
