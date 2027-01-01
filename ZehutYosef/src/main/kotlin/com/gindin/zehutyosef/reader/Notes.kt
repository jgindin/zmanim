/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.os.Build
import android.view.View
import android.view.Window
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.gindin.prayerengine.model.Aside
import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.Chosen
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.ConditionalRun
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Link
import com.gindin.prayerengine.model.Note
import com.gindin.prayerengine.model.NoteKind
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.Series
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant
import com.gindin.zehutyosef.R

// The marker's box is the size of its symbol's surroundings, not of a finger: Compose widens the
//  touch bounds of a clickable node, and its accessibility bounds, to 48 dp around it, which
//  AccessibilityTest asserts, so the box can stay small enough not to open up the line.
private const val MARKER_BOX_SP = 24f

/** How much of the marker's box its symbol fills; the symbol grows with the text. */
private const val MARKER_SYMBOL_FRACTION = 0.7f
private const val INLINE_NOTE_SP = 13f
private const val SHEET_TITLE_SP = 20f
private const val SHEET_BODY_SP = 17f

/**
 * What the text needs to draw a prayer's notes: the notes by id, how to show them, and the inline
 * content that stands for each marker.
 */
internal class NoteContext(
  val notes: Map<String, Note>,
  val style: NoteStyle,
  val markers: Map<String, InlineTextContent>,
  /** The ids of the choices whose wording has a marker after it. */
  val choiceIds: Set<String> = emptySet(),
)

/** The string resource for the title of a note's sheet, and for the kind in its marker's label. */
@StringRes
internal fun NoteKind.labelRes(): Int =
  when (this) {
    NoteKind.SOURCE -> R.string.reader_note_source
    NoteKind.ACTION -> R.string.reader_note_action
    NoteKind.WHEN -> R.string.reader_note_when
    NoteKind.ALT_WORDING -> R.string.reader_note_alt_wording
  }

/** The symbol of a note's marker: a book, a hand, a calendar, or the arrows of a wording. */
@DrawableRes
internal fun NoteKind.symbolRes(): Int =
  when (this) {
    NoteKind.SOURCE -> R.drawable.ic_note_source
    NoteKind.ACTION -> R.drawable.ic_note_action
    NoteKind.WHEN -> R.drawable.ic_note_when
    NoteKind.ALT_WORDING -> R.drawable.ic_wording
  }

/** The symbol of the marker after a wording the user can change. */
@DrawableRes internal val CHOICE_SYMBOL = R.drawable.ic_wording

private fun markerId(noteId: String) = "note:$noteId"

private fun choiceMarkerId(choiceId: String) = "choice:$choiceId"

/**
 * The note context for [prayer]; tapping a marker calls [onOpen] with its note. A choice in
 * [choices] with more than one option gets a marker too, and tapping it calls [onOpenChoice].
 */
@Composable
internal fun rememberNoteContext(
  prayer: Prayer,
  style: ReaderStyle,
  choices: Map<String, Choice> = emptyMap(),
  onOpenChoice: (Choice) -> Unit = {},
  onOpen: (Note) -> Unit,
): NoteContext =
  remember(prayer, style.noteStyle, style.scale, choices) {
    val size = (MARKER_BOX_SP * style.scale).sp
    val placeholder = Placeholder(size, size, PlaceholderVerticalAlign.TextCenter)
    val noteMarkers =
      prayer.notes.associate { note ->
        markerId(note.id) to InlineTextContent(placeholder) { NoteMarker(note) { onOpen(note) } }
      }
    val changeable = choices.filterValues { it.options.size > 1 }
    val choiceMarkers =
      changeable
        .mapKeys { choiceMarkerId(it.key) }
        .mapValues { (_, choice) ->
          InlineTextContent(placeholder) { ChoiceMarker { onOpenChoice(choice) } }
        }
    NoteContext(
      prayer.notes.associateBy { it.id },
      style.noteStyle,
      noteMarkers + choiceMarkers,
      changeable.keys,
    )
  }

/** Appends the marker for the wording [chosen] shows, when the user can change it. */
internal fun AnnotatedString.Builder.appendChoiceMarker(chosen: Chosen, context: NoteContext) {
  if (chosen.choiceId in context.choiceIds) {
    appendInlineContent(choiceMarkerId(chosen.choiceId), "⇄")
  }
}

@Composable
private fun ChoiceMarker(onClick: () -> Unit) {
  Marker(CHOICE_SYMBOL, stringResource(R.string.reader_wording_marker_description), onClick)
}

