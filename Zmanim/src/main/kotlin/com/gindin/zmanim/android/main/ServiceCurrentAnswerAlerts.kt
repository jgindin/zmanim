/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import com.gindin.zmanim.android.service.ZmanimService
import me.tatarka.inject.annotations.Inject

/**
 * The [CurrentAnswerAlerts] that asks [ZmanimService] to schedule the alerts, so the work keeps the
 * process alive while it runs.
 */
@Inject
class ServiceCurrentAnswerAlerts(private val context: Context) : CurrentAnswerAlerts {

  override fun schedule() {
    ZmanimService.enqueueWork(
      context,
      ZmanimService.Actions.SCHEDULE_FROM_CURRENT_LOCATION,
      false,
    )
  }
}
