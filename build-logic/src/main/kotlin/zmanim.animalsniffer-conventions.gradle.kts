/*
 * Copyright (c) 2026. Jay R. Gindin
 */

// Applies Animal Sniffer from build-logic. Applying it from a module's own `plugins {}` block with
//  a version would give that module a classloader of its own, and the Kotlin Gradle plugin fails
//  when it is loaded in more than one (see build-logic/build.gradle.kts).

plugins { id("ru.vyarus.animalsniffer") }
