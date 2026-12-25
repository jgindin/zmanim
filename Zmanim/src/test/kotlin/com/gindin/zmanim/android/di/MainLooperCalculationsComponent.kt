/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.di

import android.app.Application
import com.gindin.zmanim.android.main.CalculationDispatcher
import kotlinx.coroutines.Dispatchers
import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides

/**
 * The app's graph with the main screen's zmanim worked out on the main looper, which a Robolectric
 * test runs to the end when it idles it, in place of a background thread.
 */
@AppScope
@Component
abstract class MainLooperCalculationsComponent(application: Application) :
  AppComponent(application) {

  @Provides override fun calculationDispatcher(): CalculationDispatcher = Dispatchers.Main
}
