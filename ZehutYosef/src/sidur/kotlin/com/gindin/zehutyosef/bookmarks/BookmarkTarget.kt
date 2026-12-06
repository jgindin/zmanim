/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.bookmarks

/** Where the reader goes for a bookmark. */
sealed interface BookmarkTarget {
  /** The bookmark's own segment is in the text shown; scroll to its block. */
  data class Found(val blockId: String) : BookmarkTarget

  /**
   * The segment is not in the text shown; scroll to [blockId], where [sectionTitle] starts. The
   * reader tells the user which section it is showing.
   */
  data class Fallback(val blockId: String, val sectionTitle: String) : BookmarkTarget
}
