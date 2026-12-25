/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanlib.notification

import com.gindin.zmanlib.zman.Zmanim
import java.io.File
import java.util.Calendar
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class UT_NotifiedZmanimManager {

  private val manager = NotifiedZmanim.Manager()

  private val today: Calendar = Calendar.getInstance()

  @Test
  fun aRecordOutlivesItsDeletedFileUntilTheManagerForgetsIt(@TempDir filesDir: File) {
    manager.init(filesDir)
    val record = manager.get(today)
    record.notified(Zmanim.Type.Shkia)
    manager.save(record)

    filesDir.listFiles()!!.forEach { it.delete() }
    manager.init(filesDir)
    assertTrue(manager.get(today).contains(Zmanim.Type.Shkia))

    manager.forget()
    manager.init(filesDir)

    assertFalse(manager.get(today).contains(Zmanim.Type.Shkia))
  }
}
