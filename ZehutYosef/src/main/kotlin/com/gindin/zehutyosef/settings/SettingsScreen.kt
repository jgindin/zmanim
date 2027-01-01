/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.ChoiceOption
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Note
import com.gindin.prayerengine.model.NoteKind
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.model.TextRun
import com.gindin.zehutyosef.R
import com.gindin.zehutyosef.reader.BookChoice
import com.gindin.zehutyosef.reader.NoteStyle
import com.gindin.zehutyosef.reader.PrayerContent
import com.gindin.zehutyosef.reader.ReaderFont
import com.gindin.zehutyosef.reader.ReaderStyle
import com.gindin.zehutyosef.reader.ReaderTheme
import com.gindin.zehutyosef.reader.ThemeChoice
import com.gindin.zehutyosef.reader.appendRuns
import com.gindin.zehutyosef.reader.bottomClearance
import com.gindin.zehutyosef.reader.readerColorScheme
import com.gindin.zehutyosef.reader.rememberFontFamily
import kotlin.math.roundToInt

/** The test tag of a wording choice's group of options in the settings screen. */
internal fun wordingTag(choiceId: String) = "wording-$choiceId"

/** The test tag of one option of a wording choice. */
internal fun wordingOptionTag(choiceId: String, optionId: String) = "wording-$choiceId-$optionId"

/** The test tag of the list of settings in the tab that is showing. */
internal const val SETTINGS_LIST_TAG = "settings-list"

/** The test tag of the text size slider. */
internal const val TEXT_SIZE_TAG = "settings-text-size"

/** The test tag of the sample of the text under the appearance settings. */
internal const val PREVIEW_TAG = "settings-preview"

private const val SCALE_STEP_PERCENT = 5
private const val PERCENT = 100
// Rounded, not truncated: the range in floats is a hair under a whole number of steps.
private val SCALE_STEPS =
  ((MAX_TEXT_SCALE - MIN_TEXT_SCALE) * PERCENT / SCALE_STEP_PERCENT).roundToInt() - 1
private const val FONT_SAMPLE_SP = 20f

// A wording is read in its sentence, so it is set at about the reader's own size, not a label's.
private const val WORDING_TEXT_SP = 20f
private const val WORDING_LINE_HEIGHT = 1.5f
private const val WORDING_SECTION_SP = 19f
private val PREVIEW_HEIGHT = 112.dp

/** The settings screen's tabs, in the order they show. */
internal enum class SettingsTab(@StringRes val title: Int) {
  /** How the text looks, with a sample of it below. */
  APPEARANCE(R.string.settings_tab_appearance),
  /** What the text says: the custom, the wordings and how the day is found. */
  PRAYER(R.string.settings_tab_prayer),
  /** What the phone does while the reader is open. */
  SCREEN(R.string.settings_tab_screen),
}

/**
 * The reader's settings, in three tabs; each change goes to [settings] at once, which the reader
 * shows as it happens. [choices] are the book's wording choices. [locationAllowed] is whether the
 * app may use the device's location; when it may not, the location setting reads off and turning it
 * on calls [onAskForLocation]. [doNotDisturbAllowed] is whether the app has Do Not Disturb access;
 * when it has not, turning focus mode on explains why it is needed and, if the user goes on, calls
 * [onAskForDoNotDisturb]. [onBack] leaves the screen.
 */
