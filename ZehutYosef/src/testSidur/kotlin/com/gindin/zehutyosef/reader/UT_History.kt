/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class UT_History {
  @Test
  fun theHistoryKeepsTheMostRecentPrayersLeft() {
    val history = mutableListOf<String>()
    repeat(MAX_HISTORY + 2) { history.addLeft("p$it") }

    assertEquals(MAX_HISTORY, history.size)
    assertEquals("p2", history.first())
    assertEquals("p${MAX_HISTORY + 1}", history.last())
  }
}
