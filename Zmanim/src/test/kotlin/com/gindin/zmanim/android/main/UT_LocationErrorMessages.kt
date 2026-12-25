/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gindin.zmanim.android.R
import com.gindin.zmanim.android.location.LocationError
import com.gindin.zmanlib.location.ZmanimLocation
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// The messages and the time in them are the app's in US English.
@Config(sdk = [33], qualifiers = "en-rUS")
class UT_LocationErrorMessages {

  private val context: Context = ApplicationProvider.getApplicationContext()

  private val localeBefore = Locale.getDefault()

  @Before
  fun formatTimesForTheUs() {
    Locale.setDefault(Locale.US)
  }

  @After
  fun restoreTheLocale() {
    Locale.setDefault(localeBefore)
  }

  // Fourteen hours ahead of UTC, so that the fix below falls on the next day there and nowhere
  // the tests are likely to run.
  private val zone = ZoneId.of("Pacific/Kiritimati")

  private val now = Instant.parse("2026-03-06T12:00:00Z")

  private val messages = LocationErrorMessages(context) { Clock.fixed(now, zone) }

  // 23:30 on March 4 in UTC is 13:30 on March 5 in the clock's zone.
  private val fixTime = Instant.parse("2026-03-04T23:30:00Z").toEpochMilli()

  private val lastKnown =
    ZmanimLocation.Builder()
      .locationName("Albany, New York")
      .atLatitude(42.6526)
      .atLongitude(-73.7562)
      .atElevation(0.0)
      .inTimeZone(TimeZone.getTimeZone("America/New_York"))
      .at(fixTime)
      .build()

  @Test
  fun cannotDetermineWithALastKnownFixSaysWhenItWasTakenInTheClocksZone() {
    val message =
      messages.messageFor(LocationError(LocationError.Code.CANNOT_DETERMINE_LOCATION), lastKnown)

    assertEquals(
      LocationErrorMessage(
        "Unable to update your current location. Using last known location. " +
          "(Mar 5, 2026, 1:30${NNBSP}PM)",
        ErrorAction.DISMISS,
      ),
      message,
    )
  }

  // Ten hours behind UTC, where the same fix falls on March 4.
  @Test
  fun aTimeZoneChangeBetweenMessagesShowsTheFixInTheNewZone() {
    var current = zone
    val messages = LocationErrorMessages(context) { Clock.fixed(now, current) }
    val error = LocationError(LocationError.Code.CANNOT_DETERMINE_LOCATION)

    messages.messageFor(error, lastKnown)
    current = ZoneId.of("Pacific/Honolulu")
    val message = messages.messageFor(error, lastKnown)

    assertEquals(
      "Unable to update your current location. Using last known location. " +
        "(Mar 4, 2026, 1:30${NNBSP}PM)",
      message.text,
    )
  }

  @Test
  fun cannotDetermineWithoutALastKnownFix() {
    val message =
      messages.messageFor(LocationError(LocationError.Code.CANNOT_DETERMINE_LOCATION), null)

    assertEquals(
      LocationErrorMessage(
        context.getString(R.string.cannot_determine_location),
        ErrorAction.DISMISS,
      ),
      message,
    )
  }

  // The permission question is a dialog of its own, with no message under it.
  @Test
  fun noPermissionAsksForTheLocationPermission() {
    for (fix in listOf(lastKnown, null)) {
      assertEquals(
        LocationErrorMessage(null, ErrorAction.REQUEST_LOCATION_PERMISSION),
        messages.messageFor(LocationError(LocationError.Code.NO_PERMISSIONS), fix),
      )
    }
  }

  @Test
  fun noBackgroundPermissionAsksForBackgroundAccess() {
    assertEquals(
      LocationErrorMessage(null, ErrorAction.REQUEST_BACKGROUND_PERMISSION),
      messages.messageFor(LocationError(LocationError.Code.NO_BACKGROUND_PERMISSIONS), lastKnown),
    )
  }

  @Test
  fun noProvidersAndNoLocationServiceAskTheSystemToResolveTheSettings() {
    for (code in
      listOf(LocationError.Code.NO_PROVIDERS, LocationError.Code.NO_LOCATION_MANAGER_SERVICE)) {
      assertEquals(
        code.name,
        LocationErrorMessage(null, ErrorAction.RESOLVE_LOCATION_SETTINGS),
        messages.messageFor(LocationError(code), lastKnown),
      )
    }
  }

  @Test
  fun noPlayServicesLetsPlayServicesResolveIt() {
    assertEquals(
      LocationErrorMessage(null, ErrorAction.RESOLVE_WITH_PLAY_SERVICES),
      messages.messageFor(LocationError(LocationError.Code.NO_PLAY_SERVICES), lastKnown),
    )
  }

  @Test
  fun badInputShowsItsOwnMessage() {
    assertEquals(
      LocationErrorMessage("Latitude must be a number", ErrorAction.DISMISS),
      messages.messageFor(
        LocationError(LocationError.Code.BAD_INPUT, "Latitude must be a number"),
        lastKnown,
      ),
    )
  }

  @Test
  fun badInputWithoutAMessageShowsNothing() {
    assertEquals(
      LocationErrorMessage(null, ErrorAction.NONE),
      messages.messageFor(LocationError(LocationError.Code.BAD_INPUT), lastKnown),
    )
  }

  @Test
  fun placeNotFoundNamesWhatWasTyped() {
    assertEquals(
      LocationErrorMessage(
        context.getString(R.string.place_not_found, "Atlantis"),
        ErrorAction.DISMISS,
      ),
      messages.messageFor(LocationError(LocationError.Code.PLACE_NOT_FOUND, "Atlantis"), null),
    )
  }

  @Test
  fun placeNotFoundWithNothingTypedAsksForAPlace() {
    for (typed in listOf(null, "")) {
      assertEquals(
        LocationErrorMessage(context.getString(R.string.no_place_entered), ErrorAction.DISMISS),
        messages.messageFor(LocationError(LocationError.Code.PLACE_NOT_FOUND, typed), null),
      )
    }
  }

  private companion object {
    // The narrow no-break space the JDK's US time format puts before AM and PM.
    const val NNBSP = "\u202F"
  }
}
