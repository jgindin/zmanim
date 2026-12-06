/*
 * Copyright (c) 2026. Jay R. Gindin
 */

// Applies the Kotlin Multiplatform plugin from build-logic so that it comes from the same copy of
//  the Kotlin Gradle plugin as the other modules' (see build-logic/build.gradle.kts).
//  Gradle loads one copy per place a plugin is applied from, and the Kotlin Gradle plugin does not
//  support being loaded more than once in a build; the Android plugins also have to share a copy
//  of it to see AGP's classes.

import com.ncorti.ktfmt.gradle.tasks.KtfmtCheckTask
import com.ncorti.ktfmt.gradle.tasks.KtfmtFormatTask
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
  id("org.jetbrains.kotlin.multiplatform")
  // Android lint for the Android target (see :ZmanUtils' `checkNewApi`). It is applied here, not
  //  in the module, because build-logic is what puts AGP, and so this plugin, on the classpath.
  id("com.android.lint")
  id("zmanim.static-analysis-conventions")
}

// ktfmt skips the android* source sets of a module that applies this plugin before the Android
//  library plugin (it decides when the Kotlin plugin is applied), so the Android target's sources
//  would never be formatted or checked. These tasks cover them under the same top-level tasks.
extensions.configure<KotlinMultiplatformExtension> {
  sourceSets.configureEach {
    if (!name.startsWith("android")) return@configureEach
    val suffix = "Kmp" + name.replaceFirstChar(Char::uppercaseChar)
    val dirs = kotlin.sourceDirectories
    val check =
      tasks.register<KtfmtCheckTask>("ktfmtCheck$suffix") {
        description =
          "Run Ktfmt formatter validation for sourceSet 'kmp $name' on project '${project.name}'"
        setSource(dirs)
        setIncludes(listOf("**/*.kt", "**/*.kts"))
      }
    val format =
      tasks.register<KtfmtFormatTask>("ktfmtFormat$suffix") {
        description = "Run Ktfmt formatter for sourceSet 'kmp $name' on project '${project.name}'"
        setSource(dirs)
        setIncludes(listOf("**/*.kt", "**/*.kts"))
      }
    tasks.named("ktfmtCheck") { dependsOn(check) }
    tasks.named("ktfmtFormat") { dependsOn(format) }
  }
}
