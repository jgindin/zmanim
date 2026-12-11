/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.Chosen
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Link
import com.gindin.prayerengine.model.Note
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant
import com.gindin.zehutyosef.R

/** The test tag of the scrolling column of blocks. */
internal const val PRAYER_LIST_TAG = "prayer-list"

private const val BODY_SP = 17f
private const val BODY_LINE_HEIGHT = 1.6f
private const val RUBRIC_SP = 13f
private const val HEADING_ONE_SP = 26f
private const val HEADING_TWO_SP = 22f
private const val HEADING_OTHER_SP = 20f

/** The blocks to draw, in order. Until days are resolved, a conditional's contents all show. */
internal fun flatten(blocks: List<Block>): List<Block> = blocks.flatMap {
  if (it is Conditional) flatten(it.blocks) else listOf(it)
}

/**
 * A prayer, as one scrolling column of right-to-left Hebrew, with English rubrics in small muted
 * italic left-to-right text. Runs that need a day or a choice to be settled show the Rhodesli
 * wording and the first option until the prayer is resolved. A long press on a paragraph calls
 * [onLongPressSegment] with the id of the segment under the finger. [listState] is the column's
 * scroll state, so a caller can scroll it; [insetTop] is false when something above the screen
 * already clears the status bar. A wording that the user can change (a [Chosen] run whose choice is
 * in [choices], the prayer's unresolved choices by id, with more than one option) has a marker
 * after it; picking another option in its sheet calls [onPickWording].
 */
@Composable
fun PrayerScreen(
  prayer: Prayer,
  style: ReaderStyle,
  listState: LazyListState = rememberLazyListState(),
  onLongPressSegment: (segmentId: String) -> Unit = {},
  insetTop: Boolean = true,
  choices: Map<String, Choice> = emptyMap(),
  onPickWording: (choiceId: String, optionId: String) -> Unit = { _, _ -> },
) {
  ReaderTheme(style.theme) {
    PrayerContent(
      prayer,
      style,
      listState,
      onLongPressSegment,
      insetTop,
      choices,
      onPickWording,
    )
  }
}

/** [PrayerScreen]'s content, for a caller that has already applied [ReaderTheme]. */
@Composable
internal fun PrayerContent(
  prayer: Prayer,
  style: ReaderStyle,
  listState: LazyListState = rememberLazyListState(),
  onLongPressSegment: (segmentId: String) -> Unit = {},
  insetTop: Boolean = true,
  choices: Map<String, Choice> = emptyMap(),
  onPickWording: (choiceId: String, optionId: String) -> Unit = { _, _ -> },
) {
  val colors = MaterialTheme.colorScheme
  val blocks = remember(prayer) { flatten(prayer.blocks) }
  val responseLabel = stringResource(R.string.reader_response_description)
  var openNote by remember { mutableStateOf<Note?>(null) }
  var openChoice by remember { mutableStateOf<Choice?>(null) }
  val notes =
    rememberNoteContext(prayer, style, choices, onOpenChoice = { openChoice = it }) {
      openNote = it
    }
  val family = rememberFontFamily(style.font)
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    Box(Modifier.fillMaxSize().background(colors.background)) {
      val insets = WindowInsets.safeDrawing.asPaddingValues()
      LazyColumn(
        contentPadding =
          PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = (if (insetTop) insets.calculateTopPadding() else 0.dp) + 12.dp,
            bottom = insets.calculateBottomPadding() + 12.dp,
          ),
        state = listState,
        modifier = Modifier.fillMaxSize().testTag(PRAYER_LIST_TAG),
      ) {
        items(blocks, key = { it.id }) { block ->
          BlockView(block, style, family, notes, responseLabel, onLongPressSegment)
        }
      }
    }
    openNote?.let { NoteSheet(it, style) { openNote = null } }
    openChoice?.let { choice ->
      WordingSheet(
        choice,
        selectedOptionId = chosenOptionId(prayer, choice.id),
        style,
        onPick = { onPickWording(choice.id, it) },
      ) {
        openChoice = null
      }
    }
  }
}

@Composable
private fun BlockView(
  block: Block,
  style: ReaderStyle,
  family: FontFamily,
  notes: NoteContext,
  responseLabel: String,
  onLongPressSegment: (String) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val spacing = Modifier.fillMaxWidth().padding(vertical = 8.dp)
  when (block) {
    is Heading ->
      Text(
        text = block.text,
        // TalkBack moves from heading to heading.
        modifier = spacing.semantics { heading() },
        color = colors.onBackground,
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = scaled(headingSize(block.level), style),
        textAlign = TextAlign.Center,
        style = TextStyle(textDirection = TextDirection.Content),
      )
    is Paragraph -> {
      val muted = colors.onSurfaceVariant
      val text = remember(block, muted, notes) { paragraphText(block, muted, notes) }
      val described = block.segments.any { s -> s.runs.any { it.hasResponse() } }
      var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
      Text(
        text = text,
        inlineContent = notes.markers,
        onTextLayout = { layout = it },
        modifier =
          (if (described) spacing.semantics { contentDescription = describe(block, responseLabel) }
            else spacing)
            .pointerInput(block, muted, notes) {
              detectTapGestures(
                onLongPress = { position ->
                  val offset = layout?.getOffsetForPosition(position) ?: 0
                  onLongPressSegment(segmentIdAt(block, offset, muted, notes))
                }
              )
            },
        color = colors.onBackground,
        fontFamily = family,
        fontSize = scaled(BODY_SP, style),
        lineHeight = scaled(BODY_SP * BODY_LINE_HEIGHT, style),
        textAlign = TextAlign.Start,
      )
    }
    is Rubric ->
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val muted = colors.onSurfaceVariant
        Text(
          text = remember(block, muted, notes) { rubricText(block, muted, notes) },
          inlineContent = notes.markers,
          modifier = spacing,
          color = muted,
          fontSize = scaled(RUBRIC_SP, style),
          // Instructions and who-says lines are both set in italics, so neither reads as prayer.
          fontStyle = FontStyle.Italic,
          textAlign = TextAlign.Start,
        )
      }
    // flatten() has already replaced every Conditional with its contents.
    is Conditional -> Unit
  }
}

