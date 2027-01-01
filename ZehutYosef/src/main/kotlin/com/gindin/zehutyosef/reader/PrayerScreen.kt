/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.gindin.prayerengine.model.Aside
import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.Chosen
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.ConditionalRun
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Heading
import com.gindin.prayerengine.model.Link
import com.gindin.prayerengine.model.Note
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.Selection
import com.gindin.prayerengine.model.Series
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

/** The width kept clear for a heading's bookmark toggle: Material's minimum touch target. */
private const val TOGGLE_DP = 48

// A heading keeps this much space above and below itself, so the gap beside it adds as much.
private const val ABOVE_HEADING_DP = 8
private const val SMALL_GAP_DP = 4
private const val BLOCK_GAP_DP = 16

/** How strongly the outline of an unsaved heading's bookmark toggle shows. */
private const val UNSAVED_ALPHA = 0.4f

/** The blocks to draw, in order. Until days are resolved, a conditional's contents all show. */
internal fun flatten(blocks: List<Block>): List<Block> = blocks.flatMap {
  if (it is Conditional) flatten(it.blocks) else listOf(it)
}

/**
 * A prayer, as one scrolling column of right-to-left Hebrew, with English rubrics in small muted
 * italic left-to-right text. Runs that need a day or a choice to be settled show the Rhodesli
 * wording and the first option until the prayer is resolved. With [bookmarked], the ids of the
 * bookmarked headings, each heading has a bookmark toggle beside it that calls [onToggleBookmark]
 * with the heading's id; without it, headings have none. [listState] is the column's scroll state,
 * so a caller can scroll it; [insetTop] is false when something above the screen already clears the
 * status bar. A wording that the user can change (a [Chosen] run whose choice is in [choices], the
 * prayer's unresolved choices by id, with more than one option) has a marker after it; picking
 * another option in its sheet calls [onPickWording]. The prayer's selections, if it has any, are
 * asked under their headings in [selectionHeadings], by selection id, and above the text when they
 * have none there (see [SelectionsBar]), with [chosen] the options chosen and [onChoose] what hears
 * a change.
 */
@Composable
fun PrayerScreen(
  prayer: Prayer,
  style: ReaderStyle,
  listState: LazyListState = rememberLazyListState(),
  bookmarked: Set<String>? = null,
  onToggleBookmark: (headingId: String) -> Unit = {},
  insetTop: Boolean = true,
  choices: Map<String, Choice> = emptyMap(),
  onPickWording: (choiceId: String, optionId: String) -> Unit = { _, _ -> },
  chosen: Set<String>? = null,
  onChoose: (Set<String>) -> Unit = {},
  selectionHeadings: Map<String, String> = emptyMap(),
) {
  ReaderTheme(style.theme) {
    PrayerContent(
      prayer,
      style,
      listState,
      bookmarked,
      onToggleBookmark,
      insetTop,
      choices,
      onPickWording,
      chosen,
      onChoose,
      selectionHeadings,
    )
  }
}

