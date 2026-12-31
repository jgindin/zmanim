/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.buildlogic

import java.time.Year
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * The year of the build. A value source, so that a build that reuses the configuration cache reads
 * the clock again instead of keeping the year the cache was stored in.
 */
abstract class BuildYear : ValueSource<String, ValueSourceParameters.None> {
  override fun obtain(): String = Year.now().value.toString()
}

/**
 * Fills the About page template's `@@VERSION@@` and `@@YEAR@@` placeholders, and writes the page
 * into an assets root at [assetPath].
 */
@CacheableTask
abstract class AboutPageTask : DefaultTask() {

  @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val template: RegularFileProperty

  @get:Input abstract val assetPath: Property<String>

  @get:Input abstract val versionName: Property<String>

  @get:Input abstract val year: Property<String>

  @get:OutputDirectory abstract val outputDir: DirectoryProperty

  @TaskAction
  fun generate() {
    val page =
      template
        .get()
        .asFile
        .readText()
        .replace("@@VERSION@@", versionName.get())
        .replace("@@YEAR@@", year.get())
    val output = outputDir.get().file(assetPath.get()).asFile
    output.parentFile.mkdirs()
    output.writeText(page)
  }
}
