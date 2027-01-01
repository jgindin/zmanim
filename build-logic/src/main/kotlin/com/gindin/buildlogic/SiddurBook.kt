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

/** The product flavor of the Bar Mitzvah app, whose book is a few of the siddur's prayers. */
private const val BAR_MITZVAH_FLAVOR = "barMitzvah"

/** Where in the text repository's `generated/` the Bar Mitzvah app's book is written. */
private const val BAR_MITZVAH_BOOK_DIR = "barMitzvah"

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
 * Gives each variant its book as the assets `book/book.json` and `book/<prayerId>.json`. When the
 * Gradle property `zehutyosef.textDir` is set (the real text lives in a private repository), the
 * `sidur` variants' book comes from its `generated/`, the whole siddur, and the `barMitzvah`
 * variants' from `generated/barMitzvah/`, the few prayers that app holds; without it both bundle
 * the invented sample book in `sample-book/`.
 *
 * Without the property, a `release` build would ship the sample, so `checkSiddurTextSource` stops
 * it before its assets are merged, so the packaging fails. It is not tied to the earlier steps,
 * because `checkR8KeptNames` and `checkNewApi` build the release variant only to inspect R8's
 * output and lint, and never package the assets. The debug and `releaseCheck` builds (debug-signed,
 * never shipped; CI runs the latter without the private text) bundle whichever book the property
 * selects. The unit and screenshot tests read the sample from `sample-book/` directly, so they and
 * their committed screenshots never see the real text.
 */
fun Project.zmanimSiddurBook() {
  val textDir = providers.gradleProperty(TEXT_DIR_PROPERTY)
  val missing = !textDir.isPresent

  val check =
    tasks.register("checkSiddurTextSource") {
      group = "verification"
      description = "Fails when a release build has no real siddur text to bundle."
      doLast {
        if (missing) {
          throw GradleException(
            "$TEXT_DIR_PROPERTY is not set: a release build needs the real text " +
              "(see docs/modernization/phase3/phase-3-design.md 6.1)"
          )
        }
      }
    }

  val sampleBook = layout.projectDirectory.dir("sample-book")
  val androidComponents = extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
  androidComponents.onVariants { variant: ApplicationVariant ->
    val capitalizedName = variant.name.replaceFirstChar { it.uppercase() }
    val generated =
      if (variant.flavorName == BAR_MITZVAH_FLAVOR) "generated/$BAR_MITZVAH_BOOK_DIR"
      else "generated"
    val stage =
      tasks.register("stage${capitalizedName}Book", StageBookTask::class.java) {
        source.set(
          textDir.map { layout.projectDirectory.dir(it).dir(generated) }.orElse(sampleBook)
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
