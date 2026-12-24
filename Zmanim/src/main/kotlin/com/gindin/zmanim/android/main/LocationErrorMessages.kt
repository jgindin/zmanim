/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import com.gindin.zmanim.android.R
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanlib.location.ZmanimLocation
import java.text.DateFormat
import java.time.Clock
import java.util.Date
import java.util.TimeZone
import me.tatarka.inject.annotations.Inject

/**
 * Maps a [LocationError] to the message the main screen shows and the action it offers. [clock] is
 * asked on each message, so that a fix's time is shown in the time zone the device is in then.
 */
@Inject
class LocationErrorMessages(private val context: Context, private val clock: () -> Clock) {

  /**
   * The message for [error]. [lastKnown] is the last fix the screen showed, if any: when the
   * location cannot be updated, the message says when that fix was taken.
   */
  fun messageFor(error: LocationError, lastKnown: ZmanimLocation?): LocationErrorMessage =
    when (error.errorCode) {
      LocationError.Code.CANNOT_DETERMINE_LOCATION -> dismissable(cannotDetermine(lastKnown))
      LocationError.Code.NO_PERMISSIONS ->
        LocationErrorMessage(null, ErrorAction.REQUEST_LOCATION_PERMISSION)
      LocationError.Code.NO_BACKGROUND_PERMISSIONS ->
        LocationErrorMessage(null, ErrorAction.REQUEST_BACKGROUND_PERMISSION)
      LocationError.Code.NO_PROVIDERS,
      LocationError.Code.NO_LOCATION_MANAGER_SERVICE ->
        LocationErrorMessage(null, ErrorAction.RESOLVE_LOCATION_SETTINGS)
      LocationError.Code.NO_PLAY_SERVICES ->
        LocationErrorMessage(null, ErrorAction.RESOLVE_WITH_PLAY_SERVICES)
      LocationError.Code.BAD_INPUT ->
        error.message?.let(::dismissable) ?: LocationErrorMessage(null, ErrorAction.NONE)
      LocationError.Code.PLACE_NOT_FOUND -> dismissable(placeNotFound(error.message))
    }

  private fun cannotDetermine(lastKnown: ZmanimLocation?): String {
    if (lastKnown == null) {
      return context.getString(R.string.cannot_determine_location)
    }
    val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    format.timeZone = TimeZone.getTimeZone(clock().zone)
    return context.getString(
      R.string.cannot_update_location,
      format.format(Date(lastKnown.locationTime)),
    )
  }

  private fun placeNotFound(typed: String?): String =
    if (typed.isNullOrEmpty()) {
      context.getString(R.string.no_place_entered)
    } else {
      context.getString(R.string.place_not_found, typed)
    }

  private fun dismissable(text: String) = LocationErrorMessage(text, ErrorAction.DISMISS)
}
