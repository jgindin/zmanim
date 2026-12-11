/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.Custom
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.reader.BookChoice
import com.gindin.zehutyosef.reader.NoteStyle
import com.gindin.zehutyosef.reader.ReaderFont
import com.gindin.zehutyosef.reader.ReaderTheme
import com.gindin.zehutyosef.reader.ThemeChoice
import com.gindin.zehutyosef.reader.appendRuns
import com.gindin.zehutyosef.reader.rememberFontFamily
import kotlin.math.roundToInt

/** The test tag of a wording choice's group of options in the settings screen. */
internal fun wordingTag(choiceId: String) = "wording-$choiceId"

/** The test tag of one option of a wording choice. */
internal fun wordingOptionTag(choiceId: String, optionId: String) = "wording-$choiceId-$optionId"

/** The test tag of the settings screen's list. */
internal const val SETTINGS_LIST_TAG = "settings-list"

/** The test tag of the text size slider. */
internal const val TEXT_SIZE_TAG = "settings-text-size"

private const val SCALE_STEP_PERCENT = 5
private const val PERCENT = 100
private const val SCALE_STEPS =
  ((MAX_TEXT_SCALE - MIN_TEXT_SCALE) * PERCENT / SCALE_STEP_PERCENT).toInt() - 1

/**
 * The reader's settings as a plain Material 3 list; each change goes to [settings] at once, which
 * the reader shows as it happens. [choices] are the book's wording choices. [locationAllowed] is
 * whether the app may use the device's location; when it may not, the location setting reads off
 * and turning it on calls [onAskForLocation]. [doNotDisturbAllowed] is whether the app has Do Not
 * Disturb access; when it has not, turning focus mode on explains why it is needed and, if the user
 * goes on, calls [onAskForDoNotDisturb]. [onBack] leaves the screen.
 */
@Composable
fun SettingsScreen(
  settings: ReaderSettings,
  choices: List<BookChoice>,
  locationAllowed: Boolean = true,
  onAskForLocation: () -> Unit = {},
  doNotDisturbAllowed: Boolean = true,
  onAskForDoNotDisturb: () -> Unit = {},
  onBack: () -> Unit,
) {
  val style by settings.style.collectAsState()
  ReaderTheme(style.theme) {
    Column(
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        // The screen can lie over another; a tap that no row takes must not reach it.
        .pointerInput(Unit) { detectTapGestures {} }
    ) {
      SettingsTopBar(onBack)
      LazyColumn(Modifier.fillMaxSize().testTag(SETTINGS_LIST_TAG)) {
        item { CustomSection(settings) }
        item { NotesSection(settings) }
        item { ThemeSection(settings) }
        item { FontSection(settings) }
        item { TextSizeSection(settings) }
        item {
          ToggleSection(
            settings,
            locationAllowed,
            onAskForLocation,
            doNotDisturbAllowed,
            onAskForDoNotDisturb,
          )
        }
        wordingSection(settings, choices)
      }
    }
  }
}

@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().statusBarsPadding(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val backLabel = stringResource(R.string.settings_back)
    TextButton(onClick = onBack) {
      Text("←", Modifier.semantics { contentDescription = backLabel })
    }
    Text(
      stringResource(R.string.settings_title),
      fontWeight = FontWeight.Bold,
      style = MaterialTheme.typography.titleLarge,
    )
  }
}

@Composable
private fun SectionTitle(@StringRes title: Int) {
  Text(
    stringResource(title),
    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    color = MaterialTheme.colorScheme.primary,
    fontWeight = FontWeight.Bold,
  )
}

/** A row with a radio button, for one of the values of a setting. */
@Composable
private fun RadioRow(
  selected: Boolean,
  label: String,
  modifier: Modifier = Modifier,
  fontFamily: FontFamily? = null,
  onClick: () -> Unit,
) {
  Row(
    modifier
      .fillMaxWidth()
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = null)
    Text(
      label,
      Modifier.padding(start = 16.dp),
      fontFamily = fontFamily,
      style = TextStyle(textDirection = TextDirection.Content),
    )
  }
}

@Composable
private fun CustomSection(settings: ReaderSettings) {
  val custom by settings.custom.collectAsState()
  SectionTitle(R.string.settings_custom)
  Custom.entries.forEach {
    RadioRow(it == custom, stringResource(it.labelRes())) { settings.setCustom(it) }
  }
}

@Composable
private fun NotesSection(settings: ReaderSettings) {
  val style by settings.style.collectAsState()
  SectionTitle(R.string.settings_notes)
  NoteStyle.entries.forEach {
    RadioRow(it == style.noteStyle, stringResource(it.labelRes())) { settings.setNoteStyle(it) }
  }
}

@Composable
private fun ThemeSection(settings: ReaderSettings) {
  val style by settings.style.collectAsState()
  SectionTitle(R.string.settings_theme)
  ThemeChoice.entries.forEach {
    RadioRow(it == style.theme, stringResource(it.labelRes())) { settings.setTheme(it) }
  }
}

@Composable
private fun FontSection(settings: ReaderSettings) {
  val style by settings.style.collectAsState()
  SectionTitle(R.string.settings_font)
  ReaderFont.entries.forEach {
    // Each name is set in its own face, so the picker shows what it picks.
    RadioRow(it == style.font, it.displayName, fontFamily = rememberFontFamily(it)) {
      settings.setFont(it)
    }
  }
}

