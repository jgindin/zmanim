/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.fragment.app.FragmentActivity
import com.gindin.util.LogUtils
import com.gindin.zmanim.android.Activities
import com.gindin.zmanim.android.ExactAlarmPermission
import com.gindin.zmanim.android.feedback.FeedbackFragment
import com.gindin.zmanim.android.prefs.LocationProviderPreferences
import com.gindin.zmanim.android.prefs.PersonalPreferences
import com.gindin.zmanlib.location.ZmanimLocation

/**
 * Opens the places the main screen leads to: the two settings screens, the feedback form and the
 * system page for exact alarms. The settings screens open for a result, under their [Activities]
 * request code, so that the activity hears when the user comes back from them.
 */
class MainScreenNavigator(private val activity: FragmentActivity) {

  fun openPersonalSettings() {
    activity.startActivityForResult(
      Intent(activity, PersonalPreferences::class.java),
      Activities.PERSONAL_PREFERENCS.ordinal,
    )
  }

  fun openLocationSettings() {
    activity.startActivityForResult(
      Intent(activity, LocationProviderPreferences::class.java),
      Activities.EDIT_LOCATION_PREFERENCES.ordinal,
    )
  }

  /** @param lastKnown the location the zmanim are shown for, included in the email, if any. */
  fun openFeedback(lastKnown: ZmanimLocation?) {
    FeedbackFragment.show(activity, lastKnown)
  }

  /** The system page that allows exact alarms; the main screen reschedules if they are allowed. */
  fun openExactAlarmSettings() {
    try {
      activity.startActivity(ExactAlarmPermission.exactAlarmSettings(activity))
    } catch (e: ActivityNotFoundException) {
      // Some builds of Android leave the page out. The alerts still arrive, only possibly late.
      LogUtils.logError(
        "MainScreenNavigator::openExactAlarmSettings",
        "no exact alarm settings page",
        e,
      )
    }
  }
}
