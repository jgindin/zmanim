/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

/**
 * What the main screen shows for a location error: [text] when [action] is [ErrorAction.DISMISS],
 * and null for every other action, which shows a dialog or a system page of its own.
 */
data class LocationErrorMessage(val text: String?, val action: ErrorAction)

/** What the main screen does about a location error. */
enum class ErrorAction {
  /** Nothing: there is nothing to tell the user. */
  NONE,

  /** Shows the message's text with a Dismiss button. */
  DISMISS,

  /** Explains why the app wants the location, then asks for precise or approximate location. */
  REQUEST_LOCATION_PERMISSION,

  /** Explains why the app wants the location in the background, then asks for that access. */
  REQUEST_BACKGROUND_PERMISSION,

  /** Lets the system offer to turn on the location settings the request needs. */
  RESOLVE_LOCATION_SETTINGS,

  /** Shows Google Play services' own dialog for getting it installed, updated or enabled. */
  RESOLVE_WITH_PLAY_SERVICES,
}
