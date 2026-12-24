/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import kotlinx.coroutines.flow.Flow

/** Tells when a setting that the day's items follow changes: a zman choice, or showing seconds. */
interface ItemSettingsChanges {

  /** Emits once for each change, while collected. */
  val changes: Flow<Unit>
}
