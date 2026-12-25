/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import com.gindin.zmanim.android.service.ZmanimService
import me.tatarka.inject.annotations.Inject

/**
 * The [LocationRefresher] that asks [ZmanimService] to find the location, so the work keeps the
 * process alive while it looks for a fix.
 */
@Inject
class ServiceLocationRefresher(private val context: Context) : LocationRefresher {

  override fun refresh() {
    ZmanimService.enqueueWork(context, ZmanimService.Actions.FIND_LOCATION, true)
  }
}
