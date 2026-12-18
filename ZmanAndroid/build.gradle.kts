/*
 * Copyright (c) 2026. Jay R. Gindin
 */

plugins {
  id("zmanim.kotlin-multiplatform-conventions")
  alias(libs.plugins.android.kotlin.multiplatform.library)
}

kotlin {
  explicitApi()

  jvmToolchain(21)

  android {
    namespace = "com.gindin.zmanandroid"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    minSdk = 24

    // Only NewApi: this module's code ships in the apps, so a call above minSdk crashes them on old
    //  devices, and its host tests cannot notice because the desktop JVM has every java.* API. The
    //  apps' vital lint does not look into their dependencies, so this module checks its own code.
    //  Desugaring is declared, as the apps that ship this code declare it, so that lint accepts the
    //  Java 8+ APIs it backports, such as java.time.
    lint { checkOnly += "NewApi" }
    enableCoreLibraryDesugaring = true

    withHostTest { isIncludeAndroidResources = true }
  }

  sourceSets {
    androidMain.dependencies {
      // Exposed by FusedLocationSource's public API (LocationSource, ElevationPolicy,
      //  LocationRequest, ResolvableApiException, Flow), so consumers need them on their compile
      //  classpath.
      api(project(":ZmanLib"))
      api(libs.play.services.location)
      api(libs.kotlinx.coroutines.core)
      implementation(libs.androidx.core)
    }
    getByName("androidHostTest") {
      dependencies {
        implementation(libs.junit)
        implementation(libs.kosherjava.zmanim)
        implementation(libs.robolectric)
        implementation(libs.androidx.test.core)
        implementation(libs.mockito.core)
        implementation(libs.kotlinx.coroutines.test)
        runtimeOnly(libs.junit.vintage.engine)
        runtimeOnly(libs.junit.platform.launcher)
      }
    }
  }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }

// Kotlin Multiplatform names its test tasks per target and registers no plain `test` task, so a
//  project-wide `./gradlew test` would silently skip this module. This lifecycle task keeps that
//  command running every target's tests, matching the other modules.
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
