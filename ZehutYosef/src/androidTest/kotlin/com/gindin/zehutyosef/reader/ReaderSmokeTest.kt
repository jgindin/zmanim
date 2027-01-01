/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.gindin.zehutyosef.R
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Launches the reader in a real process, waits for the first prayer's title to be drawn in the
 * prayer text, opens the contents drawer and jumps to a heading. The top bar and the drawer show
 * the same titles, so the matches are limited to the prayer list or the drawer. Location is granted
 * first, so the reader's one-time permission dialog doesn't cover it.
 */
@RunWith(AndroidJUnit4::class)
class ReaderSmokeTest {
  val compose = createAndroidComposeRule<ReaderActivity>()

  @get:Rule
  val rules: RuleChain =
    RuleChain.outerRule(
        GrantPermissionRule.grant(android.Manifest.permission.ACCESS_COARSE_LOCATION)
      )
      .around(compose)

  private fun inList(text: String) = hasText(text) and hasAnyAncestor(hasTestTag(PRAYER_LIST_TAG))

  private fun inDrawer(text: String) = hasText(text) and hasAnyAncestor(hasTestTag(DRAWER_TAG))

  private fun waitFor(matcher: SemanticsMatcher) {
    compose.waitUntil(timeoutMillis = 30_000) {
      compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }
  }

  @Test
  fun showsTheSamplePrayersTitle() {
    waitFor(inList("Sample prayer"))
    compose.onNode(inList("Sample prayer")).assertExists()
  }

  // The drawer's content stays composed while the drawer is closed, off screen, so what counts is
  //  whether a row is on screen.
  private fun waitUntilDisplayed(matcher: SemanticsMatcher, displayed: Boolean) {
    compose.waitUntil(timeoutMillis = 30_000) {
      val nodes = compose.onAllNodes(matcher).fetchSemanticsNodes()
      nodes.isNotEmpty() && compose.onAllNodes(matcher).onFirst().isDisplayed() == displayed
    }
  }

  @Test
  fun drawerJumpsToAHeading() {
    waitFor(inList("Sample prayer"))
    val contents = compose.activity.getString(R.string.reader_contents_button)
    compose.onAllNodesWithContentDescription(contents).onFirst().performClick()
    waitUntilDisplayed(inDrawer("Sample part one"), displayed = true)
    compose.onAllNodes(inDrawer("Sample part one")).onFirst().performClick()
    waitUntilDisplayed(inDrawer("Sample part one"), displayed = false)
    compose.onNode(inList("Sample part one")).assertIsDisplayed()
  }
}
