/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanlib.location.ZmanimLocation

/** What the main screen is told about each request for the location: its start and its answer. */
interface LocationSignals {

  /** A request for the location began. */
  fun requestStarted()

  /** The request was answered with [location]. */
  fun found(location: ZmanimLocation)

  /**
   * The request failed with [error]; [lastKnown] is a location from an earlier run (or the place
   * that could not be found), if there is one.
   */
  fun failed(error: LocationError, lastKnown: ZmanimLocation?)
}
