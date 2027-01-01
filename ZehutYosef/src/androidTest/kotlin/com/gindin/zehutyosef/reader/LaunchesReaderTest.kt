/*
 * Copyright (c) 2027. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The app's launcher icon opens the reader, in whichever flavor is being tested. Location is
 * granted first, so the reader's one-time permission dialog doesn't cover it.
 */
@RunWith(AndroidJUnit4::class)
class LaunchesReaderTest {
  @get:Rule
  val location: GrantPermissionRule =
    GrantPermissionRule.grant(android.Manifest.permission.ACCESS_COARSE_LOCATION)

  @Test
  fun theLauncherOpensTheReader() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
    assertNotNull(launch)
    assertEquals(ReaderActivity::class.java.name, launch!!.component!!.className)

    ActivityScenario.launch<ReaderActivity>(launch).use {
      assertEquals(Lifecycle.State.RESUMED, it.state)
    }
  }
}
