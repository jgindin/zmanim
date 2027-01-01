/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gindin.zehutyosef.About
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.bookmarks.BOOKMARKS_FILE
import com.gindin.zehutyosef.bookmarks.BookmarkStore
import com.gindin.zehutyosef.day.LOCATION_PERMISSION
import com.gindin.zehutyosef.day.LocationRequest
import com.gindin.zehutyosef.day.deviceLocation
import com.gindin.zehutyosef.day.howToAskForLocation
import com.gindin.zehutyosef.day.shouldAskForLocation
import com.gindin.zehutyosef.focus.FOCUS_STATE_FILE
import com.gindin.zehutyosef.focus.FocusController
import com.gindin.zehutyosef.focus.SystemDoNotDisturb
import com.gindin.zehutyosef.settings.READER_SETTINGS_FILE
import com.gindin.zehutyosef.settings.ReaderSettings
import com.gindin.zehutyosef.settings.SettingsScreen
import com.gindin.zehutyosef.settings.carryLegacySettings
import com.gindin.zmanim.android.location.acquirers.LocationGrant
import com.gindin.zmanim.android.location.acquirers.PlayServicesFusedClient
import java.time.Clock
import kotlinx.coroutines.launch

/** The siddur reader: shows the day's prayer, resolved by the rules for the Hebrew day. */
class ReaderActivity : ComponentActivity() {
  private val settings by lazy {
    ReaderSettings.of(getSharedPreferences(READER_SETTINGS_FILE, MODE_PRIVATE))
  }

  private val doNotDisturb by lazy {
    SystemDoNotDisturb(this, getSharedPreferences(FOCUS_STATE_FILE, MODE_PRIVATE))
  }
  private val focus by lazy {
    FocusController(doNotDisturb, getSharedPreferences(FOCUS_STATE_FILE, MODE_PRIVATE))
  }

  private val viewModel: ReaderViewModel by viewModels {
    viewModelFactory {
      initializer {
        ReaderViewModel(
          BookRepository(assets),
          Clock.systemDefaultZone(),
          deviceLocation(applicationContext),
          ReaderSettings.of(
            applicationContext.getSharedPreferences(READER_SETTINGS_FILE, MODE_PRIVATE)
          ),
        )
      }
    }
  }

  // Whether the app may use the location, as of the last time the reader was in front.
  private var locationAllowed by mutableStateOf(false)

  // Whether the app has Do Not Disturb access, as of the last time the reader was in front.
  private var doNotDisturbAllowed by mutableStateOf(false)