@Composable
private fun TextSizeSection(settings: ReaderSettings) {
  val style by settings.style.collectAsState()
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) { SectionTitle(R.string.settings_text_size) }
    Text(
      stringResource(R.string.settings_text_size_value, (style.textScale * PERCENT).roundToInt())
    )
  }
  val label = stringResource(R.string.settings_text_size)
  val percent =
    stringResource(R.string.settings_text_size_value, (style.textScale * PERCENT).roundToInt())
  Slider(
    value = style.textScale,
    onValueChange = settings::setTextScale,
    valueRange = MIN_TEXT_SCALE..MAX_TEXT_SCALE,
    steps = SCALE_STEPS,
    modifier =
      Modifier.padding(horizontal = 16.dp)
        .testTag(TEXT_SIZE_TAG)
        // The label is the title above the slider and the value is the text beside it; neither is
        //  part of the slider's own node, which a screen reader would otherwise read bare.
        .semantics {
          contentDescription = label
          stateDescription = percent
        },
  )
}

@Composable
private fun ToggleSection(
  settings: ReaderSettings,
  locationAllowed: Boolean,
  onAskForLocation: () -> Unit,
  doNotDisturbAllowed: Boolean,
  onAskForDoNotDisturb: () -> Unit,
) {
  val keepOn by settings.keepScreenOn.collectAsState()
  val focusMode by settings.focusMode.collectAsState()
  var explaining by remember { mutableStateOf(false) }
  val useLocation by settings.useLocation.collectAsState()
  SectionTitle(R.string.settings_screen)
  SwitchRow(stringResource(R.string.settings_keep_screen_on), null, keepOn) {
    settings.setKeepScreenOn(it)
  }
  SwitchRow(
    stringResource(R.string.settings_focus_mode),
    stringResource(
      if (doNotDisturbAllowed) R.string.settings_focus_mode_summary
      else R.string.settings_focus_mode_no_access
    ),
    focusMode,
  ) {
    settings.setFocusMode(it)
    if (it && !doNotDisturbAllowed) explaining = true
  }
  if (explaining) {
    AlertDialog(
      onDismissRequest = { explaining = false },
      title = { Text(stringResource(R.string.focus_access_title)) },
      text = { Text(stringResource(R.string.focus_access_message)) },
      confirmButton = {
        TextButton(
          onClick = {
            explaining = false
            onAskForDoNotDisturb()
          }
        ) {
          Text(stringResource(R.string.focus_access_continue))
        }
      },
      dismissButton = {
        TextButton(onClick = { explaining = false }) {
          Text(stringResource(R.string.focus_access_not_now))
        }
      },
    )
  }
  SectionTitle(R.string.settings_location)
  // Without the access the day cannot follow the location, so the switch reads off whatever is
  //  stored, and turning it on asks for the access.
  SwitchRow(
    stringResource(R.string.settings_use_location),
    stringResource(
      if (locationAllowed) R.string.settings_use_location_summary
      else R.string.settings_use_location_no_access
    ),
    useLocation && locationAllowed,
  ) {
    settings.setUseLocation(it)
    if (it && !locationAllowed) onAskForLocation()
  }
}

@Composable
private fun SwitchRow(
  label: String,
  summary: String?,
  checked: Boolean,
  onChange: (Boolean) -> Unit,
) {
  Row(
    Modifier.fillMaxWidth()
      .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(label)
      if (summary != null) {
        Text(
          summary,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          style = MaterialTheme.typography.bodySmall,
        )
      }
    }
    Switch(checked = checked, onCheckedChange = null)
  }
}

private fun LazyListScope.wordingSection(
  settings: ReaderSettings,
  choices: List<BookChoice>,
) {
  if (choices.isEmpty()) return
  item {
    SectionTitle(R.string.settings_wordings)
    Text(
      stringResource(R.string.settings_wordings_summary),
      Modifier.padding(horizontal = 16.dp),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
  items(choices, key = { "wording:${it.choice.id}" }) { WordingChoice(settings, it) }
}

@Composable
private fun WordingChoice(settings: ReaderSettings, entry: BookChoice) {
  val wordings by settings.wordings.collectAsState()
  val style by settings.style.collectAsState()
  val family = rememberFontFamily(style.font)
  val choice: Choice = entry.choice
  val selected = wordings[choice.id] ?: choice.options.firstOrNull()?.id
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  Column(Modifier.fillMaxWidth().testTag(wordingTag(choice.id)).padding(top = 12.dp)) {
    Text(
      stringResource(R.string.settings_wording_in, entry.prayerTitle),
      Modifier.padding(horizontal = 16.dp),
      color = muted,
      style = MaterialTheme.typography.bodySmall,
    )
    choice.options.forEach { option ->
      val text = buildAnnotatedString { appendRuns(option.runs, muted) }.text
      RadioRow(
        option.id == selected,
        text,
        Modifier.testTag(wordingOptionTag(choice.id, option.id)),
        family,
      ) {
        settings.setWording(choice.id, option.id)
      }
    }
  }
}

@StringRes
private fun Custom.labelRes() =
  when (this) {
    Custom.RHODESLI -> R.string.settings_custom_rhodesli
    Custom.TURKISH -> R.string.settings_custom_turkish
  }

@StringRes
private fun NoteStyle.labelRes() =
  when (this) {
    NoteStyle.MARKER -> R.string.settings_notes_marker
    NoteStyle.INLINE -> R.string.settings_notes_inline
  }

@StringRes
private fun ThemeChoice.labelRes() =
  when (this) {
    ThemeChoice.SYSTEM -> R.string.settings_theme_system
    ThemeChoice.LIGHT -> R.string.settings_theme_light
    ThemeChoice.DARK -> R.string.settings_theme_dark
    ThemeChoice.SEPIA -> R.string.settings_theme_sepia
  }
