/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.bookmarks.BOOKMARKS_FILE
import com.gindin.zehutyosef.bookmarks.BookmarkStore
import com.gindin.zehutyosef.day.LOCATION_PERMISSION
import com.gindin.zehutyosef.day.deviceLocation
import com.gindin.zehutyosef.day.shouldAskForLocation
import com.gindin.zmanim.android.location.acquirers.PlayServicesFusedClient
import java.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The siddur reader: shows the day's prayer, resolved by the rules for the Hebrew day. */
class ReaderActivity : ComponentActivity() {
  private val viewModel: ReaderViewModel by viewModels {
    viewModelFactory {
      initializer {
        ReaderViewModel(
          BookRepository(assets),
          Clock.systemDefaultZone(),
          deviceLocation(applicationContext),
          // The preferences are kept in memory, at their defaults.
          InMemoryReaderPreferences(),
        )
      }
    }
  }

  // With a denial the day is worked out from the clock alone; a grant gives the day another try
  //  with the location.
  private val askForLocation =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) viewModel.refreshLocation()
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    askForLocationOnce()
    val bookmarks = BookmarkStore(getSharedPreferences(BOOKMARKS_FILE, MODE_PRIVATE))
    refreshWhileStarted()
    setContent {
      val shown by viewModel.state.collectAsState()
      val failed by viewModel.failed.collectAsState()
      if (shown == null) {
        if (failed) LoadFailed() else LoadingReader(ReaderStyle())
      }
      shown?.let { state ->
        ReaderScreen(
          book = state.book,
          prayer = state.prayer,
          style = state.style,
          bookmarks = bookmarks,
          onOpenPrayer = { id, _ -> viewModel.openPrayer(id) },
          day = state.day,
          chosenDate = state.chosenDate,
          onChooseDate = viewModel::chooseDate,
        )
      }
    }
  }

  // The day is worked out again, with a new look at the location, each time the reader comes to the
  //  foreground, and then once a minute while it is (from the location last found), so a sunset or
  //  the fallback hour that passes while it is open is seen. A check that finds the same day
  //  changes nothing on screen.
  private fun refreshWhileStarted() {
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.refreshLocation()
        while (true) {
          delay(REFRESH_INTERVAL)
          viewModel.refresh()
        }
      }
    }
  }

  // The platform dialog is shown once; after a denial the app does not ask again.
  private fun askForLocationOnce() {
    val prefs = getSharedPreferences(LOCATION_PREFS, MODE_PRIVATE)
    val grant = PlayServicesFusedClient.grantOf(this)
    if (shouldAskForLocation(grant, prefs.getBoolean(ASKED_FOR_LOCATION, false))) {
      prefs.edit().putBoolean(ASKED_FOR_LOCATION, true).apply()
      askForLocation.launch(LOCATION_PERMISSION)
    }
  }
}

private val REFRESH_INTERVAL = 1.minutes
private const val LOCATION_PREFS = "location_permission"
private const val ASKED_FOR_LOCATION = "asked"

/** What the reader says when the book cannot be read. */
@Composable
private fun LoadFailed() {
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text(stringResource(R.string.reader_load_failed), Modifier.padding(24.dp))
  }
}
