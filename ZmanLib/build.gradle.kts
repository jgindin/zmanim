/*
 * Copyright (c) 2026. Jay R. Gindin
 */

plugins {
  id("zmanim.java-library-conventions")
  id("zmanim.animalsniffer-conventions")
}

kotlin {
  explicitApi()

  jvmToolchain(21)
}

dependencies {
  api(fileTree(mapOf("include" to listOf("*.jar"), "dir" to "libs")))
  implementation(project(":ZmanUtils"))
  implementation(libs.kosherjava.zmanim)
  implementation(libs.jetbrains.annotations)
  implementation(libs.kotlinx.serialization.json)
  // The location types expose Flow, so callers need it on their compile classpath too.
  api(libs.kotlinx.coroutines.core)

  testImplementation(libs.junit.jupiter)
  testImplementation(libs.kotlinx.coroutines.test)
  // No JUnit 4 tests remain in this module (fully migrated to Jupiter) -- the vintage engine is
  //  deliberately omitted here (unlike :Zmanim/:ZehutYosef, which still have real JUnit 4 test
  //  files) to avoid pulling junit:junit 4.13.2 (and its hamcrest-core 1.3) onto the test runtime
  //  classpath, which would otherwise collide with the hamcrest 2.2 dependency declared just
  //  below.
  testRuntimeOnly(libs.junit.platform.launcher)

  // Hamcrest is JUnit-version-agnostic; still needed directly here (not transitively via
  //  junit:junit, which this module no longer depends on) for
  //  UT_LatitudeLongitudeParser's custom BaseMatcher + MatcherAssert.assertThat usage.
  testImplementation(libs.hamcrest)

  signature(
    variantOf(libs.gummy.bears.api24) {
      classifier("coreLib2")
      artifactType("signature")
    }
  )
}

// This module runs on Android but is a plain JVM module, so lint's NewApi check does not see it,
//  and its tests run on the desktop JDK, which has every API. Animal Sniffer checks this module's
//  own classes against Android API 24 plus what core library desugaring adds; calls into its
//  dependencies (KosherJava, the Kotlin libraries) are allowed and are not checked themselves.
animalsniffer {
  sourceSets = listOf(project.sourceSets["main"])
  // Set here because the plugin's default calls ReportingExtension.file, which Gradle 10 removes.
  reportsDir = layout.buildDirectory.dir("reports/animalsniffer").get().asFile
}

// The same name as the apps' NewApi check, so that `./gradlew checkNewApi` runs all of them.
tasks.register("checkNewApi") {
  group = "verification"
  description = "Checks the main classes against the Android API 24 (minSdk) signature."
  dependsOn("animalsnifferMain")
}

tasks.withType<Test> {
  useJUnitPlatform()

  // The app bundles the place index; the tests read that same file to check its contents.
  val placesAsset = rootProject.file("Zmanim/src/main/assets/places/places.tsv")
  inputs.file(placesAsset).withPathSensitivity(PathSensitivity.NONE)
  systemProperty("zmanim.placesAsset", placesAsset.absolutePath)

  // The same for the geoid grid.
  val geoidAsset = rootProject.file("Zmanim/src/main/assets/geoid/geoid.bin")
  inputs.file(geoidAsset).withPathSensitivity(PathSensitivity.NONE)
  systemProperty("zmanim.geoidAsset", geoidAsset.absolutePath)
}

sourceSets {
  create("utils") {
    compileClasspath += sourceSets["main"].output
    compileClasspath += sourceSets["test"].output
    runtimeClasspath += sourceSets["main"].output
    runtimeClasspath += sourceSets["test"].output
  }
}

configurations {
  named("utilsImplementation") { extendsFrom(configurations["testImplementation"]) }
  // Unlike utilsImplementation/utilsCompileOnly, the java-library plugin does not create an
  //  "Api" configuration for non-main source sets automatically. The original Groovy
  //  `configurations { utilsApi.extendsFrom(api) }` relied on Gradle's dynamic-Groovy
  //  auto-vivification of unknown container elements to freshly create "utilsApi" here;
  //  maybeCreate() is the literal Kotlin DSL equivalent of that auto-creation.
  maybeCreate("utilsApi").extendsFrom(configurations["api"])
  named("utilsCompileOnly") { extendsFrom(configurations["compileOnly"]) }
}
