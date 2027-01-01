/*
 * Copyright (c) 2027. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gindin.zehutyosef.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Whether each app's drawer offers the book's sections under "All prayers". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_AllPrayersRow {
  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun onlyTheSiddurListsAllPrayers() {
    assertEquals(
      context.packageName != BAR_MITZVAH_APP,
      context.resources.getBoolean(R.bool.reader_lists_all_prayers),
    )
  }
}

/** The Bar Mitzvah app holds four prayers, which its drawer's Today section already lists. */
private const val BAR_MITZVAH_APP = "com.gindin.barmitzvah"