@Composable
private fun NoteMarker(note: Note, onClick: () -> Unit) {
  val description =
    stringResource(R.string.reader_note_marker_description, stringResource(note.kind.labelRes()))
  Marker(note.kind.symbolRes(), description, onClick)
}

/** A tappable [symbol], drawn quietly in the muted text color, that [description] names. */
@Composable
private fun Marker(@DrawableRes symbol: Int, description: String, onClick: () -> Unit) {
  Box(
    Modifier.fillMaxSize()
      .semantics {
        contentDescription = description
        role = Role.Button
      }
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painterResource(symbol),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.fillMaxSize(MARKER_SYMBOL_FRACTION),
    )
  }
}

/** True when [style] shows an [ACTION][NoteKind.ACTION] note as a line instead of a marker. */
private fun NoteContext.isInlineAction(note: Note) =
  style == NoteStyle.INLINE && note.kind == NoteKind.ACTION

/** Appends the marker for [ref], or nothing when its note is drawn as a line instead. */
internal fun AnnotatedString.Builder.appendNoteMarker(ref: NoteRef, context: NoteContext) {
  val note = context.notes[ref.noteId] ?: return
  if (!context.isInlineAction(note)) appendInlineContent(markerId(note.id), "•")
}

/**
 * Appends a quiet line for each note in [runs] that the inline style draws as one. Returns true
 * when it appended a line, so the caller starts what follows on a new line.
 */
internal fun AnnotatedString.Builder.appendInlineActions(
  runs: List<Run>,
  context: NoteContext,
  muted: Color,
): Boolean {
  if (context.style != NoteStyle.INLINE) return false
  val lines =
    noteRefs(runs).mapNotNull { context.notes[it.noteId] }.filter { context.isInlineAction(it) }
  lines.forEach { note ->
    append('\n')
    withStyle(
      SpanStyle(color = muted, fontSize = INLINE_NOTE_SP.sp, fontStyle = FontStyle.Italic)
    ) {
      appendRuns(note.runs, muted)
    }
  }
  return lines.isNotEmpty()
}

private fun noteRefs(runs: List<Run>): List<NoteRef> = runs.flatMap { run ->
  when (run) {
    is NoteRef -> listOf(run)
    is Response -> noteRefs(run.runs)
    is Aside -> noteRefs(run.runs)
    else -> noteRefs(run.shown().orEmpty())
  }
}

/**
 * The space a sheet keeps clear of the system bars and the display cutout, whether or not the bars
 * are shown. Focus mode hides the reader's bars, and a sheet's window shows them again as it opens;
 * with Material's default (the visible bars only) the sheet's height changes while it slides up,
 * and when that change lands as the slide ends the sheet settles hidden and never closes, leaving
 * an invisible sheet that takes the next taps.
 */
@OptIn(ExperimentalLayoutApi::class) // systemBarsIgnoringVisibility
@Composable
private fun sheetInsets(): WindowInsets =
  WindowInsets.systemBarsIgnoringVisibility
    .union(WindowInsets.displayCutout)
    .only(WindowInsetsSides.Top + WindowInsetsSides.Bottom)

/**
 * Whether the reader's window has its system bars hidden, as focus mode does. A sheet opens in a
 * window of its own, and Android shows the bars for that window unless it hides them too; the bars
 * coming back would resize the reader behind the sheet and move its text.
 */
@Composable
private fun rememberReaderBarsHidden(): Boolean {
  val view = LocalView.current
  return remember(view) { view.statusBarHidden() }
}

/**
 * Whether this view's window hides its status bar. Before Android 11 the insets call a bar visible
 * whenever it keeps its room, and the reader keeps that room while the bars are hidden, so there
 * the window's hide flag is what tells.
 */
@Suppress("DEPRECATION") // The hide flag is the only signal before Android 11.
private fun View.statusBarHidden(): Boolean =
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
    rootView.systemUiVisibility and View.SYSTEM_UI_FLAG_FULLSCREEN != 0
  } else {
    ViewCompat.getRootWindowInsets(this)?.isVisible(WindowInsetsCompat.Type.statusBars()) == false
  }

/** Hides the system bars of the sheet window this is composed in when [hidden], or shows them. */
@Composable
private fun SheetBars(hidden: Boolean) {
  val view = LocalView.current
  DisposableEffect(view, hidden) {
    view.dialogWindow()?.setSystemBarsHidden(hidden)
    onDispose {}
  }
}

/** The window of the dialog that holds this view, or null outside a dialog. */
private fun View.dialogWindow(): Window? =
  generateSequence(this) { it.parent as? View }
    .firstNotNullOfOrNull { (it as? DialogWindowProvider)?.window }

