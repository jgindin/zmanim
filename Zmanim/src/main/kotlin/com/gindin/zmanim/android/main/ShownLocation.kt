/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanim.android.location.store.LocationAnswer
import com.gindin.zmanlib.location.ZmanimLocation

/**
 * The place the main screen shows after [answer], given the [shown] one: a found place replaces it,
 * and a failure (or no answer yet) keeps it, so a failed request never takes away a day the user
 * was looking at, nor shows the place that failed.
 */
internal fun shownLocationAfter(shown: ZmanimLocation?, answer: LocationAnswer?): ZmanimLocation? =
  (answer as? LocationAnswer.Found)?.location ?: shown
