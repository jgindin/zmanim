/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import com.gindin.zmanim.android.di.AppComponent
import com.gindin.zmanim.android.di.MainLooperDelayComponent
import com.gindin.zmanim.android.di.create

/** The app with [MainLooperDelayComponent] for its graph, for tests that keep the dialog's time. */
class MainLooperDelayApplication : ZmanimApplication() {

  override fun createComponent(): AppComponent = MainLooperDelayComponent::class.create(this)
}
