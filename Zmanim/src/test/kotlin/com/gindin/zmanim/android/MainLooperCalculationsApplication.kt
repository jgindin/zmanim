/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import com.gindin.zmanim.android.di.AppComponent
import com.gindin.zmanim.android.di.MainLooperCalculationsComponent
import com.gindin.zmanim.android.di.create

/** The app with [MainLooperCalculationsComponent] for its graph, for tests that draw the zmanim. */
class MainLooperCalculationsApplication : ZmanimApplication() {

  override fun createComponent(): AppComponent = MainLooperCalculationsComponent::class.create(this)
}
