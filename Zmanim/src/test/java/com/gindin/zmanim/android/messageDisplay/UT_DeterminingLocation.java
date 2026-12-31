/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.messageDisplay;

import com.gindin.zmanim.android.di.MainLooperShowDelay;

import android.app.Activity;
import android.os.Looper;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.time.Duration;

/**
 * The "Determining location" dialog appears only after a short delay. The activity it belongs to can be gone by then,
 *  in which case the dialog must stay hidden rather than crash the app. The delay is kept on the main looper, whose
 *  time the tests move on.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 33 )
public class UT_DeterminingLocation {

  /** The dialog's delay. */
  private static final Duration                             DELAY = Duration.ofMillis( 250 );


  private static DeterminingLocation dialogFor( ActivityController<Activity> controller ) {
    return new DeterminingLocation( controller.get(), new MainLooperShowDelay() );
  }


  @Test
  public void aDialogForAnActivityDestroyedDuringTheDelayIsNeverShown() {

    ActivityController<Activity> controller = Robolectric.buildActivity( Activity.class ).setup();
    DeterminingLocation dialog = dialogFor( controller );

    dialog.show();
    controller.pause().stop().destroy();
    waitOutTheDelay();

    Assert.assertFalse( dialog.isShowing() );
  }


  @Test
  public void aDialogForAnActivityFinishedDuringTheDelayIsNeverShown() {

    ActivityController<Activity> controller = Robolectric.buildActivity( Activity.class ).setup();
    DeterminingLocation dialog = dialogFor( controller );

    dialog.show();
    controller.get().finish();
    waitOutTheDelay();

    Assert.assertFalse( dialog.isShowing() );
  }


  @Test
  public void aDialogForALiveActivityIsShownOnceTheDelayHasPassed() {

    ActivityController<Activity> controller = Robolectric.buildActivity( Activity.class ).setup();
    DeterminingLocation dialog = dialogFor( controller );

    dialog.show();
    Shadows.shadowOf( Looper.getMainLooper() ).idleFor( DELAY.minusMillis( 1 ) );
    Assert.assertFalse( dialog.isShowing() );

    Shadows.shadowOf( Looper.getMainLooper() ).idleFor( Duration.ofMillis( 1 ) );
    Assert.assertTrue( dialog.isShowing() );

    dialog.dismiss();
  }


  @Test
  public void aDialogDismissedDuringTheDelayIsNeverShown() {

    ActivityController<Activity> controller = Robolectric.buildActivity( Activity.class ).setup();
    DeterminingLocation dialog = dialogFor( controller );

    dialog.show();
    dialog.dismiss();
    waitOutTheDelay();

    Assert.assertFalse( dialog.isShowing() );
  }


  /** A delay may end before it has handed back how to cancel it; the show still counts as waiting. */
  @Test
  public void aDelayThatEndsAtOnceShowsTheDialog() {

    ActivityController<Activity> controller = Robolectric.buildActivity( Activity.class ).setup();
    DeterminingLocation dialog = new DeterminingLocation( controller.get(), ( delayMillis, action ) -> {
      action.run();
      return () -> {};
    } );

    dialog.show();

    Assert.assertTrue( dialog.isShowing() );

    dialog.dismiss();
  }


  /** Moves the main looper past the dialog's delay, running whatever the delay posted. */
  private static void waitOutTheDelay() {
    Shadows.shadowOf( Looper.getMainLooper() ).idleFor( DELAY );
  }
}
