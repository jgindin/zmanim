/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The About page the app ships is the template with the build's version and year filled in. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_AboutPage {

  private val page =
    ApplicationProvider.getApplicationContext<Context>()
      .assets
      .open("com/gindin/zmanim/android/about.html")
      .bufferedReader()
      .use { it.readText() }

  @Test
  fun showsTheVersionOfThisBuild() {
    assertTrue(page, page.contains("Version ${BuildConfig.VERSION_NAME}"))
  }

  @Test
  fun copyrightRunsToTheYearOfThisBuild() {
    // The page is generated before the tests run, so on 1 January it may still carry the year the
    //  build started in.
    val today = LocalDate.now()
    val years = if (today.dayOfYear == 1) listOf(today.year - 1, today.year) else listOf(today.year)
    assertTrue(page, years.any { page.contains("2009-$it Jay R. Gindin") })
  }

  @Test
  fun hasNoPlaceholderLeft() {
    assertFalse(page, page.contains("@@"))
  }
}
