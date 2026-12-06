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
  private val repository =
    BookRepository(ApplicationProvider.getApplicationContext<android.content.Context>().assets)

  @Test
  fun loadsSampleBook() {
    val book = repository.book()
    assertTrue(book.sections.isNotEmpty())

    val prayer = repository.prayer("mincha")
    assertEquals("mincha", prayer.id)
    assertEquals("Sample prayer", prayer.title)
    assertTrue(prayer.blocks.isNotEmpty())
  }
}
