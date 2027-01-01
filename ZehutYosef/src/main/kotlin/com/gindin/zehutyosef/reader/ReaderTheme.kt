/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.gindin.zehutyosef.R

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

/**
 * The Hebrew typefaces the reader offers, each bundled under `assets/fonts`. [sizeFactor] is
 * applied to every size the reader draws in that face, so the faces look about equally large at the
 * same text scale. The Taamey faces are the measure (1). Shlomo's letters are about 26% taller and
 * 33% wider than Taamey Frank's at the same size (letter-body height 0.705 em against 0.558 em,
 * advance width 0.578 em against 0.433 em, measured on the font files), so 0.78 brings its letter
 * height level with Taamey Frank's and its width a little past it.
 */
enum class ReaderFont(val displayName: String, val assetPath: String, val sizeFactor: Float) {
  TAAMEY_FRANK("Taamey Frank CLM", "fonts/TaameyFrankCLM-Medium.ttf", 1f),
  TAAMEY_DAVID("Taamey David CLM", "fonts/TaameyDavidCLM-Medium.ttf", 1f),
  TAAMEY_ASHKENAZ("Taamey Ashkenaz", "fonts/TaameyAshkenaz-Medium.ttf", 1f),
  SHLOMO("Shlomo", "fonts/Shlomo.ttf", SHLOMO_SIZE_FACTOR),
}

private const val SHLOMO_SIZE_FACTOR = 0.78f

/** What the reader's user can change about how the text looks. */
data class ReaderStyle(
  val textScale: Float = 1f,
  val noteStyle: NoteStyle = NoteStyle.MARKER,
  val theme: ThemeChoice = ThemeChoice.SYSTEM,
  val font: ReaderFont = ReaderFont.TAAMEY_FRANK,
)

/** What a size in sp is multiplied by: the user's text scale and the font's own size factor. */
internal val ReaderStyle.scale: Float
  get() = textScale * font.sizeFactor

/** The font family for [font], read from the app's assets once and kept while [font] is. */
@Composable
internal fun rememberFontFamily(font: ReaderFont): FontFamily {
  val assets = LocalContext.current.assets
  return remember(font, assets) { FontFamily(Font(font.assetPath, assets)) }
}

/**
 * The colors the reader paints with; every theme's Material color scheme is built from one. [bar]
 * is the top bar's background, set apart from the page, and [accent] marks a date other than today.
 */
private data class Palette(
  val background: Color,
  val text: Color,
  val muted: Color,
  val bar: Color,
  val accent: Color,
)

private val LightPalette =
  Palette(
    Color(0xFFFFFFFF),
    Color(0xFF1B1B1B),
    Color(0xFF666666),
    Color(0xFFE8E8E8),
    Color(0xFF1A56A8),
  )
private val DarkPalette =
  Palette(
    Color(0xFF303030),
    Color(0xFFE6E6E6),
    Color(0xFFA0A0A0),
    Color(0xFF404040),
    Color(0xFF9CC3F5),
  )
private val SepiaPalette =
  Palette(
    Color(0xFFF4ECD8),
    Color(0xFF3B2F1E),
    Color(0xFF7A6A52),
    Color(0xFFE6DABF),
    Color(0xFF8A4B14),
  )

/**
 * The top bar's background in each theme. An app sets its own in its resources (`reader_bar_light`,
 * `reader_bar_dark`, `reader_bar_sepia`; see [barColors]); [Default] is the reader's own, a shade
 * apart from each theme's page.
 */
data class BarColors(val light: Color, val dark: Color, val sepia: Color) {
  companion object {
    val Default = BarColors(LightPalette.bar, DarkPalette.bar, SepiaPalette.bar)
  }
}

/** The top bar's colors this app sets in its resources. */
fun Context.barColors(): BarColors =
  BarColors(
    Color(getColor(R.color.reader_bar_light)),
    Color(getColor(R.color.reader_bar_dark)),
    Color(getColor(R.color.reader_bar_sepia)),
  )

/**
 * The Material color scheme for [theme]; [systemDark] settles [ThemeChoice.SYSTEM]. The palette's
 * background is every surface role, including the containers that bottom sheets and drawers draw
 * with, so those match the page behind them. Its text is the primary and inverse-surface color, so
 * text buttons and snackbars use reader colors. The bar is the primary container, with the text on
 * it, and the accent is the tertiary color; [bar] gives the bar's color in each theme. Sepia is a
 * light scheme.
 */
fun readerColorScheme(
  theme: ThemeChoice,
  systemDark: Boolean,
  bar: BarColors = BarColors.Default,
): ColorScheme {
  val light = LightPalette.copy(bar = bar.light)
  val dark = DarkPalette.copy(bar = bar.dark)
  return when (theme) {
    ThemeChoice.LIGHT -> light.toScheme(dark = false)
    ThemeChoice.DARK -> dark.toScheme(dark = true)
    ThemeChoice.SEPIA -> SepiaPalette.copy(bar = bar.sepia).toScheme(dark = false)
    ThemeChoice.SYSTEM ->
      if (systemDark) dark.toScheme(dark = true) else light.toScheme(dark = false)
  }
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
    primaryContainer = bar,
    onPrimaryContainer = text,
    tertiary = accent,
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
  val context = LocalContext.current
  val bar = remember(context) { context.barColors() }
  val scheme = readerColorScheme(theme, isSystemInDarkTheme(), bar)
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
