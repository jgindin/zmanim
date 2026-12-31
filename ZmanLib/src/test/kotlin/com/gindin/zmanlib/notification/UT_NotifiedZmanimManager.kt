/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanlib.notification

import com.gindin.zmanlib.zman.Zmanim
import java.io.File
import java.util.Calendar
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class UT_NotifiedZmanimManager {

  private val held = mutableListOf<NotifiedZmanim>()

  private val manager = NotifiedZmanim.Manager(held)

  private val today: Calendar = Calendar.getInstance()

  private val yesterday: Calendar = daysAgo(1)

  private val longAgo: Calendar = daysAgo(10)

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

  @Test
  fun initHoldsOneRecordForEachDayHoweverOftenItRuns(@TempDir filesDir: File) {
    saveFromAnotherManager(filesDir, today, Zmanim.Type.Shkia)
    saveFromAnotherManager(filesDir, yesterday, Zmanim.Type.Hanetz)

    repeat(3) { manager.init(filesDir) }

    assertEquals(2, held.size)
  }

  @Test
  fun aTypeNotifiedSinceTheLastSaveSurvivesALaterInit(@TempDir filesDir: File) {
    manager.init(filesDir)
    val record = manager.get(today)
    record.notified(Zmanim.Type.Hanetz)
    manager.save(record)
    record.notified(Zmanim.Type.Shkia)

    manager.init(filesDir)

    assertSame(record, manager.get(today))
    assertTrue(record.contains(Zmanim.Type.Hanetz))
    assertTrue(record.contains(Zmanim.Type.Shkia))
  }

  @Test
  fun initAddsTheTypesInAFileToTheRecordAlreadyHeldForItsDay(@TempDir filesDir: File) {
    saveFromAnotherManager(filesDir, today, Zmanim.Type.Hanetz)
    val record = manager.get(today)
    record.notified(Zmanim.Type.Shkia)

    manager.init(filesDir)

    assertSame(record, manager.get(today))
    assertTrue(record.contains(Zmanim.Type.Hanetz))
    assertTrue(record.contains(Zmanim.Type.Shkia))
  }

  @Test
  fun initDropsTheRecordOfAFileItDeletesAsTooOld(@TempDir filesDir: File) {
    manager.init(filesDir)
    val record = manager.get(longAgo)
    record.notified(Zmanim.Type.Shkia)
    manager.save(record)
    filesDir.listFiles()!!.forEach { assertTrue(it.setLastModified(longAgo.timeInMillis)) }

    manager.init(filesDir)

    assertFalse(manager.get(longAgo).contains(Zmanim.Type.Shkia))
  }

  @Test
  fun initDropsOnlyTheEmptyRecordsOfDaysBeforeThoseItKeeps(@TempDir filesDir: File) {
    val empty = manager.get(longAgo)
    val recent = manager.get(yesterday)
    val unsaved = manager.get(daysAgo(11)).apply { notified(Zmanim.Type.Shkia) }

    manager.init(filesDir)

    assertNotSame(empty, manager.get(longAgo))
    assertSame(recent, manager.get(yesterday))
    assertSame(unsaved, manager.get(daysAgo(11)))
  }

  private fun saveFromAnotherManager(filesDir: File, day: Calendar, type: Zmanim.Type) {
    val other = NotifiedZmanim.Manager()
    other.init(filesDir)
    other.save(other.get(day).apply { notified(type) })
  }

  private fun daysAgo(days: Int): Calendar =
    Calendar.getInstance().apply { add(Calendar.DATE, -days) }
}