  // With a denial the day is worked out from the clock alone; a grant gives the day another try
  //  with the location.
  private val askForLocation =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      locationAllowed = granted
      if (granted) viewModel.refreshLocation()
    }

  override fun onResume() {
    super.onResume()
    // The access can be changed in the system settings while the reader is away.
    locationAllowed = PlayServicesFusedClient.grantOf(this) != LocationGrant.NONE
    doNotDisturbAllowed = doNotDisturb.hasAccess
  }

  // Before anything reads the reader's settings: the Bar Mitzvah app's old screens kept its users'
  //  choices under their own keys.
  private fun carryOldSettings() {
    if (resources.getBoolean(R.bool.carries_legacy_settings)) {
      carryLegacySettings(
        getSharedPreferences("${packageName}_preferences", MODE_PRIVATE),
        getSharedPreferences(READER_SETTINGS_FILE, MODE_PRIVATE),
        upgraded = wasUpdated(),
      )
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    carryOldSettings()
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    askForLocationOnce()
    val bookmarks = BookmarkStore(getSharedPreferences(BOOKMARKS_FILE, MODE_PRIVATE))
    refreshWhileStarted()
    keepScreenOnWhileSet()
    focusWhileStarted()
    setContent {
      val shown by viewModel.state.collectAsState()
      val failed by viewModel.failed.collectAsState()
      var inSettings by rememberSaveable { mutableStateOf(false) }
      if (shown == null) {
        if (failed) LoadFailed() else LoadingReader(settings.style.value)
      }
      // The settings lie over the reader, which stays where it was in the prayer.
      SettingsOverlay(
        open = inSettings,
        reader = {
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
              onOpenSettings = { inSettings = true },
              choices = state.choices,
              onPickWording = settings::setWording,
              today = state.today,
              chosen = state.chosen,
              selectionHeadings = state.selectionHeadings,
              onChoose = { viewModel.choose(state.prayer.id, it) },
            )
          }
        },
        overlay = {
          val choices by produceState(emptyList<BookChoice>()) { value = viewModel.bookChoices() }
          BackHandler { inSettings = false }
          SettingsScreen(
            settings,
            choices,
            locationAllowed = locationAllowed,
            onAskForLocation = ::askForLocationAgain,
            doNotDisturbAllowed = doNotDisturbAllowed,
            onAskForDoNotDisturb = {
              startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            },
            onAbout = { About().show(this) },
          ) {
            inSettings = false
          }
        },
      )
    }
  }

  // The screen stays on while the reader is shown, if the user has said so.
  private fun keepScreenOnWhileSet() {
    lifecycleScope.launch { settings.keepScreenOn.collect { window.setKeepScreenOn(it) } }
  }

  // Focus mode, while the reader is in front: the system bars hide (a swipe from the edge shows
  //  them for a moment) and Do Not Disturb is on. Leaving the reader turns Do Not Disturb off; the
  //  bars belong to this window, so they need nothing. Starting again also turns off one left on
  //  by a process Android stopped.
  private fun focusWhileStarted() {
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        try {
          settings.focusMode.collect {
            window.setSystemBarsHidden(it)
            focus.shown(it)
          }
        } finally {
          focus.hidden()
        }
      }
    }
  }

  // The day is worked out again, with a new look at the location, each time the reader comes to the
  //  foreground, and then whenever it can change while the reader is in front: at the boundary or
  //  midnight the day gave, and when the user sets the clock or the time zone changes, which moves
  //  those times. Nothing runs while the reader is in the background.
  private fun refreshWhileStarted() {
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.refreshLocation()
        val clockChanges =
          object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = viewModel.refresh()
          }
        val filter =
          IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
          }
        ContextCompat.registerReceiver(
          this@ReaderActivity,
          clockChanges,
          filter,
          ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        try {
          viewModel.refreshAtEachChange()
        } finally {
          unregisterReceiver(clockChanges)
        }
      }
    }
  }

  // The platform dialog is shown once on its own; after a denial the app asks again only when the
  //  user turns the location setting on.
  private fun askForLocationOnce() {
    val prefs = getSharedPreferences(LOCATION_PREFS, MODE_PRIVATE)
    val grant = PlayServicesFusedClient.grantOf(this)
    if (shouldAskForLocation(grant, prefs.getBoolean(ASKED_FOR_LOCATION, false))) {
      prefs.edit().putBoolean(ASKED_FOR_LOCATION, true).apply()
      askForLocation.launch(LOCATION_PERMISSION)
    }
  }

  // The user turned the location setting on without access: the platform dialog when it will still
  //  be shown, and otherwise the app's page in the system settings.
  private fun askForLocationAgain() {
    val prefs = getSharedPreferences(LOCATION_PREFS, MODE_PRIVATE)
    val how =
      howToAskForLocation(
        alreadyAsked = prefs.getBoolean(ASKED_FOR_LOCATION, false),
        showRationale = shouldShowRequestPermissionRationale(LOCATION_PERMISSION),
      )
    when (how) {
      LocationRequest.DIALOG -> {
        prefs.edit().putBoolean(ASKED_FOR_LOCATION, true).apply()
        askForLocation.launch(LOCATION_PERMISSION)
      }
      LocationRequest.APP_SETTINGS ->
        startActivity(
          Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
          )
        )
    }
  }
}

/** Keeps the screen on while this window is shown, or lets it sleep again. */
internal fun Window.setKeepScreenOn(keep: Boolean) {
  if (keep) addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
  else clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
}

/** Whether this install was an update over an earlier version, rather than a new install. */
private fun Context.wasUpdated(): Boolean {
  val info =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
      @Suppress("DEPRECATION") // The flags overload is API 33+.
      packageManager.getPackageInfo(packageName, 0)
    }
  return info.firstInstallTime < info.lastUpdateTime
}

/** Hides the status and navigation bars of this window, or shows them again. */
internal fun Window.setSystemBarsHidden(hidden: Boolean) {
  val controller = WindowCompat.getInsetsController(this, decorView)
  if (hidden) {
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  } else {
    controller.show(WindowInsetsCompat.Type.systemBars())
  }
}

private const val LOCATION_PREFS = "location_permission"
private const val ASKED_FOR_LOCATION = "asked"

/** What the reader says when the book cannot be read. */
@Composable
private fun LoadFailed() {
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text(stringResource(R.string.reader_load_failed), Modifier.padding(24.dp))
  }
}
