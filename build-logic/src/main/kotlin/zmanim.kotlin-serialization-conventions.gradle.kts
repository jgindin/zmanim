/*
 * Copyright (c) 2026. Jay R. Gindin
 */

// Applies the Kotlin serialization compiler plugin from build-logic. It depends on the Kotlin
//  Gradle plugin, so applying it from a module's own `plugins {}` block with a version would load a
//  second copy of that plugin, which Kotlin rejects (see build-logic/build.gradle.kts).

plugins { id("org.jetbrains.kotlin.plugin.serialization") }
