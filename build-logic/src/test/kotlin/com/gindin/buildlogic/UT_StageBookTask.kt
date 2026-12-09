/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.buildlogic

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.gradle.testfixtures.ProjectBuilder

class UT_StageBookTask {

  private fun stage(vararg files: Pair<String, String>): File {
    val root = createTempDirectory()
    val source = File(root, "generated").apply { mkdirs() }
    files.forEach { (name, text) -> File(source, name).writeText(text) }
    val assets = File(root, "assets").apply { mkdirs() }
    // A file left from an earlier build must not survive.
    File(assets, "book").apply { mkdirs() }.let { File(it, "stale.json").writeText("{}") }

    val project = ProjectBuilder.builder().withProjectDir(root).build()
    val task =
      project.tasks.register("stageBook", StageBookTask::class.java).get().apply {
        this.source.set(source)
        assetsDir.set(assets)
      }
    task.stage()
    return File(assets, "book")
  }

  private fun createTempDirectory(): File =
    kotlin.io.path.createTempDirectory("stage-book").toFile().apply { deleteOnExit() }

  @Test
  fun onlyTheBooksJsonFilesAreStaged() {
    val book =
      stage(
        "book.json" to "{}",
        "mincha.json" to "{\"a\":1}",
        "report.md" to "converter notes",
        "notes.txt" to "x",
      )

    assertEquals(listOf("book.json", "mincha.json"), book.list().orEmpty().sorted())
    assertEquals("{\"a\":1}", File(book, "mincha.json").readText())
  }

  @Test
  fun aFileOfAnEarlierBuildIsRemoved() {
    val book = stage("book.json" to "{}")

    assertFalse(File(book, "stale.json").exists())
  }
}
