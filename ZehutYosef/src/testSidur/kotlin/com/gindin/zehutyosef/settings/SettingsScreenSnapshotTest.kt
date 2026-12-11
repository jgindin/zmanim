/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.gindin.zehutyosef.reader.BookRepository
import com.gindin.zehutyosef.reader.ThemeChoice
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Roborazzi goldens of the settings screen's tabs at their defaults, over the sample book's
 * choices.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenSnapshotTest {
  @get:Rule val compose = createComposeRule()

  private fun capture(tab: SettingsTab, name: String) {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val settings =
      ReaderSettings(context.getSharedPreferences("snapshot-settings", Context.MODE_PRIVATE))
    settings.setTheme(ThemeChoice.LIGHT)
    compose.setContent { SettingsScreen(settings, BookRepository(context.assets).choices()) {} }
    if (tab != SettingsTab.APPEARANCE) {
      compose.onNodeWithText(context.getString(tab.title)).performClick()
    }
    compose.onRoot().captureRoboImage("screenshots/$name.png")
  }

  @Test fun appearanceTab() = capture(SettingsTab.APPEARANCE, "settings-screen")

  @Test fun prayerTab() = capture(SettingsTab.PRAYER, "settings-prayer")

  @Test fun screenTab() = capture(SettingsTab.SCREEN, "settings-screen-tab")
}
