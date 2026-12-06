/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Material color scheme the reader builds for each theme. */
class UT_ReaderColorScheme {
  private val light = Triple(Color(0xFFFFFFFF), Color(0xFF1B1B1B), Color(0xFF666666))
  private val dark = Triple(Color(0xFF121212), Color(0xFFE6E6E6), Color(0xFFA0A0A0))
  private val sepia = Triple(Color(0xFFF4ECD8), Color(0xFF3B2F1E), Color(0xFF7A6A52))

  private fun check(scheme: ColorScheme, palette: Triple<Color, Color, Color>) {
    val (background, text, muted) = palette
    assertEquals(background, scheme.background)
    assertEquals(background, scheme.surface)
    assertEquals(background, scheme.surfaceContainerLowest)
    assertEquals(background, scheme.surfaceContainerLow)
    assertEquals(background, scheme.surfaceContainer)
    assertEquals(background, scheme.surfaceContainerHigh)
    assertEquals(background, scheme.surfaceContainerHighest)
    assertEquals(text, scheme.onBackground)
    assertEquals(text, scheme.onSurface)
    assertEquals(muted, scheme.onSurfaceVariant)
    assertEquals(text, scheme.primary)
    assertEquals(background, scheme.onPrimary)
    assertEquals(text, scheme.inverseSurface)
    assertEquals(background, scheme.inverseOnSurface)
    assertEquals(muted, scheme.inversePrimary)
  }

  @Test fun lightIsTheLightPalette() = check(readerColorScheme(ThemeChoice.LIGHT, true), light)

  @Test fun darkIsTheDarkPalette() = check(readerColorScheme(ThemeChoice.DARK, false), dark)

  @Test fun sepiaIsTheSepiaPalette() = check(readerColorScheme(ThemeChoice.SEPIA, true), sepia)

  @Test
  fun systemFollowsTheSystemSetting() {
    check(readerColorScheme(ThemeChoice.SYSTEM, false), light)
    check(readerColorScheme(ThemeChoice.SYSTEM, true), dark)
  }
}
