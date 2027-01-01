/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * Draws [overlay] over [reader] while [open]. The reader stays composed, so it keeps its place in
 * the prayer, but a screen reader must not reach it beneath the overlay, so it is taken out of the
 * accessibility tree until the overlay closes.
 */
@Composable
internal fun SettingsOverlay(
  open: Boolean,
  reader: @Composable () -> Unit,
  overlay: @Composable () -> Unit,
) {
  Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().then(if (open) Modifier.clearAndSetSemantics {} else Modifier)) {
      reader()
    }
    if (open) overlay()
  }
}
