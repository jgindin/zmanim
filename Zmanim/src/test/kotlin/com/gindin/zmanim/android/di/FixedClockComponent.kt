/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.di

import android.app.Application
import java.time.Clock
import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides

/** The app's graph with [fixed] in place of the system clock. */
@AppScope
@Component
abstract class FixedClockComponent(application: Application, private val fixed: Clock) :
  AppComponent(application) {

  @Provides override fun systemClock(): Clock = fixed
}
