/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Launches the reader in a real process and waits for the first prayer's title to be drawn in the
 * prayer text. The top bar and the contents drawer show the same title, so the match is limited to
 * the prayer list. Location is granted first, so the reader's one-time permission dialog doesn't
 * cover it.
 */
@RunWith(AndroidJUnit4::class)
class ReaderLaunchTest {
  val compose = createAndroidComposeRule<ReaderActivity>()

  @get:Rule
  val rules: RuleChain =
    RuleChain.outerRule(
        GrantPermissionRule.grant(android.Manifest.permission.ACCESS_COARSE_LOCATION)
      )
      .around(compose)

  @Test
  fun showsTheSamplePrayersTitle() {
    val title = hasText("Sample prayer") and hasAnyAncestor(hasTestTag(PRAYER_LIST_TAG))
    compose.waitUntil(timeoutMillis = 30_000) {
      compose.onAllNodes(title).fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNode(title).assertExists()
  }
}