/** A sheet state that opens straight to fully expanded, with no half-open stop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberExpandedSheetState(): SheetState =
  rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )

/** A bottom sheet with [note]'s text under a title naming its kind; [onDismiss] closes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoteSheet(
  note: Note,
  style: ReaderStyle,
  onDismiss: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val barsHidden = rememberReaderBarsHidden()
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberExpandedSheetState(),
    contentWindowInsets = { sheetInsets() },
  ) {
    SheetBars(barsHidden)
    val body: AnnotatedString =
      remember(note, colors.onSurfaceVariant) {
        buildAnnotatedString { appendRuns(note.runs, colors.onSurfaceVariant) }
      }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
      Text(
        text = stringResource(note.kind.labelRes()),
        color = colors.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
        fontSize = (SHEET_TITLE_SP * style.textScale).sp,
      )
      Text(
        text = body,
        fontFamily = rememberFontFamily(style.font),
        fontSize = (SHEET_BODY_SP * style.scale).sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
      )
    }
  }
}

/**
 * A bottom sheet that lists the options of [choice], each as the text it would show, with
 * [selectedOptionId] marked. Picking one calls [onPick] and closes the sheet; [onDismiss] closes it
 * without a pick.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WordingSheet(
  choice: Choice,
  selectedOptionId: String?,
  style: ReaderStyle,
  onPick: (optionId: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val family = rememberFontFamily(style.font)
  val barsHidden = rememberReaderBarsHidden()
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberExpandedSheetState(),
    contentWindowInsets = { sheetInsets() },
  ) {
    SheetBars(barsHidden)
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
      Text(
        text = stringResource(R.string.reader_wording_title),
        color = colors.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
        fontSize = (SHEET_TITLE_SP * style.scale).sp,
      )
      choice.options.forEach { option ->
        val text =
          remember(option, colors.onSurfaceVariant) {
            buildAnnotatedString { appendRuns(option.runs, colors.onSurfaceVariant) }
          }
        Row(
          Modifier.fillMaxWidth()
            .selectable(
              selected = option.id == selectedOptionId,
              role = Role.RadioButton,
              onClick = {
                onPick(option.id)
                onDismiss()
              },
            )
            .padding(vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RadioButton(selected = option.id == selectedOptionId, onClick = null)
          Text(
            text = text,
            fontFamily = family,
            fontSize = (SHEET_BODY_SP * style.scale).sp,
            modifier = Modifier.padding(start = 16.dp),
            style = TextStyle(textDirection = TextDirection.Content),
          )
        }
      }
      Box(Modifier.padding(bottom = 16.dp))
    }
  }
}

/** The id of the option that [prayer] (resolved) shows for the choice [choiceId], if any. */
internal fun chosenOptionId(prayer: Prayer, choiceId: String): String? =
  allRuns(prayer).filterIsInstance<Chosen>().firstOrNull { it.choiceId == choiceId }?.optionId

/** Every [Choice] in [prayer] as it stands in the book (unresolved), first of each id. */
internal fun choicesOf(prayer: Prayer): List<Choice> =
  allRuns(prayer).filterIsInstance<Choice>().distinctBy { it.id }

/** Every run in [prayer], at any depth, in reading order. */
private fun allRuns(prayer: Prayer): List<Run> {
  val found = mutableListOf<Run>()
  collectBlockRuns(prayer.blocks, found)
  prayer.notes.forEach { collectRuns(it.runs, found) }
  return found
}

private fun collectBlockRuns(blocks: List<Block>, into: MutableList<Run>) {
  for (block in blocks) {
    when (block) {
      is Paragraph -> block.segments.forEach { collectRuns(it.runs, into) }
      is Rubric -> collectRuns(block.runs, into)
      is Conditional -> collectBlockRuns(block.blocks, into)
      is Framed -> collectBlockRuns(block.blocks, into)
      is Heading -> Unit
    }
  }
}

private fun collectRuns(runs: List<Run>, into: MutableList<Run>) {
  for (run in runs) {
    into.add(run)
    val inner: List<List<Run>> =
      when (run) {
        is Choice -> run.options.map { it.runs }
        is Variant -> run.byCustom.values.toList()
        is Chosen -> listOf(run.runs)
        is Response -> listOf(run.runs)
        is Aside -> listOf(run.runs)
        is Link -> listOf(run.runs)
        is ConditionalRun -> listOf(run.runs)
        is Series -> run.items.flatMap { listOf(it.first, it.following) }
        is TextRun,
        is NoteRef -> emptyList()
      }
    inner.forEach { collectRuns(it, into) }
  }
}
