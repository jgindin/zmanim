/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gindin.prayerengine.model.Selection

/**
 * A prayer's [selections], each as its title and a chip for each option, selected when the option
 * is in [chosen] (every option when [chosen] is null). Tapping a chip calls [onChoose] with the
 * options chosen once it is turned on or off. The titles are the book's English, so the bar reads
 * left to right. [inset] keeps the bar clear of the screen's sides; in the text, which has its own
 * margins, it is zero.
 */
@Composable
internal fun SelectionsBar(
  selections: List<Selection>,
  chosen: Set<String>?,
  onChoose: (Set<String>) -> Unit,
  modifier: Modifier = Modifier,
  inset: Dp = 12.dp,
) {
  val all = selections.flatMap { s -> s.options.map { it.id } }
  val current = chosen ?: all.toSet()
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Column(modifier.fillMaxWidth().padding(horizontal = inset, vertical = 4.dp)) {
      for (selection in selections) {
        Text(
          selection.title,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          for (option in selection.options) {
            val on = option.id in current
            FilterChip(
              selected = on,
              onClick = { onChoose(if (on) current - option.id else current + option.id) },
              label = { Text(option.title) },
            )
          }
        }
      }
    }
  }
}
