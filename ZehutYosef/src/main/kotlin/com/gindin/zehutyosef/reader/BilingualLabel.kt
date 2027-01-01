/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.text.AnnotatedString

/**
 * [text] as a Hebrew label and its English, when it is one of each: all its Hebrew letters, then
 * all its English ones, or the other way round. Each part keeps the punctuation that follows its
 * words; the parts are trimmed. Nothing when the scripts mix or [text] has only one.
 */
internal fun bilingualParts(text: AnnotatedString): Pair<AnnotatedString, AnnotatedString>? {
  val chars = text.text
  val hebrew = chars.indices.filter { chars[it] in HEBREW_LETTERS }
  val english = chars.indices.filter { chars[it].isLatinLetter() }
  val hebrewFirst = hebrew.isNotEmpty() && english.isNotEmpty() && hebrew.last() < english.first()
  val englishFirst = hebrew.isNotEmpty() && english.isNotEmpty() && english.last() < hebrew.first()
  if (!hebrewFirst && !englishFirst) return null
  // The parts meet at the first space after the first part's last letter.
  val firstEnds = if (hebrewFirst) hebrew.last() else english.last()
  val secondStarts = if (hebrewFirst) english.first() else hebrew.first()
  val split =
    (firstEnds until secondStarts).firstOrNull { chars[it].isWhitespace() } ?: secondStarts
  val first = text.subSequence(0, split).trimmed()
  val second = text.subSequence(split, chars.length).trimmed()
  return if (hebrewFirst) first to second else second to first
}

private fun AnnotatedString.trimmed(): AnnotatedString {
  val start = text.indexOfFirst { !it.isWhitespace() }
  val end = text.indexOfLast { !it.isWhitespace() } + 1
  return subSequence(start, end)
}

private fun Char.isLatinLetter() = Character.UnicodeScript.of(code) == Character.UnicodeScript.LATIN

private val HEBREW_LETTERS = '\u05D0'..'\u05EA'
