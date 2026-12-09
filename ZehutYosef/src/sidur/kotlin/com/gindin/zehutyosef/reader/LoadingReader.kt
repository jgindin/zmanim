/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gindin.zehutyosef.R

/** What the reader shows until the book is read: its title bar and a progress indicator. */
@Composable
internal fun LoadingReader(style: ReaderStyle) {
  ReaderTheme(style.theme) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
      Text(
        stringResource(R.string.app_name),
        Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp),
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
      Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
  }
}