private fun scaled(sp: Float, style: ReaderStyle): TextUnit = (sp * style.scale).sp

private fun headingSize(level: Int): Float =
  when (level) {
    1 -> HEADING_ONE_SP
    2 -> HEADING_TWO_SP
    else -> HEADING_OTHER_SP
  }

/**
 * The id of the segment of [paragraph] that [offset], a character position in [paragraphText]'s
 * result, falls in. An offset past the end belongs to the last segment.
 */
internal fun segmentIdAt(
  paragraph: Paragraph,
  offset: Int,
  muted: Color,
  notes: NoteContext? = null,
): String {
  var found = paragraph.segments.first()
  paragraph.segments.forEachIndexed { index, segment ->
    // Each segment is drawn after the text of those before it and one separator character.
    val start =
      if (index == 0) 0
      else
        paragraphText(paragraph.copy(segments = paragraph.segments.take(index)), muted, notes)
          .length + 1
    if (offset >= start) found = segment
  }
  return found.id
}

internal fun rubricText(
  rubric: Rubric,
  muted: Color,
  notes: NoteContext? = null,
): AnnotatedString = buildAnnotatedString {
  appendRuns(rubric.runs, muted, notes)
  if (notes != null) appendInlineActions(rubric.runs, notes, muted)
}

internal fun paragraphText(
  paragraph: Paragraph,
  muted: Color,
  notes: NoteContext? = null,
): AnnotatedString = buildAnnotatedString {
  var endsInLine = false
  paragraph.segments.forEachIndexed { index, segment ->
    if (index > 0) append(if (endsInLine) '\n' else ' ')
    appendRuns(segment.runs, muted, notes)
    endsInLine = notes != null && appendInlineActions(segment.runs, notes, muted)
  }
}

/**
 * The runs that a variant, choice, chosen or link shows until the prayer is resolved: the Rhodesli
 * wording, the first option, and so on. Null for the other kinds of run.
 */
internal fun Run.shown(): List<Run>? =
  when (this) {
    is Variant -> byCustom[Custom.RHODESLI].orEmpty()
    is Choice -> options.first().runs
    is Chosen -> runs
    is Link -> runs
    is TextRun,
    is Response,
    is NoteRef -> null
  }

/**
 * Appends [runs]. A [Response] is in parentheses and muted. A run that stands for a word or more of
 * its own (a response, variant, choice or link) is set off from its neighbors by a space where the
 * neighboring text has none.
 */
internal fun AnnotatedString.Builder.appendRuns(
  runs: List<Run>,
  muted: Color,
  notes: NoteContext? = null,
) {
  var afterInline = false
  runs.forEach { run ->
    when (run) {
      is TextRun -> {
        if (afterInline && run.text.firstOrNull()?.isLetterOrDigit() == true) padWithSpace()
        if (run.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(run.text) }
        else append(run.text)
        afterInline = false
      }
      is Response -> {
        padWithSpace()
        withStyle(SpanStyle(color = muted)) {
          append('(')
          appendRuns(run.runs, muted, notes)
          append(')')
        }
        afterInline = true
      }
      is NoteRef -> if (notes != null) appendNoteMarker(run, notes)
      is Chosen -> {
        padWithSpace()
        appendRuns(run.runs, muted, notes)
        if (notes != null) appendChoiceMarker(run, notes)
        afterInline = true
      }
      else -> {
        padWithSpace()
        appendRuns(run.shown().orEmpty(), muted, notes)
        afterInline = true
      }
    }
  }
}

private fun AnnotatedString.Builder.padWithSpace() {
  if (length > 0 && !toAnnotatedString().text.last().isWhitespace()) append(' ')
}

private fun Run.hasResponse(): Boolean =
  this is Response || shown().orEmpty().any { it.hasResponse() }

/**
 * What a screen reader says for [paragraph]: its text, with [responseLabel] said before each
 * response, since the parentheses carry no meaning.
 */
internal fun describe(paragraph: Paragraph, responseLabel: String): String =
  paragraph.segments.joinToString(" ") { s -> describeRuns(s.runs, responseLabel) }.trim()

private fun describeRuns(runs: List<Run>, responseLabel: String): String =
  runs.joinToString("") { run ->
    when (run) {
      is TextRun -> run.text
      is Response -> " $responseLabel: ${describeRuns(run.runs, responseLabel)} "
      is NoteRef -> ""
      else -> describeRuns(run.shown().orEmpty(), responseLabel)
    }
  }
