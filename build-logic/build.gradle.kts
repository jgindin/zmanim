/*
 * Copyright (c) 2026. Jay R. Gindin
 */

plugins {
  `kotlin-dsl`
  alias(libs.plugins.ktfmt)
  alias(libs.plugins.detekt)
}

// Same formatter and detekt setup as the modules get from zmanim.static-analysis-conventions, which
//  cannot be applied to the build that defines it.
ktfmt {
  googleStyle()
  maxWidth.set(100)
}

detekt {
  // build-logic is its own build, so the shared config is reached relative to it.
  config.setFrom(file("../config/detekt/detekt.yml"))
  buildUponDefaultConfig = true
}

// NOTE: repositories for this build are declared centrally in settings.gradle.kts'
//  dependencyResolutionManagement block, alongside the version catalog wiring.

dependencies {
  // A precompiled script plugin that declares `plugins { id("...") }` needs that plugin's
  //  implementation artifact as a real (not compileOnly) dependency: it is what the generated
  //  Kotlin DSL accessors compile against here, and it is also what carries the plugin onto the
  //  classpath of the projects that apply our convention plugin.
  implementation(libs.android.gradlePlugin)
  implementation(libs.moallemi.advanced.build.version.gradlePlugin)
  implementation(libs.roborazzi.gradlePlugin)
  implementation(libs.ktfmt.gradlePlugin)
  implementation(libs.detekt.gradlePlugin)

  // AGP's built-in Kotlin support (what lets the app modules compile Kotlin) uses the Kotlin Gradle
  //  plugin, and it can only reach AGP's classes if both come from this one classpath. The Kotlin
  //  library modules apply the plugin from here too (see the zmanim.*-conventions plugins), so that
  //  the build only ever has one copy of it. The serialization and Compose compiler plugins depend
  //  on it, so they come from here as well; the modules apply them through the
  //  zmanim.kotlin-serialization-conventions and zmanim.compose-conventions plugins.
  implementation(libs.kotlin.gradlePlugin)
  implementation(libs.kotlin.serialization.gradlePlugin)
  implementation(libs.kotlin.compose.gradlePlugin)
  // KSP runs kotlin-inject's code generator; it hooks into the Kotlin Gradle plugin above, so it
  //  comes from this classpath too, through zmanim.ksp-conventions.
  implementation(libs.ksp.gradlePlugin)

  testImplementation(libs.kotlin.test)
  testImplementation(libs.junit.jupiter)
  testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test { useJUnitPlatform() }
