/*
 * Copyright (c) 2026. Jay R. Gindin
 */

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.gindin.buildlogic.CopyFileTask
import com.gindin.buildlogic.R8KeptNamesCheckTask
import org.gradle.api.artifacts.VersionCatalogsExtension

// Convention plugin holding everything :Zmanim and :ZehutYosef configure identically.
//
// Because this IS a real, precompiled script plugin, the plugins below are declared in a normal
//  `plugins {}` block, which means:
//    * Kotlin DSL generates the type-safe `android {}` / `implementation(...)` accessors here,
//      so no `configure<BaseAppModuleExtension> {}` / string-keyed-configuration workarounds; and
//    * there is exactly ONE classloader for each plugin's classes, so the advanced-build-version
//      extension can be referenced by its real type (see com.gindin.buildlogic.Versioning)
//      instead of being driven dynamically through `groovy.lang.GroovyObject`. That dynamic-
//      dispatch approach is only needed when a plugin is applied from a script via
//      `apply(from = ...)`, since such a script doesn't inherit the applying project's
//      buildscript classpath and ends up loading the plugin's classes through a second, distinct
//      classloader instance -- a problem a plugin declared in a `plugins {}` block doesn't have.
plugins {
  id("com.android.application")
  id("org.moallemi.advanced-build-version")

  // Roborazzi: records/verifies golden PNG screenshots rendered by Robolectric, used as a visual
  //  regression safety net for these apps' screens. See each app's src/test/.../snapshot package.
  id("io.github.takahirom.roborazzi")

  id("zmanim.static-analysis-conventions")
}

// Version-catalog accessors (`libs.junit`, ...) are not generated inside precompiled script
//  plugins - see gradle/gradle#15383. Looking the catalog up through VersionCatalogsExtension is
//  the supported workaround and still keeps every version in gradle/libs.versions.toml.
val libs = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")

android {
  compileSdk { version = release(37) { minorApiLevel = 1 } }

  defaultConfig {
    targetSdk = 36

    // Runs the JUnit 4 tests under each app's src/androidTest on an emulator or device.
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  buildFeatures.buildConfig = true

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21

    // KosherJava uses java.time, which Android only has from API 26.
    isCoreLibraryDesugaringEnabled = true
  }

  // Lint's NewApi check catches calls to APIs above minSdk, which the unit tests cannot:
  //  Robolectric runs them on the desktop JVM, which has every java.* API whatever the minSdk.
  //  Making it fatal puts it in the fatal-only "vital" lint that each release build runs, and that
  //  `checkNewApi` (below) runs on CI, without turning on lint's other, non-fatal checks. Java 8+
  //  APIs that core library desugaring backports, such as java.time, are not reported.
  lint { fatal += "NewApi" }

  // EXPERIMENT: push the APK and then install it, instead of streaming it into the package manager.
  installation {
    installOptions += "--no-streaming"
    timeOutInMs = 180_000
  }

  testOptions {
    unitTests.apply {
      // Roborazzi/Robolectric need real resources (layouts, drawables, styles) loaded to render
      //  screenshots that look like the actual app, not just default/stub values.
      isIncludeAndroidResources = true

      // gradle.properties' robolectric.graphicsMode=NATIVE only configures the Gradle build
      //  itself; it is NOT forwarded to the forked test JVM automatically. Without this,
      //  Robolectric falls back to drawing a debug view-hierarchy diagram instead of real pixels,
      //  and every Roborazzi capture comes out as a diagram of colored boxes/property dumps, not
      //  a screenshot.
      all { it.systemProperty("robolectric.graphicsMode", "NATIVE") }
    }
  }
}

/**
 * Gives each build variant's APK and App Bundle a versioned file name, e.g.
 * `Zmanim--release-4.0.403.apk` / `.aab`.
 *
 * APKs are renamed in place using AGP's Variant API: `output.outputFileName` is a settable
 * `Property<String>`. See
 * https://developer.android.com/build/build-variants#customize-artifact-name.
 *
 * AGP has no equivalent property for bundles, so `bundle<Variant>` is instead finalized by a task
 * that copies AGP's `<project>-<variant>.aab` to the versioned name, next to the original in
 * `build/outputs/bundle/<variant>/`. Reading the bundle through `SingleArtifact.BUNDLE` (rather
 * than a hardcoded path) also carries the dependency on AGP's packaging task.
 */
extensions.getByType(ApplicationAndroidComponentsExtension::class.java).onVariants { variant ->
  fun versionedName(versionName: String) =
    "${project.name}-${variant.flavorName}-${variant.name}-$versionName"

  variant.outputs.forEach { output ->
    output.outputFileName.set("${versionedName(output.versionName.get())}.apk")
  }

  val capitalizedName = variant.name.replaceFirstChar { it.uppercase() }
  val versionName = variant.outputs.single().versionName
  val copyVersionedBundle =
    tasks.register<CopyFileTask>("copyVersioned${capitalizedName}Bundle") {
      source.set(variant.artifacts.get(SingleArtifact.BUNDLE))
      destination.set(
        layout.buildDirectory.file(
          versionName.map { "outputs/bundle/${variant.name}/${versionedName(it)}.aab" }
        )
      )
    }
  tasks.named { it == "bundle$capitalizedName" }.configureEach { finalizedBy(copyVersionedBundle) }
}

/**
 * Checks each release variant's R8 output against the names listed in the module's
 * `r8-kept-names.txt`, which sits next to the proguard-rules.pro whose rules it guards (see
 * [R8KeptNamesCheckTask] for the format). The per-variant tasks read R8's mapping through
 * `SingleArtifact.OBFUSCATION_MAPPING_FILE`, which also makes them run the minified build first;
 * `checkR8KeptNames` runs all of a module's. seeds.txt and resources.txt are not published as
 * artifacts of their own, but R8 writes them next to the mapping, so they are found from it.
 */
