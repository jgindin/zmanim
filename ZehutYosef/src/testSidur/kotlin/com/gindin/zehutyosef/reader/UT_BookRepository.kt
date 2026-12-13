/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_BookRepository {

  /**
   * Reads the book the app bundles. That is the real siddur when `zehutyosef.textDir` is set, so
   * this asserts only what any book has, never its text.
   */
  @Test
  fun readsTheBundledBook() {
    val repository =
      BookRepository(ApplicationProvider.getApplicationContext<android.content.Context>().assets)

    assertTrue(repository.book().sections.isNotEmpty())
    assertEquals("mincha", repository.prayer("mincha").id)
  }

  @Test
  fun readsTheSampleBook() {
    val prayer = sampleBook().prayer("mincha")

    assertEquals("mincha", prayer.id)
    assertEquals("Sample prayer", prayer.title)
    assertTrue(prayer.blocks.isNotEmpty())
  }
}
