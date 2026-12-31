/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android

import android.os.Looper
import android.os.StrictMode
import android.os.strictmode.Violation
import org.robolectric.Shadows.shadowOf

/**
 * The disk reads and writes that StrictMode reports while [block] runs on the main thread, as the
 * debug build's StrictMode logs them. Under Robolectric, file reads through `java.io` run on the
 * desktop JVM, which never tells StrictMode; what it reports are the framework's own checks, such
 * as the one that creates the app's files directory on the first `getFilesDir()`. Needs API 28 or
 * later, for the violation listener.
 */
fun diskAccessDuring(block: () -> Unit): List<Violation> {
  val reported = mutableListOf<Violation>()
  val before = StrictMode.getThreadPolicy()
  StrictMode.setThreadPolicy(
    StrictMode.ThreadPolicy.Builder()
      .detectDiskReads()
      .detectDiskWrites()
      .penaltyListener(Runnable::run) { reported += it }
      .build()
  )
  try {
    block()
    // StrictMode times a violation before it reports it, through a message on the main looper.
    shadowOf(Looper.getMainLooper()).idle()
  } finally {
    StrictMode.setThreadPolicy(before)
  }
  return reported
}