@Composable
fun SettingsScreen(
  settings: ReaderSettings,
  choices: List<BookChoice>,
  locationAllowed: Boolean = true,
  onAskForLocation: () -> Unit = {},
  doNotDisturbAllowed: Boolean = true,
  onAskForDoNotDisturb: () -> Unit = {},
  onAbout: () -> Unit = {},
  onBack: () -> Unit,
) {
  val style by settings.style.collectAsState()
  var tab by rememberSaveable { mutableStateOf(SettingsTab.APPEARANCE) }
  ReaderTheme(style.theme) {
    Column(
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        // The screen can lie over another; a tap that no row takes must not reach it.
        .pointerInput(Unit) { detectTapGestures {} }
    ) {
      SettingsTopBar(onBack)
      PrimaryTabRow(selectedTabIndex = tab.ordinal) {
        SettingsTab.entries.forEach {
          Tab(
            selected = it == tab,
            onClick = { tab = it },
            text = { Text(stringResource(it.title)) },
          )
        }
      }
      // The preview sits below the list on the appearance tab and keeps clear of the navigation
      //  bar itself; on the others the list's last row must, and of the screen's corners.
      val bottom =
        if (tab == SettingsTab.APPEARANCE) 0.dp
        else bottomClearance(WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding())
      LazyColumn(
        Modifier.weight(1f).fillMaxWidth().testTag(SETTINGS_LIST_TAG),
        contentPadding = PaddingValues(bottom = bottom),
      ) {
        when (tab) {
          SettingsTab.APPEARANCE -> {
            item { ThemeSection(settings) }
            item { FontSection(settings) }
            item { TextSizeSection(settings) }
            item { NotesSection(settings) }
          }
          SettingsTab.PRAYER -> {
            item { CustomSection(settings) }
            item { LocationSection(settings, locationAllowed, onAskForLocation) }
            wordingSection(settings, choices)
          }
          SettingsTab.SCREEN -> {
            item { ScreenSection(settings, doNotDisturbAllowed, onAskForDoNotDisturb) }
            item { AboutSection(onAbout) }
          }
        }
      }
      if (tab == SettingsTab.APPEARANCE) Preview(style)
    }
  }
}

@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().statusBarsPadding(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(onClick = onBack) {
      Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.settings_back))
    }
    Text(
      stringResource(R.string.settings_title),
      fontWeight = FontWeight.Bold,
      style = MaterialTheme.typography.titleLarge,
    )
  }
}

@Composable
private fun SectionTitle(@StringRes title: Int, trailing: String? = null) {
  Row(
    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      stringResource(title),
      Modifier.weight(1f),
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.Bold,
    )
    if (trailing != null) {
      Text(
        trailing,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

/** One choice among a few short ones, as a row of joined buttons. */
@Composable
private fun <T> Segmented(
  values: List<T>,
  selected: T,
  label: @Composable (T) -> String,
  onPick: (T) -> Unit,
) {
  SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    values.forEachIndexed { index, value ->
      SegmentedButton(
        selected = value == selected,
        onClick = { onPick(value) },
        shape = SegmentedButtonDefaults.itemShape(index, values.size),
      ) {
        Text(label(value))
      }
    }
  }
}

@Composable
private fun CustomSection(settings: ReaderSettings) {
  val custom by settings.custom.collectAsState()
  SectionTitle(R.string.settings_custom)
  Segmented(Custom.entries, custom, { stringResource(it.labelRes()) }, settings::setCustom)
}

@Composable
private fun NotesSection(settings: ReaderSettings) {
  val style by settings.style.collectAsState()
  SectionTitle(R.string.settings_notes)
  Segmented(NoteStyle.entries, style.noteStyle, { stringResource(it.labelRes()) }) {
    settings.setNoteStyle(it)
  }
  Text(
    stringResource(R.string.settings_notes_summary),
    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodySmall,
  )
}

@Composable
private fun ThemeSection(settings: ReaderSettings) {
  val style by settings.style.collectAsState()
  SectionTitle(R.string.settings_theme, stringResource(style.theme.labelRes()))
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    ThemeChoice.entries.forEach { ThemeSwatch(it, it == style.theme) { settings.setTheme(it) } }
  }
}

/** A round sample of [theme]'s page; the phone's own theme is shown half light, half dark. */
@Composable
private fun ThemeSwatch(theme: ThemeChoice, selected: Boolean, onClick: () -> Unit) {
  val label = stringResource(theme.labelRes())
  val ring = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
  Box(
    Modifier.size(48.dp)
      .border(BorderStroke(2.dp, ring), CircleShape)
      .padding(5.dp)
      .clip(CircleShape)
      .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), CircleShape)
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .semantics { contentDescription = label }
  ) {
    if (theme == ThemeChoice.SYSTEM) {
      Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight().background(pageColor(ThemeChoice.LIGHT)))
        Box(Modifier.weight(1f).fillMaxHeight().background(pageColor(ThemeChoice.DARK)))
      }
    } else {
      Box(Modifier.fillMaxSize().background(pageColor(theme)))
    }
  }
}

