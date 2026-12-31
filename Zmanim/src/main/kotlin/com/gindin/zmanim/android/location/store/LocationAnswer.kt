/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location.store

import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanlib.location.ZmanimLocation

/** What a request for the location came to. */
sealed interface LocationAnswer {

  /** The location, named. */
  data class Found(val location: ZmanimLocation) : LocationAnswer

  /**
   * No location: [error] is what the screens tell the user, and [lastKnown] is a location from an
   * earlier run (or the place that could not be found), if there is one.
   */
  data class Failed(val error: LocationError, val lastKnown: ZmanimLocation?) : LocationAnswer
}
