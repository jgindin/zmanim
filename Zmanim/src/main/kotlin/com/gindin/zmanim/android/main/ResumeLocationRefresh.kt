/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanim.android.location.acquirers.AcquiredLocationRouter
import com.gindin.zmanlib.location.ZmanimLocation
import me.tatarka.inject.annotations.Inject

/** Asks for the alerts to be scheduled from the location answer the app holds now. */
fun interface CurrentAnswerAlerts {
  fun schedule()
}

/**
 * Brings the app up to date from the location a resumed screen kept, without looking for a new one:
 * the kept location goes to the store through [AcquiredLocationRouter.known], and then the alerts
 * are scheduled from the store's answer.
 */
@Inject
class ResumeLocationRefresh(
  private val router: AcquiredLocationRouter,
  private val alerts: CurrentAnswerAlerts,
) {

  fun refresh(kept: ZmanimLocation) {
    router.known(kept)
    alerts.schedule()
  }
}
