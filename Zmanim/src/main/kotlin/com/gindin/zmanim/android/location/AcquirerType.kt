/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.location

/** The ways of finding the location that the user can choose between. */
enum class AcquirerType {
  /** The device's own location. */
  FROM_DEVICE,

  /** Coordinates the user entered. */
  LAT_LONG_FROM_USER,

  /** A place the user typed. */
  NAME_FROM_USER,
}
