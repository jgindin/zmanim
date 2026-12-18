/*
 * Copyright (c) 2026. Jay R. Gindin
 */

import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
  id("zmanim.kotlin-multiplatform-conventions")
  alias(libs.plugins.android.kotlin.multiplatform.library)
  id("zmanim.kotlin-serialization-conventions")
}

// The private repository substitutes this module by coordinates.
group = "com.gindin.zmanim"

kotlin {
  explicitApi()

  jvmToolchain(21)

  jvm()

  android {
    namespace = "com.gindin.prayerengine"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    minSdk = 24

    lint { checkOnly += "NewApi" }
    enableCoreLibraryDesugaring = true
  }

  // The day rules read :ZmanLib's Hebrew calendar, a plain JVM module that common code cannot
  //  reference, so they live in a source set shared by the two JVM-based targets (the plain JVM one
  //  and Android).
  @OptIn(ExperimentalKotlinGradlePluginApi::class)
  applyDefaultHierarchyTemplate {
    common {
      group("jvmCommon") {
        withJvm()
        withCompilations { it.platformType == KotlinPlatformType.androidJvm }
      }
    }
  }

  sourceSets {
    commonMain.dependencies { implementation(libs.kotlinx.serialization.json) }
    // `api`: ZmanLibRules' constructor takes a HebrewDate, a :ZmanLib type.
    getByName("jvmCommonMain").dependencies { api(project(":ZmanLib")) }
    commonTest.dependencies { implementation(libs.kotlin.test) }
    jvmTest.dependencies {
      implementation(libs.junit.jupiter)
      runtimeOnly(libs.junit.platform.launcher)
    }
  }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }

// Kotlin Multiplatform registers no plain `test` task, so a project-wide `./gradlew test` would
//  skip this module without this lifecycle task.
tasks.register("test") {
  group = "verification"
  description = "Runs the tests of every target in this module."
  dependsOn("allTests")
}

dependencies { "coreLibraryDesugaring"(libs.desugar.jdk.libs) }

// The same name as the apps' NewApi check, so that `./gradlew checkNewApi` runs all of them.
tasks.register("checkNewApi") {
  group = "verification"
  description = "Runs lint's NewApi check on the Android target."
  dependsOn("lintAndroidMain")
}
