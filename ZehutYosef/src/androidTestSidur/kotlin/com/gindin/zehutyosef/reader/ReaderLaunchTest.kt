/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Launches the reader in a real process and waits for the first prayer's title to be drawn. */
@RunWith(AndroidJUnit4::class)
class ReaderLaunchTest {
  @get:Rule val compose = createAndroidComposeRule<ReaderActivity>()

  @Test
  fun showsTheSamplePrayersTitle() {
    compose.waitUntil(timeoutMillis = 30_000) {
      compose.onAllNodesWithText("Sample prayer").fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNodeWithText("Sample prayer").assertExists()
  }
}
