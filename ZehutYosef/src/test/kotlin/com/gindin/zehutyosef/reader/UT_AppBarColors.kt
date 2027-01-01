/*
 * Copyright (c) 2027. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The top bar's colors that each app sets in its resources, as the reader draws them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_AppBarColors {
  private val context: Context = ApplicationProvider.getApplicationContext()

  /** The WCAG contrast ratio of [a] on [b]. */
  private fun contrast(a: Color, b: Color): Float {
    val (lighter, darker) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (lighter + 0.05f) / (darker + 0.05f)
  }

  @Test
  fun theAppsBarContrastsWithThePageAndCarriesItsText() {
    val bar = context.barColors()
    for (theme in ThemeChoice.entries) {
      for (systemDark in listOf(false, true)) {
        val scheme = readerColorScheme(theme, systemDark, bar)
        assertNotEquals("$theme", scheme.background, scheme.primaryContainer)
        for (color in listOf(scheme.onPrimaryContainer, scheme.tertiary)) {
          assertTrue(
            "$theme: $color on ${scheme.primaryContainer}",
            contrast(color, scheme.primaryContainer) >= MIN_CONTRAST,
          )
        }
      }
    }
  }
}

private const val MIN_CONTRAST = 4.5f
