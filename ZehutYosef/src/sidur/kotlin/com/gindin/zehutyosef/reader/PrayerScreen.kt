/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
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
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.Run
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant
import com.gindin.zehutyosef.R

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
 * left-to-right text. Runs that need a day or a choice to be settled show the Rhodesli wording and
 * the first option until the prayer is resolved.
 */
@Composable
fun PrayerScreen(prayer: Prayer, style: ReaderStyle) {
  ReaderTheme(style.theme) { PrayerContent(prayer, style) }
}

@Composable
private fun PrayerContent(prayer: Prayer, style: ReaderStyle) {
  val colors = MaterialTheme.colorScheme
  val blocks = remember(prayer) { flatten(prayer.blocks) }
  val responseLabel = stringResource(R.string.reader_response_description)
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    Box(Modifier.fillMaxSize().background(colors.background)) {
      val insets = WindowInsets.safeDrawing.asPaddingValues()
      LazyColumn(
        contentPadding =
          PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = insets.calculateTopPadding() + 12.dp,
            bottom = insets.calculateBottomPadding() + 12.dp,
          ),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(blocks, key = { it.id }) { block -> BlockView(block, style, responseLabel) }
      }
    }
  }
}

@Composable
private fun BlockView(
  block: Block,
  style: ReaderStyle,
  responseLabel: String,
) {
  val colors = MaterialTheme.colorScheme
  val spacing = Modifier.fillMaxWidth().padding(vertical = 8.dp)
  when (block) {
    is Heading ->
      Text(
        text = block.text,
        modifier = spacing,
        color = colors.onBackground,
        fontFamily = HebrewFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = scaled(headingSize(block.level), style),
        textAlign = TextAlign.Center,
        style = TextStyle(textDirection = TextDirection.Content),
      )
    is Paragraph -> {
      val muted = colors.onSurfaceVariant
      val text = remember(block, muted) { paragraphText(block, muted) }
      val described = block.segments.any { s -> s.runs.any { it.hasResponse() } }
      Text(
        text = text,
        modifier =
          if (described) spacing.semantics { contentDescription = describe(block, responseLabel) }
          else spacing,
        color = colors.onBackground,
        fontFamily = HebrewFontFamily,
        fontSize = scaled(BODY_SP, style),
        lineHeight = scaled(BODY_SP * BODY_LINE_HEIGHT, style),
        textAlign = TextAlign.Start,
      )
    }
    is Rubric ->
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
          text = buildAnnotatedString { appendRuns(block.runs, colors.onSurfaceVariant) },
          modifier = spacing,
          color = colors.onSurfaceVariant,
          fontSize = scaled(RUBRIC_SP, style),
          textAlign = TextAlign.Start,
        )
      }
    // flatten() has already replaced every Conditional with its contents.
    is Conditional -> Unit
  }
}

private fun scaled(sp: Float, style: ReaderStyle): TextUnit = (sp * style.textScale).sp

private fun headingSize(level: Int): Float =
  when (level) {
    1 -> HEADING_ONE_SP
    2 -> HEADING_TWO_SP
    else -> HEADING_OTHER_SP
  }

internal fun paragraphText(paragraph: Paragraph, muted: Color): AnnotatedString =
  buildAnnotatedString {
    paragraph.segments.forEachIndexed { index, segment ->
      if (index > 0) append(' ')
      appendRuns(segment.runs, muted)
    }
  }

/**
 * The runs that a variant, choice, chosen or link shows until the prayer is resolved: the Rhodesli
 * wording, the first option, and so on. Null for the other kinds of run.
 */
private fun Run.shown(): List<Run>? =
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
private fun AnnotatedString.Builder.appendRuns(runs: List<Run>, muted: Color) {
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
          appendRuns(run.runs, muted)
          append(')')
        }
        afterInline = true
      }
      // Notes get their markers later.
      is NoteRef -> Unit
      else -> {
        padWithSpace()
        appendRuns(run.shown().orEmpty(), muted)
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