val r8KeptNames = layout.projectDirectory.file("r8-kept-names.txt")
val checkR8KeptNames =
  tasks.register("checkR8KeptNames") {
    group = "verification"
    description =
      "Checks that R8 kept every name listed in r8-kept-names.txt in each release variant."
  }

extensions.getByType(ApplicationAndroidComponentsExtension::class.java).let { androidComponents ->
  androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    if (!r8KeptNames.asFile.exists()) {
      return@onVariants
    }

    val capitalizedName = variant.name.replaceFirstChar { it.uppercase() }
    val mapping = variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE)
    fun besideMapping(name: String) = mapping.map { RegularFile { it.asFile.resolveSibling(name) } }

    val check =
      tasks.register<R8KeptNamesCheckTask>("check${capitalizedName}R8KeptNames") {
        group = "verification"
        description =
          "Checks that R8 kept every name listed in r8-kept-names.txt in the ${variant.name} build."
        variantName.set(variant.name)
        expectations.set(r8KeptNames)
        mappingFile.set(mapping)
        seedsFile.set(besideMapping("seeds.txt"))
        resourcesLog.set(besideMapping("resources.txt"))
        report.set(layout.buildDirectory.file("reports/r8KeptNames/${variant.name}.txt"))
      }
    checkR8KeptNames.configure { dependsOn(check) }
  }
}

/**
 * Runs AGP's fatal-only lint (`lintVital<Variant>`, which includes NewApi; see `lint {}` above) on
 * each release variant, the same check a release build runs before packaging. CI calls this rather
 * than `lintVitalRelease` because a task name containing "release" makes the advanced-build-version
 * plugin bump the version counter (see AppVersion.kt). Vital lint analyzes only this module's own
 * code; :ZmanUtils has a `checkNewApi` of its own.
 */
val checkNewApi =
  tasks.register("checkNewApi") {
    group = "verification"
    description = "Runs lint's fatal checks, which include NewApi, on each release variant."
  }

extensions.getByType(ApplicationAndroidComponentsExtension::class.java).let { androidComponents ->
  androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val capitalizedName = variant.name.replaceFirstChar { it.uppercase() }
    checkNewApi.configure { dependsOn("lintVital$capitalizedName") }
  }
}

// Pin the JVM used to actually RUN these modules' Test tasks (Robolectric/Roborazzi included) to
//  JDK 21, matching the JDK 21 toolchains of :ZmanLib (zmanim.java-library-conventions) and
//  :ZmanUtils (its own build script) and the sourceCompatibility/targetCompatibility declared
//  above. `compileOptions {}` only controls javac's bytecode target -- absent an explicit
//  toolchain, the Test task instead runs on the Gradle daemon's own JDK, which is JetBrains Java 25
//  (gradle/gradle-daemon-jvm.properties), not 21. This matters here
//  specifically because JDK 20+'s CLDR locale data formats the AM/PM designator with U+202F (narrow
//  no-break space) instead of a plain ASCII space, which changes what Roborazzi's
//  Robolectric-rendered golden screenshots look like (the same underlying JDK/CLDR difference also
//  required a test-fixture fix in :ZmanLib, where golden strings had hardcoded a plain ASCII
//  space). AGP applies JavaBasePlugin internally rather than via a `plugins {}` block, so the bare
//  `java {}` accessor isn't generated even here; `configure<JavaPluginExtension> {}` is the
//  equivalent typed form that is always resolvable.
configure<JavaPluginExtension> { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

dependencies {
  add("coreLibraryDesugaring", libs.findLibrary("desugar-jdk-libs").get())

  // Local jars dropped into each app's libs/ directory.
  implementation(fileTree(mapOf("include" to listOf("*.jar"), "dir" to "libs")))

  implementation(project(":ZmanLib"))

  testImplementation(libs.findLibrary("junit").get())
  testImplementation(libs.findLibrary("junit-jupiter").get())
  testRuntimeOnly(libs.findLibrary("junit-vintage-engine").get())
  testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())

  // Roborazzi screen snapshot safety net (see each app's src/test/.../snapshot). Grouped as a
  //  single [bundles] entry in gradle/libs.versions.toml since these five are always pulled in
  //  together as plain testImplementation, with no per-dependency configuration.
  testImplementation(libs.findBundle("roborazzi").get())

  // On-device tests (see each app's src/androidTest). Layout and window-inset behavior, and real
  //  process launches, can only be observed on a real Android framework, not under Robolectric.
  androidTestImplementation(libs.findBundle("instrumented").get())

  // Not used by these apps (no Jetpack Compose here) -- Roborazzi's single facade class exposes
  //  both View- and Compose-based captureRoboImage() overloads, so javac needs these Compose
  //  testing types resolvable at compile time just to resolve the plain View overload we call.
  //  transitive = false: we only need the .class files to exist for overload resolution, and
  //  pulling their real transitive graphs (a much newer Kotlin/AndroidX/coroutines stack) fights
  //  this project's existing dependency locking/consistent resolution.
  testCompileOnly(libs.findLibrary("androidx-compose-ui-test").get()) { isTransitive = false }
  testCompileOnly(libs.findLibrary("androidx-compose-ui-test-junit4").get()) {
    isTransitive = false
  }
}

// JUnit4-style tests in these modules (including the Roborazzi snapshot tests, which stay on
//  JUnit 4 since Robolectric has no official JUnit 5 support) keep running unmodified via the
//  vintage engine under the same JUnit Platform runner used by :ZmanUtils/:ZmanLib's
//  Jupiter-native tests.
tasks.withType<Test> { useJUnitPlatform() }
