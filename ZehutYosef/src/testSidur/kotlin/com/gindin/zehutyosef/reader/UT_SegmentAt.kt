/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.compose.ui.graphics.Color
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.TextRun
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which segment of a paragraph a character offset in its drawn text belongs to. */
class UT_SegmentAt {
  private val muted = Color.Gray

  // Drawn as "aaa bbbb cc".
  private val paragraph =
    Paragraph(
      "p",
      listOf(
        Segment("s1", listOf(TextRun("aaa"))),
        Segment("s2", listOf(TextRun("bbbb"))),
        Segment("s3", listOf(TextRun("cc"))),
      ),
    )

  @Test
  fun offsetsMapToTheirSegments() {
    fun at(offset: Int) = segmentIdAt(paragraph, offset, muted)
    val drawn = paragraphText(paragraph, muted).text
    val second = drawn.indexOf("bbbb")
    val third = drawn.indexOf("cc")
    assertEquals("s1", at(0))
    assertEquals("s1", at(second - 1))
    assertEquals("s2", at(second))
    assertEquals("s2", at(third - 1))
    assertEquals("s3", at(third))
    assertEquals("s3", at(drawn.length + drawn.length))
  }
}
