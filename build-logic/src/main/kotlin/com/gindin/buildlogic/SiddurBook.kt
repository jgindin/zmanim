/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.buildlogic

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.ApplicationVariant
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Gradle property naming the checkout of the private repository that holds the real siddur. */
private const val TEXT_DIR_PROPERTY = "zehutyosef.textDir"

/** The product flavor that carries the siddur. */
private const val SIDUR_FLAVOR = "sidur"

/**
 * Copies the JSON files of a directory of book files into the `book/` folder of a generated assets
 * directory. The text repository's `generated/` directory also holds the converter's report, which
 * is not part of the book and stays out of the app.
 */
abstract class StageBookTask @Inject constructor(private val files: FileSystemOperations) :
  DefaultTask() {

  @get:InputDirectory
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val source: DirectoryProperty

  @get:OutputDirectory abstract val assetsDir: DirectoryProperty

  @TaskAction
  fun stage() {
    files.sync {
      from(source) { include("*.json") }
      into(assetsDir.dir("book"))
    }
  }
}

/**
 * Gives the `sidur` variants their book as the assets `book/book.json` and `book/<prayerId>.json`.
 * They come from `<zehutyosef.textDir>/generated/` when that Gradle property is set (the real text
 * lives in a private repository), and from the invented sample book in `sample-book/` otherwise.
 *
 * Without the property, a `release` build of the flavor would ship the sample, so
 * `checkSiddurTextSource` stops it before its assets are merged, so the packaging fails. It is not
 * tied to the earlier steps, because `checkR8KeptNames` and `checkNewApi` build the release variant
 * only to inspect R8's output and lint, and never package the assets. The debug and `releaseCheck`
 * builds (debug-signed, never shipped; CI runs the latter without the private text) bundle
 * whichever book the property selects. The unit and screenshot tests read the sample from
 * `sample-book/` directly, so they and their committed screenshots never see the real text.
 */
fun Project.zmanimSiddurBook() {
  val textDir = providers.gradleProperty(TEXT_DIR_PROPERTY)
  val missing = !textDir.isPresent

  val check =
    tasks.register("checkSiddurTextSource") {
      group = "verification"
      description = "Fails when a sidur release build has no real siddur text to bundle."
      doLast {
        if (missing) {
          throw GradleException(
            "$TEXT_DIR_PROPERTY is not set: a sidur release build needs the real text " +
              "(see docs/modernization/phase3/phase-3-design.md 6.1)"
          )
        }
      }
    }

  val sampleBook = layout.projectDirectory.dir("sample-book")
  val androidComponents = extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
  androidComponents.onVariants(androidComponents.selector().withFlavor("sidur" to SIDUR_FLAVOR)) {
    variant: ApplicationVariant ->
    val capitalizedName = variant.name.replaceFirstChar { it.uppercase() }
    val stage =
      tasks.register("stage${capitalizedName}Book", StageBookTask::class.java) {
        source.set(
          textDir.map { layout.projectDirectory.dir(it).dir("generated") }.orElse(sampleBook)
        )
      }
    variant.sources.assets?.addGeneratedSourceDirectory(stage, StageBookTask::assetsDir)

    if (missing && variant.buildType == "release") {
      tasks
        .matching { it.name == "merge${capitalizedName}Assets" }
        .configureEach { dependsOn(check) }
    }
  }
}
