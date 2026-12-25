/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanlib.zman.Zman

/** Keeps the zman the user chose for its kind. */
fun interface ZmanChoiceSaver {

  fun save(zman: Zman)
}