private fun pageColor(theme: ThemeChoice) = readerColorScheme(theme, systemDark = false).background

@Composable
private fun FontSection(settings: ReaderSettings) {
  val style by settings.style.collectAsState()
  SectionTitle(R.string.settings_font)
  Column(
    Modifier.padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ReaderFont.entries.chunked(2).forEach { pair ->
      // The faces differ in height; the cards of a row take the taller one's.
      Row(
        Modifier.height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        pair.forEach {
          FontCard(it, it == style.font, Modifier.weight(1f).fillMaxHeight()) {
            settings.setFont(it)
          }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
      }
    }
  }
}

/** [font]'s name under a line of Hebrew and a line of English set in it. */
@Composable
private fun FontCard(
  font: ReaderFont,
  selected: Boolean,
  modifier: Modifier,
  onClick: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(12.dp)
  val family = rememberFontFamily(font)
  val size = (FONT_SAMPLE_SP * font.sizeFactor).sp
  Column(
    modifier
      .clip(shape)
      .border(
        if (selected) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outline),
        shape,
      )
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 8.dp)
  ) {
    // The samples are there to be seen; a screen reader reads the card as the font's name.
    Text(
      stringResource(R.string.settings_font_sample_hebrew),
      Modifier.fillMaxWidth().clearAndSetSemantics {},
      fontFamily = family,
      fontSize = size,
      maxLines = 1,
      style = TextStyle(textDirection = TextDirection.Rtl, textAlign = TextAlign.Right),
    )
    Text(
      stringResource(R.string.settings_font_sample_english),
      Modifier.clearAndSetSemantics {},
      fontFamily = family,
      fontSize = size * 0.8f,
      maxLines = 1,
    )
    Text(
      font.displayName,
      color = colors.onSurfaceVariant,
      style = MaterialTheme.typography.labelSmall,
    )
  }
}

