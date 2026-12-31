/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanim.android.messageDisplay;

import com.gindin.zmanim.android.R;

import android.app.Activity;
import android.app.ProgressDialog;
import androidx.annotation.Nullable;

/**
 * When we need to display to the user that we're trying to find their location, if it can be determined in a
 *  "short enough time" then having the dialog flash up and then go away is just annoying. This class ensures
 *  that it won't be displayed in such a case.
 */
public class DeterminingLocation
  extends ProgressDialog {

  /** How long to delay before showing the activity? Measured in milliseconds. */
  private static final int                                  DELAY = 250;

  private final Activity                                    activity;

  /** Waits out the delay before the dialog shows. */
  private final ShowDelay                                   showDelay;

  /**
   * Whether a show is waiting out the delay. It is set before the delay starts, so that a delay which ends before it
   *  hands back its cancel still shows the dialog.
   */
  private boolean                                           showPending;

  /** Stops the delayed show; null when no delay is running. */
  @Nullable
  private Runnable                                          cancelDelayedShow;


  public DeterminingLocation(
    Activity  activity,
    ShowDelay showDelay
  ) {
    super( activity );
    this.activity = activity;
    this.showDelay = showDelay;

    setIndeterminate( true );
    setMessage( activity.getString( R.string.determining_location ) );
  }


  @Override
  public void show() {

    if ( isShowing() ) {
      return;
    }

    if ( cancelDelayedShow != null ) {
      cancelDelayedShow.run();
    }

    showPending = true;
    cancelDelayedShow = showDelay.schedule( DELAY, () -> {

      // If nothing is waiting then we got dismissed.
      if ( showPending ) {
        activity.runOnUiThread( () -> {

          // The activity can go away during the delay, and showing a dialog on it throws a BadTokenException.
          // Dismissal is checked again here because it can happen after the delay ends but before this runs.
          if ( showPending && !activity.isFinishing() && !activity.isDestroyed() ) {
            DeterminingLocation.super.show();
          }
        } );
      }
    } );
  }


  @Override
  public void dismiss() {

    if ( cancelDelayedShow != null ) {
      cancelDelayedShow.run();
    }

    super.dismiss();

    showPending = false;
    cancelDelayedShow = null;
  }
}
