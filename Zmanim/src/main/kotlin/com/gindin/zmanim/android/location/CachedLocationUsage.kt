/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location

/** Whether a location request may answer with a recent fix the device already has. */
enum class CachedLocationUsage {

  /** A recent fix is a good answer; a fresh one is asked for only when there is none. */
  PREFER,

  /** Only a fresh fix will do. */
  NEVER,
}
