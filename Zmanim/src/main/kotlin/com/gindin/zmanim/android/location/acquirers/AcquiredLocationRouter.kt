/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.acquirers

import android.app.Application
import com.gindin.zmanim.android.di.AppScope
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter
import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanim.android.location.store.LocationSnapshot
import com.gindin.zmanim.android.location.store.LocationStore
import com.gindin.zmanlib.location.ZmanimLocation
import me.tatarka.inject.annotations.Inject

/**
 * Takes what an acquirer found to where it goes next. A named location is the request's answer. A
 * location without a name (a device fix, entered coordinates, a typed place) goes to the place
 * namer first, with the number of the request it answers, which publishes the answer once it has
 * named the fix or found the place.
 */
@AppScope
@Inject
class AcquiredLocationRouter(
  private val application: Application,
  private val store: LocationStore,
) {

  // The snapshot the last kept place was sent to be named for. While the store still holds it,
  //  that lookup has no answer yet, and quick resumes do not send the place again. Each answer to
  //  it, even the same error, is a new snapshot, since a location error equals only itself.
  private var lookupSentFor: LocationSnapshot? = null

  fun acquired(location: ZmanimLocation) {
    if (location.isResolved()) {
      store.publishFirst(LocationAnswer.Found(location))
    } else {
      sendToBeNamed(location, store.state.value.request)
    }
  }

  /**
   * Takes a location the app already had, such as the one a screen kept, to where it goes next. A
   * named one is the answer to a request of its own. One still to be named, such as a typed place
   * that was not found, is sent to be named again without beginning a request, so the screen does
   * not show that it is looking for the location; its answer replaces the current one. While a
   * request waits for its answer, which is newer, or while an earlier lookup of a kept place has no
   * answer, the location is dropped. Called on the main thread.
   */
  fun known(location: ZmanimLocation) {
    if (location.isResolved()) {
      store.publishKnown(LocationAnswer.Found(location))
      return
    }
    val now = store.state.value
    if (!now.waiting && now !== lookupSentFor) {
      lookupSentFor = now
      sendToBeNamed(location, now.request)
    }
  }

  fun notAcquired(error: LocationError, lastKnown: ZmanimLocation?) {
    store.publishFirst(LocationAnswer.Failed(error, lastKnown))
  }

  private fun sendToBeNamed(location: ZmanimLocation, request: Long) {
    LocationToAddressConverter.enqueueWork(
      application,
      location,
      LocationToAddressConverter.Actions.RESOLVE_PLACE,
      request,
    )
  }
}
