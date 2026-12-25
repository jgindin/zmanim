/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.di

import android.content.Context
import com.gindin.zmanim.android.ZmanimApplication

/**
 * How code that Android creates (activities, services, receivers) reaches the [AppComponent].
 *
 * The graph itself is an ordinary kotlin-inject `@Component`: its classes are `@Inject` and get
 * what they need through their constructors, and [AppComponent] `@Provides` the rest. Android,
 * though, creates its own components through their no-argument constructors, so the graph cannot
 * inject them, and kotlin-inject has no counterpart to Hilt's `@AndroidEntryPoint` that fills in an
 * object after Android makes it. Each such entry point therefore fetches the one graph that
 * [ZmanimApplication] builds, reads the one thing it needs from it (a ViewModel factory, the
 * location store, the alert scheduling), and everything below it is constructor-injected again.
 *
 * [from] keeps the cast to [ZmanimApplication] in one place. The cast is safe because the manifest
 * names that class as the application; Java callers use `AppGraph.from(context)`. Code that the
 * graph can build is put in the graph instead of calling this.
 */
object AppGraph {

  /** The [AppComponent] of the application that [context] belongs to. */
  @JvmStatic
  fun from(context: Context): AppComponent =
    (context.applicationContext as ZmanimApplication).component
}