/** [PrayerScreen]'s content, for a caller that has already applied [ReaderTheme]. */
@Composable
internal fun PrayerContent(
  prayer: Prayer,
  style: ReaderStyle,
  listState: LazyListState = rememberLazyListState(),
  bookmarked: Set<String>? = null,
  onToggleBookmark: (headingId: String) -> Unit = {},
  insetTop: Boolean = true,
  choices: Map<String, Choice> = emptyMap(),
  onPickWording: (choiceId: String, optionId: String) -> Unit = { _, _ -> },
  chosen: Set<String>? = null,
  onChoose: (Set<String>) -> Unit = {},
  selectionHeadings: Map<String, String> = emptyMap(),
) {
  val colors = MaterialTheme.colorScheme
  val blocks = remember(prayer) { flatten(prayer.blocks) }
  val speakers = remember(blocks) { speakers(blocks) }
  val gaps = remember(blocks, speakers) { gapsBefore(blocks, speakers) }
  val underHeading =
    remember(prayer, selectionHeadings) { underHeadings(prayer, blocks, selectionHeadings) }
  val above = prayer.selections.filter { s -> underHeading.values.none { s in it } }
  val responseLabel = stringResource(R.string.reader_response_description)
  var openNote by remember { mutableStateOf<Note?>(null) }
  var openChoice by remember { mutableStateOf<Choice?>(null) }
  val notes =
    rememberNoteContext(prayer, style, choices, onOpenChoice = { openChoice = it }) {
      openNote = it
    }
  val family = rememberFontFamily(style.font)
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    // A selection under a heading is drawn in that heading's row, and one above the text outside
    //  the list, so the list keeps one row per block: the reader finds a block by its index there.
    Column(Modifier.fillMaxSize().background(colors.background)) {
      val insets = WindowInsets.safeDrawing.asPaddingValues()
      val topInset = if (insetTop) insets.calculateTopPadding() else 0.dp
      val asking = above.isNotEmpty()
      if (asking) {
        SelectionsBar(above, chosen, onChoose, Modifier.padding(top = topInset))
      }
      LazyColumn(
        contentPadding =
          PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = (if (asking) 0.dp else topInset) + 12.dp,
            bottom = bottomClearance(insets.calculateBottomPadding()) + 12.dp,
          ),
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth().testTag(PRAYER_LIST_TAG),
      ) {
        itemsIndexed(blocks, key = { _, block -> block.id }) { index, block ->
          BlockView(block, style, family, notes, responseLabel, speakers, gaps[index]) { heading ->
            Column {
              val toggles = bookmarked.takeUnless { isTitle(index, heading) }
              HeadingView(heading, style, family, toggles, onToggleBookmark)
              underHeading[heading.id]?.let { SelectionsBar(it, chosen, onChoose, inset = 0.dp) }
            }
          }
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

/**
 * Whether [heading], the block at [index], is the prayer's title, which needs no bookmark: the
 * drawer opens the prayer at its start.
 */
private fun isTitle(index: Int, heading: Heading) = index == 0 && heading.level == 1

/** How much space [gap] is, at [style]'s text size (see [gapSize]). */
@Composable
private fun gapHeight(gap: Gap, style: ReaderStyle): Dp =
  gapSize(gap, with(LocalDensity.current) { scaled(BODY_SP * BODY_LINE_HEIGHT, style).toDp() })

/**
 * How much space [gap] is, where a [line] of prayer is that tall. The space is added to what a
 * paragraph's leading already leaves, so half a line parts two paragraphs clearly.
 */
internal fun gapSize(gap: Gap, line: Dp): Dp =
  when (gap) {
    Gap.NONE -> 0.dp
    Gap.SMALL,
    Gap.BELOW_HEADING -> SMALL_GAP_DP.dp
    Gap.ABOVE_HEADING -> ABOVE_HEADING_DP.dp
    Gap.HALF_LINE -> line / 2
    Gap.LINE -> line
    Gap.BLOCK -> BLOCK_GAP_DP.dp
  }

/**
 * The selections of [prayer] to ask under each heading, by heading id: each under its heading in
 * [selectionHeadings] when that heading is among the shown [blocks]. The rest are asked above the
 * text.
 */
private fun underHeadings(
  prayer: Prayer,
  blocks: List<Block>,
  selectionHeadings: Map<String, String>,
): Map<String, List<Selection>> {
  val shown = blocks.mapTo(HashSet()) { it.id }
  return prayer.selections
    .filter { selectionHeadings[it.id] in shown }
    .groupBy { selectionHeadings.getValue(it.id) }
}

@Composable
private fun BlockView(
  block: Block,
  style: ReaderStyle,
  family: FontFamily,
  notes: NoteContext,
  responseLabel: String,
  speakers: Map<String, Rubric>,
  gap: Gap,
  heading: @Composable (Heading) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val spacing = Modifier.fillMaxWidth().padding(top = gapHeight(gap, style))
  when (block) {
    is Heading -> Box(Modifier.padding(top = gapHeight(gap, style))) { heading(block) }
    is Paragraph -> {
      val muted = colors.onSurfaceVariant
      val speaker = speakers[block.id]
      val text =
        remember(block, muted, notes, speaker) { paragraphText(block, muted, notes, speaker) }
      val described = block.segments.any { s -> s.runs.any { it.hasResponse() } }
      Text(
        text = text,
        inlineContent = notes.markers,
        modifier =
          if (described) {
            spacing.semantics { contentDescription = describe(block, responseLabel, speaker) }
          } else spacing,
        color = colors.onBackground,
        fontFamily = family,
        fontSize = scaled(BODY_SP, style),
        lineHeight = scaled(BODY_SP * BODY_LINE_HEIGHT, style),
        textAlign = TextAlign.Start,
        // A passage the book prints in Latin letters (Ladino) reads left to right. A Hebrew
        // paragraph may open with an English response, so its first letter does not decide.
        style =
          LocalTextStyle.current.copy(
            textDirection = if (hasHebrew(text.text)) TextDirection.Rtl else TextDirection.Ltr
          ),
      )
    }
    // The paragraph after a who-says line shows it; its own row stays, empty, so the list keeps one
    //  row per block.
    is Rubric if speakers.values.any { it === block } -> Unit
    is Rubric -> RubricView(block, style, notes, spacing)
    is Framed -> FramedView(block, style, family, notes, responseLabel, gap, heading)
    // flatten() has already replaced every Conditional with its contents.
    is Conditional -> Unit
  }
}

/**
 * An instruction or who-says line, in italics so neither reads as prayer. One that is a Hebrew
 * label and its English is spread across its line, the Hebrew at the left and the English at the
 * right.
 */
@Composable
private fun RubricView(rubric: Rubric, style: ReaderStyle, notes: NoteContext, spacing: Modifier) {
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  val text = remember(rubric, muted, notes) { rubricText(rubric, muted, notes) }
  val parts = remember(text) { bilingualParts(text) }
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    @Composable
    fun Part(part: AnnotatedString, modifier: Modifier, align: TextAlign) =
      Text(
        text = part,
        inlineContent = notes.markers,
        modifier = modifier,
        color = muted,
        fontSize = scaled(RUBRIC_SP, style),
        fontStyle = FontStyle.Italic,
        textAlign = align,
      )
    if (parts == null) {
      Part(text, spacing, TextAlign.Start)
    } else {
      Row(spacing.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Part(parts.first, Modifier.padding(end = 16.dp), TextAlign.Start)
        Part(parts.second, Modifier.weight(1f), TextAlign.End)
      }
    }
  }
}

/**
 * A passage the book prints in a frame: an outlined card holding its title, centered and bold as
 * printed, and its blocks, spaced among themselves as the text outside it is. It is one row of the
 * list, so the blocks inside it are not found by their index.
 */
@Composable
private fun FramedView(
  framed: Framed,
  style: ReaderStyle,
  family: FontFamily,
  notes: NoteContext,
  responseLabel: String,
  gap: Gap,
  heading: @Composable (Heading) -> Unit,
) {
  val inner = remember(framed) { flatten(framed.blocks) }
  val innerSpeakers = remember(inner) { speakers(inner) }
  val innerGaps = remember(inner, innerSpeakers) { gapsBefore(inner, innerSpeakers) }
  OutlinedCard(
    modifier = Modifier.fillMaxWidth().padding(top = gapHeight(gap, style)),
    colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent),
  ) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
      framed.title?.let {
        Text(
          text = it,
          modifier = Modifier.fillMaxWidth(),
          color = MaterialTheme.colorScheme.onBackground,
          fontFamily = family,
          fontWeight = FontWeight.Bold,
          fontSize = scaled(BODY_SP, style),
          textAlign = TextAlign.Center,
        )
      }
      inner.forEachIndexed { index, block ->
        BlockView(
          block,
          style,
          family,
          notes,
          responseLabel,
          innerSpeakers,
          innerGaps[index],
          heading,
        )
      }
    }
  }
}

