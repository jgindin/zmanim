/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Material color scheme the reader builds for each theme. */
class UT_ReaderColorScheme {
  private val light = Triple(Color(0xFFFFFFFF), Color(0xFF1B1B1B), Color(0xFF666666))
  private val dark = Triple(Color(0xFF303030), Color(0xFFE6E6E6), Color(0xFFA0A0A0))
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

  /** The WCAG contrast ratio of [a] on [b]. */
  private fun contrast(a: Color, b: Color): Float {
    val (lighter, darker) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (lighter + 0.05f) / (darker + 0.05f)
  }

  @Test
  fun barContrastsWithThePageAndCarriesItsText() {
    val schemes =
      ThemeChoice.entries.flatMap { theme ->
        listOf(readerColorScheme(theme, false), readerColorScheme(theme, true))
      }
    for (scheme in schemes) {
      val bar = scheme.primaryContainer
      assertNotEquals(scheme.background, bar)
      for (color in listOf(scheme.onPrimaryContainer, scheme.tertiary)) {
        assertTrue("$color on $bar", contrast(color, bar) >= MIN_CONTRAST)
      }
    }
  }

  @Test
  fun theDefaultBarIsUnchanged() {
    assertEquals(Color(0xFFE8E8E8), readerColorScheme(ThemeChoice.LIGHT, false).primaryContainer)
    assertEquals(Color(0xFF404040), readerColorScheme(ThemeChoice.DARK, false).primaryContainer)
    assertEquals(Color(0xFFE6DABF), readerColorScheme(ThemeChoice.SEPIA, false).primaryContainer)
  }

  @Test
  fun anAppsBarIsUsed() {
    val bar = BarColors(Color(0xFFE1D8F1), Color(0xFF512DA8), Color(0xFFE1D8F2))

    assertEquals(bar.light, readerColorScheme(ThemeChoice.LIGHT, false, bar).primaryContainer)
    assertEquals(bar.dark, readerColorScheme(ThemeChoice.DARK, false, bar).primaryContainer)
    assertEquals(bar.sepia, readerColorScheme(ThemeChoice.SEPIA, false, bar).primaryContainer)
    assertEquals(bar.dark, readerColorScheme(ThemeChoice.SYSTEM, true, bar).primaryContainer)
    assertEquals(bar.light, readerColorScheme(ThemeChoice.SYSTEM, false, bar).primaryContainer)
    check(readerColorScheme(ThemeChoice.DARK, false, bar), dark)
  }

  @Test
  fun systemFollowsTheSystemSetting() {
    check(readerColorScheme(ThemeChoice.SYSTEM, false), light)
    check(readerColorScheme(ThemeChoice.SYSTEM, true), dark)
  }
}

private const val MIN_CONTRAST = 4.5f