@Composable
private fun TextSizeSection(settings: ReaderSettings) {
  val style by settings.style.collectAsState()
  val label = stringResource(R.string.settings_text_size)
  val percent =
    stringResource(R.string.settings_text_size_value, (style.textScale * PERCENT).roundToInt())
  SectionTitle(R.string.settings_text_size, percent)
  val slider = rememberSliderState(style.textScale, SCALE_STEPS, MIN_TEXT_SCALE..MAX_TEXT_SCALE)
  // The settings own the scale; the slider follows them, including when they change elsewhere.
  LaunchedEffect(style.textScale) { slider.value = style.textScale }
  Slider(
    state = slider,
    onValueChange = settings::setTextScale,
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

/**
 * A few lines drawn the way the reader draws them in [style], so each appearance setting shows as
 * it changes. It sits above the navigation bar, and a screen reader reads it as one description.
 */
@Composable
private fun Preview(style: ReaderStyle) {
  val prayer = previewPrayer()
  val description = stringResource(R.string.settings_preview)
  val bottom = bottomClearance(WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding())
  HorizontalDivider()
  Box(
    Modifier.fillMaxWidth()
      .height(PREVIEW_HEIGHT + bottom)
      .testTag(PREVIEW_TAG)
      .clearAndSetSemantics { contentDescription = description }
  ) {
    PrayerContent(prayer, style, insetTop = false)
  }
}

@Composable
private fun previewPrayer(): Prayer {
  val instruction = stringResource(R.string.settings_preview_instruction)
  val blessing = stringResource(R.string.settings_preview_blessing)
  val howTo = stringResource(R.string.settings_preview_how_to)
  return remember(instruction, blessing, howTo) {
    Prayer(
      id = "settings-preview",
      title = "",
      service = Service.MINCHA,
      blocks =
        listOf(
          Rubric("preview-r", listOf(TextRun(instruction)), RubricRole.INSTRUCTION),
          Paragraph(
            "preview-p",
            listOf(Segment("preview-s", listOf(TextRun(blessing), NoteRef("preview-n")))),
          ),
        ),
      notes = listOf(Note("preview-n", NoteKind.ACTION, listOf(TextRun(howTo)))),
    )
  }
}

@Composable
private fun LocationSection(
  settings: ReaderSettings,
  locationAllowed: Boolean,
  onAskForLocation: () -> Unit,
) {
  val useLocation by settings.useLocation.collectAsState()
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
private fun ScreenSection(
  settings: ReaderSettings,
  doNotDisturbAllowed: Boolean,
  onAskForDoNotDisturb: () -> Unit,
) {
  val keepOn by settings.keepScreenOn.collectAsState()
  val focusMode by settings.focusMode.collectAsState()
  var explaining by remember { mutableStateOf(false) }
  SectionTitle(R.string.settings_while_reading)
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
}

// The app's About screen: its version, and the licenses of the fonts and libraries it uses.
@Composable
private fun AboutSection(onAbout: () -> Unit) {
  SectionTitle(R.string.settings_about)
  Text(
    stringResource(R.string.action_about_title),
    Modifier.fillMaxWidth()
      .heightIn(min = 48.dp)
      .clickable(role = Role.Button, onClick = onAbout)
      .padding(horizontal = 16.dp, vertical = 12.dp),
  )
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
      .heightIn(min = 48.dp)
      .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
      .padding(horizontal = 16.dp, vertical = 8.dp),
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
  // One answer applies to every choice that offers the same wordings, such as each service's.
  items(groupWordings(choices), key = { "wording:${it.first.choice.id}" }) {
    WordingChoice(settings, it)
  }
}

@Composable
private fun WordingChoice(settings: ReaderSettings, group: WordingGroup) {
  val wordings by settings.wordings.collectAsState()
  val style by settings.style.collectAsState()
  val custom by settings.custom.collectAsState()
  val entry = group.first
  val choice: Choice = entry.choice
  val selected = wordings[choice.id] ?: choice.options.firstOrNull()?.id
  val separator = stringResource(R.string.settings_wording_prayers_separator)
  val colors = MaterialTheme.colorScheme
  Column(
    Modifier.fillMaxWidth()
      .testTag(wordingTag(choice.id))
      .padding(horizontal = 16.dp, vertical = 8.dp)
  ) {
    // The prayers at the start of the line and the section, in Hebrew, at its end.
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        stringResource(R.string.settings_wording_in, group.prayerTitles.joinToString(separator)),
        Modifier.weight(1f).padding(end = 8.dp),
        color = colors.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleSmall,
      )
      entry.context.section?.let {
        Text(
          it,
          fontFamily = rememberFontFamily(style.font),
          fontWeight = FontWeight.Bold,
          fontSize = (WORDING_SECTION_SP * style.font.sizeFactor).sp,
          style = TextStyle(textDirection = TextDirection.Content),
        )
      }
    }
    choice.options.forEachIndexed { index, option ->
      WordingCard(
        entry.context.before[custom].orEmpty(),
        option,
        entry.context.after[custom].orEmpty(),
        option.id == selected,
        style.font,
        Modifier.padding(top = 8.dp).testTag(wordingOptionTag(choice.id, option.id)),
      ) {
        // Options are matched by place, since each choice names its own option ids.
        group.entries.forEach { settings.setWording(it.choice.id, it.choice.options[index].id) }
      }
    }
  }
}

/**
 * One wording of a choice as a card: the words [before] and [after] the choice, which carry the
 * space that parts them from it where the text has one, in the reader's font at reading size, with
 * the wording itself in bold and the accent color.
 */
@Composable
private fun WordingCard(
  before: String,
  option: ChoiceOption,
  after: String,
  selected: Boolean,
  font: ReaderFont,
  modifier: Modifier,
  onClick: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(12.dp)
  val left = stringResource(R.string.settings_wording_left_out)
  val text =
    remember(before, option, after, colors) {
      buildAnnotatedString {
        append(before)
        val wording = buildAnnotatedString { appendRuns(option.runs, colors.onSurfaceVariant) }
        withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.Bold)) {
          if (wording.isBlank()) append(left) else append(wording)
        }
        append(after)
      }
    }
  val size = WORDING_TEXT_SP * font.sizeFactor
  Text(
    text,
    modifier
      .fillMaxWidth()
      .clip(shape)
      .border(
        if (selected) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outline),
        shape,
      )
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    fontFamily = rememberFontFamily(font),
    fontSize = size.sp,
    lineHeight = (size * WORDING_LINE_HEIGHT).sp,
    style = TextStyle(textDirection = TextDirection.Content),
  )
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