/**
 * A centered [heading]. With [bookmarked], a toggle at its right shows whether it is bookmarked and
 * calls [onToggleBookmark]; the text keeps the toggle's width clear on both sides, so it stays
 * centered.
 */
@Composable
private fun HeadingView(
  heading: Heading,
  style: ReaderStyle,
  family: FontFamily,
  bookmarked: Set<String>?,
  onToggleBookmark: (String) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
    Text(
      text = heading.text,
      // TalkBack moves from heading to heading.
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = if (bookmarked != null) TOGGLE_DP.dp else 0.dp)
          .align(Alignment.Center)
          .semantics { heading() },
      color = colors.onBackground,
      fontFamily = family,
      fontWeight = FontWeight.Bold,
      fontSize = scaled(headingSize(heading.level), style),
      textAlign = TextAlign.Center,
      style = TextStyle(textDirection = TextDirection.Content),
    )
    if (bookmarked != null) {
      val on = heading.id in bookmarked
      // The column is right to left, so its start is the right edge.
      IconToggleButton(
        checked = on,
        onCheckedChange = { onToggleBookmark(heading.id) },
        modifier = Modifier.align(Alignment.CenterStart),
      ) {
        Icon(
          painterResource(if (on) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border),
          stringResource(R.string.reader_bookmark_heading, heading.text),
          // An unsaved heading's outline stays in the background of the text.
          tint = colors.onSurfaceVariant.copy(alpha = if (on) 1f else UNSAVED_ALPHA),
        )
      }
    }
  }
}

private fun scaled(sp: Float, style: ReaderStyle): TextUnit = (sp * style.scale).sp

private fun headingSize(level: Int): Float =
  when (level) {
    1 -> HEADING_ONE_SP
    2 -> HEADING_TWO_SP
    else -> HEADING_OTHER_SP
  }

