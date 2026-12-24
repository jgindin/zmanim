/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanlib.zman.Zman

/** One entry in the main screen's list for a day. */
sealed interface DayItem {

  /**
   * A zman, the one the user chose for its kind, and its [time], or null while it is calculated.
   */
  data class ZmanItem(val zman: Zman, val time: String?) : DayItem
}
