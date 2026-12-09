/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/** How the reader marks a note: a marker in the text, or the note's text inline. */
enum class NoteStyle {
  MARKER,
  INLINE,
}

/** Which colors the reader uses. */
enum class ThemeChoice {
  SYSTEM,
  LIGHT,
  DARK,
  SEPIA,
}

/** What the reader's user can change about how the text looks. */
data class ReaderStyle(
  val textScale: Float = 1f,
  val noteStyle: NoteStyle = NoteStyle.MARKER,
  val theme: ThemeChoice = ThemeChoice.SYSTEM,
)

/**
 * The reader's Hebrew typeface, defined only here. It is the platform serif until the font to
 * bundle (Taamey Frank CLM or Shlomo) is chosen by reading the real text on a phone.
 */
val HebrewFontFamily: FontFamily = FontFamily.Serif

/**
 * The three colors the reader paints with; every theme's Material color scheme is built from one.
 */
private data class Palette(val background: Color, val text: Color, val muted: Color)

private val LightPalette = Palette(Color(0xFFFFFFFF), Color(0xFF1B1B1B), Color(0xFF666666))
private val DarkPalette = Palette(Color(0xFF303030), Color(0xFFE6E6E6), Color(0xFFA0A0A0))
private val SepiaPalette = Palette(Color(0xFFF4ECD8), Color(0xFF3B2F1E), Color(0xFF7A6A52))

/**
 * The Material color scheme for [theme]; [systemDark] settles [ThemeChoice.SYSTEM]. The palette's
 * background is every surface role, including the containers that bottom sheets and drawers draw
 * with, so those match the page behind them. Its text is the primary and inverse-surface color, so
 * text buttons and snackbars use reader colors. Sepia is a light scheme.
 */
fun readerColorScheme(theme: ThemeChoice, systemDark: Boolean): ColorScheme =
  when (theme) {
    ThemeChoice.LIGHT -> LightPalette.toScheme(dark = false)
    ThemeChoice.DARK -> DarkPalette.toScheme(dark = true)
    ThemeChoice.SEPIA -> SepiaPalette.toScheme(dark = false)
    ThemeChoice.SYSTEM ->
      if (systemDark) DarkPalette.toScheme(dark = true) else LightPalette.toScheme(dark = false)
  }

private fun Palette.toScheme(dark: Boolean): ColorScheme {
  val base = if (dark) darkColorScheme() else lightColorScheme()
  return base.copy(
    background = background,
    onBackground = text,
    surface = background,
    onSurface = text,
    onSurfaceVariant = muted,
    primary = text,
    onPrimary = background,
    inverseSurface = text,
    inverseOnSurface = background,
    inversePrimary = muted,
    surfaceContainerLowest = background,
    surfaceContainerLow = background,
    surfaceContainer = background,
    surfaceContainerHigh = background,
    surfaceContainerHighest = background,
  )
}

/**
 * Makes Material components and [content] take their colors from [theme]: the reader's curated
 * schemes, never the wallpaper's dynamic colors. [ThemeChoice.SYSTEM] follows the system's dark
 * setting. Text with no color of its own is drawn in the theme's text color.
 */
@Composable
fun ReaderTheme(theme: ThemeChoice, content: @Composable () -> Unit) {
  val plainTextStyle = LocalTextStyle.current
  val scheme = readerColorScheme(theme, isSystemInDarkTheme())
  MaterialTheme(colorScheme = scheme) {
    // The reader sets every size and weight it draws itself, so text starts from the style in
    // effect outside the theme, not the Material body style, whose letter spacing and line height
    // would change its layout.
    CompositionLocalProvider(
      LocalTextStyle provides plainTextStyle,
      LocalContentColor provides scheme.onBackground,
      content = content,
    )
  }
}