internal fun rubricText(
  rubric: Rubric,
  muted: Color,
  notes: NoteContext? = null,
): AnnotatedString = buildAnnotatedString {
  appendRuns(rubric.runs, muted, notes)
  if (notes != null) appendInlineActions(rubric.runs, notes, muted)
  // The Hebrew font's letters are drawn larger than the English font's at the same size.
  HEBREW_WORDS.findAll(toAnnotatedString().text).forEach {
    addStyle(SpanStyle(fontSize = HEBREW_IN_ENGLISH.em), it.range.first, it.range.last + 1)
  }
}

/** How large Hebrew words are set within an instruction, against its English. */
internal const val HEBREW_IN_ENGLISH = 0.9f

/** A run of Hebrew letters and pointing, with the spaces, maqafs and gereshes within it. */
private val HEBREW_WORDS = Regex("""[\u0591-\u05F4]+(?:[ \u05BE'"‘’]+[\u0591-\u05F4]+)*""")

/**
 * [paragraph]'s text. A [speaker], the who-says line before it, opens it on the same line, muted,
 * in italics and at the size of an instruction, so the role and its words read as one line.
 */
internal fun paragraphText(
  paragraph: Paragraph,
  muted: Color,
  notes: NoteContext? = null,
  speaker: Rubric? = null,
): AnnotatedString = buildAnnotatedString {
  if (speaker != null) {
    // In the instructions' own font, not the prayer's.
    val label =
      SpanStyle(
        color = muted,
        fontStyle = FontStyle.Italic,
        fontSize = (RUBRIC_SP / BODY_SP).em,
        fontFamily = FontFamily.Default,
      )
    withStyle(label) { appendRuns(speaker.runs, muted, notes) }
    append(' ')
  }
  var endsInLine = false
  paragraph.segments.forEachIndexed { index, segment ->
    if (index > 0) append(if (endsInLine) '\n' else ' ')
    appendRuns(segment.runs, muted, notes)
    endsInLine = notes != null && appendInlineActions(segment.runs, notes, muted)
  }
}

/**
 * The runs that a variant, choice, chosen, link or conditional run shows until the prayer is
 * resolved: the Rhodesli wording, the first option, the conditional words, and so on. Null for the
 * other kinds of run.
 */
internal fun Run.shown(): List<Run>? =
  when (this) {
    is Variant -> byCustom[Custom.RHODESLI].orEmpty()
    is Choice -> options.first().runs
    is Chosen -> runs
    is Link -> runs
    is ConditionalRun -> runs
    is Series ->
      items.flatMapIndexed { index, item ->
        if (index == 0) item.first else listOf(TextRun(separator)) + item.following
      }
    is TextRun,
    is Response,
    is Aside,
    is NoteRef -> null
  }

/**
 * Appends [runs]. A [Response] is in parentheses and muted, and an [Aside] also in italics, as
 * instructions are. A run that stands for a word or more of its own (a response, variant, choice or
 * link) is set off from its neighbors by a space where the neighboring text has none.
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
      is Aside -> {
        padWithSpace()
        withStyle(SpanStyle(color = muted, fontStyle = FontStyle.Italic)) {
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

private fun hasHebrew(text: String): Boolean = text.any { it in HEBREW_BLOCK }

private val HEBREW_BLOCK = '\u0590'..'\u05FF'

private fun Run.hasResponse(): Boolean =
  this is Response || shown().orEmpty().any { it.hasResponse() }

/**
 * What a screen reader says for [paragraph]: its text, with [responseLabel] said before each
 * response, since the parentheses carry no meaning.
 */
internal fun describe(
  paragraph: Paragraph,
  responseLabel: String,
  speaker: Rubric? = null,
): String {
  val words = paragraph.segments.joinToString(" ") { s -> describeRuns(s.runs, responseLabel) }
  val who = speaker?.let { describeRuns(it.runs, responseLabel) + " " }.orEmpty()
  return (who + words).trim()
}

/**
 * Each who-says line that the paragraph after it opens (see [paragraphText]), by that paragraph's
 * id. A who-says line before anything else stays a line of its own.
 */
internal fun speakers(blocks: List<Block>): Map<String, Rubric> =
  blocks
    .zipWithNext()
    .mapNotNull { (line, next) ->
      if (line is Rubric && line.role == RubricRole.WHO_SAYS && next is Paragraph) next.id to line
      else null
    }
    .toMap()

private fun describeRuns(runs: List<Run>, responseLabel: String): String =
  runs.joinToString("") { run ->
    when (run) {
      is TextRun -> run.text
      is Response -> " $responseLabel: ${describeRuns(run.runs, responseLabel)} "
      is Aside -> " (${describeRuns(run.runs, responseLabel)}) "
      is NoteRef -> ""
      else -> describeRuns(run.shown().orEmpty(), responseLabel)
    }
  }
