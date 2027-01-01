/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp

/**
 * How far the end of a scrolling list keeps clear of the bottom of the screen: past the navigation
 * bar's [inset], and past the screen's rounded bottom corners, which would cut off the corners of
 * whatever is drawn last within their radius. A phone's corners are often larger than the
 * navigation bar's handle, and the bar may be hidden.
 */
@Composable internal fun bottomClearance(inset: Dp): Dp = clearance(inset, bottomCornerRadius())

/** The larger of the navigation bar's [inset] and the screen's bottom [corner] radius. */
internal fun clearance(inset: Dp, corner: Dp): Dp = maxOf(inset, corner)

/**
 * How far the screen's rounded bottom corners reach above the navigation bar's [inset], for what is
 * drawn last in a container that already keeps clear of that inset, such as a drawer's sheet.
 */
@Composable internal fun cornerBeyondInset(inset: Dp): Dp = beyondInset(inset, bottomCornerRadius())

/** How much of the clearance for [inset] and [corner] is left once [inset] is kept clear of. */
internal fun beyondInset(inset: Dp, corner: Dp): Dp = clearance(inset, corner) - inset

/** The radius of the screen's rounded bottom corners, or nothing where Android does not say. */
@Composable
private fun bottomCornerRadius(): Dp {
  val insets = LocalView.current.rootWindowInsets
  val radius =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || insets == null) 0
    else
      listOf(RoundedCorner.POSITION_BOTTOM_LEFT, RoundedCorner.POSITION_BOTTOM_RIGHT).maxOf {
        insets.getRoundedCorner(it)?.radius ?: 0
      }
  return with(LocalDensity.current) { radius.toDp() }
}
