/*
 * Copyright (c) 2026. Jay R. Gindin
 */

plugins {
  id("zmanim.kotlin-multiplatform-conventions")
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.kotlin.serialization)
}

// The private repository substitutes this module by coordinates.
group = "com.gindin.zmanim"

kotlin {
  explicitApi()

  jvmToolchain(21)

  jvm()

  android {
    namespace = "com.gindin.prayerengine"
    compileSdk = 36
    minSdk = 24

    lint { checkOnly += "NewApi" }
    enableCoreLibraryDesugaring = true
  }

  sourceSets {
    commonMain.dependencies { implementation(libs.kotlinx.serialization.json) }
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
