/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import java.io.File

/**
 * The text of the invented sample book at a [BookRepository] path (`book/<name>.json`), read from
 * `sample-book/` rather than from the app's assets. The assets hold the real siddur when the
 * `zehutyosef.textDir` property is set, and these tests, their assertions and the screenshots they
 * record must never depend on it: the screenshots are committed to a public repository.
 */
fun sampleBookText(path: String): String =
  File("sample-book", path.removePrefix("book/")).readText(Charsets.UTF_8)

/** A [BookRepository] over the sample book. */
fun sampleBook(): BookRepository = BookRepository(::sampleBookText)
