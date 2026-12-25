/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android;

import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.LocationError;
import com.gindin.zmanim.android.location.resolvers.LocationToAddressConverter;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationStore;
import com.gindin.zmanim.android.prefs.ZmanimPrefs;

import android.app.Application;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * The first run after a fresh install greets the user instead of showing the upgrade notes, and the location
 *  question, which the permission questions follow, waits until the user has dismissed the welcome.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 33 )
public class UT_FirstRunWelcome {

  /** The "determining location" dialog's delay. */
  private static final Duration                             DETERMINING_LOCATION_DELAY = Duration.ofMillis( 250 );

  private final Context                                     context = ApplicationProvider.getApplicationContext();


  @Before
  @After
  public void resetProcessWideState() {
    LocationToAddressConverter.wipeCacheOnStart = false;
  }


  @Test
  public void aFreshInstallShowsTheWelcomeAndNotTheUpgradeNotes() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        idle();

        Dialog welcome = showingDialogWith( context.getString( R.string.welcome_title ) );
        assertNotNull( "the welcome is up", welcome );
        assertTrue( showsText( welcome.getWindow().getDecorView(), context.getString( R.string.welcome_message ) ) );
        assertNull( "no upgrade notes", activity.findViewById( com.google.android.material.R.id.snackbar_action ) );
      } );
    }
  }


  @Test
  public void anUpgradeShowsTheNotesAndNotTheWelcome() {

    // An upgrade from before the privacy policy was added, which has a note.
    context.getSharedPreferences( ZmanimPrefs.VERSION.name(), Context.MODE_PRIVATE )
      .edit()
      .putInt( "lastKnownCodeVersion", 377 )
      .commit();

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        idle();

        assertNotNull( "the upgrade notes", activity.findViewById( com.google.android.material.R.id.snackbar_action ) );
        assertNull( "no welcome", showingDialogWith( context.getString( R.string.welcome_title ) ) );
      } );
    }
  }


  @Test
  public void noLocationQuestionStacksOnTheWelcome() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        // Whatever the screen's own request answered, and an answer that asks for the location permission.
        idle();
        publishError( new LocationError( LocationError.Code.NO_PERMISSIONS ) );

        assertEquals( List.of( context.getString( R.string.welcome_title ) ), titlesOfShowingDialogs() );
      } );
    }
  }


  /** The dialog's delay is kept on the main looper, whose time the test moves on. */
  @Test
  @Config( application = MainLooperDelayApplication.class )
  public void noDeterminingLocationDialogStacksOnTheWelcome() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        idle();
        AppGraph.from( context ).getLocationStore().beginRequest();
        idle();

        // The dialog waits a moment before showing, so that a quick answer does not flash it.
        Shadows.shadowOf( Looper.getMainLooper() ).idleFor( DETERMINING_LOCATION_DELAY );

        assertEquals( List.of( context.getString( R.string.welcome_title ) ), titlesOfShowingDialogs() );
      } );
    }
  }


  /** The screen's location work runs in the service; below API 26 the started-service intents record it. */
  @Test
  @Config( sdk = 24 )
  public void theLocationWorkWaitsUntilTheWelcomeIsDismissed() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        idle();
        assertFalse( startedServiceActions().contains( "FIND_LOCATION" ) );

        dismissTheWelcome();

        assertTrue( startedServiceActions().contains( "FIND_LOCATION" ) );
      } );
    }
  }


  @Test
  @Config( sdk = 24 )
  public void backDismissesTheWelcomeAndStartsTheLocationWork() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        idle();
        startedServiceActions();

        welcome().onBackPressed();
        idle();

        assertNull( "the welcome is gone", showingDialogWith( context.getString( R.string.welcome_title ) ) );
        assertTrue( startedServiceActions().contains( "FIND_LOCATION" ) );
      } );
    }
  }


  @Test
  @Config( sdk = 24 )
  public void aTapOutsideDismissesTheWelcomeAndStartsTheLocationWork() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        idle();
        startedServiceActions();

        MotionEvent outside = MotionEvent.obtain( 0, 0, MotionEvent.ACTION_DOWN, -100, -100, 0 );
        welcome().onTouchEvent( outside );
        outside.recycle();
        idle();

        assertNull( "the welcome is gone", showingDialogWith( context.getString( R.string.welcome_title ) ) );
        assertTrue( startedServiceActions().contains( "FIND_LOCATION" ) );
      } );
    }
  }


  @Test
  @Config( sdk = 24 )
  public void theWelcomeStaysThroughARecreationAndTheLocationWorkStillWaitsForIt() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {

      scenario.onActivity( activity -> {
        idle();
        startedServiceActions();
      } );
      scenario.recreate();

      scenario.onActivity( activity -> {

        idle();
        assertEquals( List.of( context.getString( R.string.welcome_title ) ), titlesOfShowingDialogs() );
        assertFalse( "neither screen starts the location work", startedServiceActions().contains( "FIND_LOCATION" ) );

        dismissTheWelcome();

        assertTrue( startedServiceActions().contains( "FIND_LOCATION" ) );
      } );
    }
  }


  /** After the process is killed, a new screen gets back only what the old one saved, the prefs aside. */
  @Test
  @Config( sdk = 24 )
  public void theWelcomeComesBackWhenTheScreenIsRestoredAfterTheProcessDied() {

    ActivityController<ZmanimActivity> before = Robolectric.buildActivity( ZmanimActivity.class ).setup();
    idle();
    Bundle saved = new Bundle();
    before.saveInstanceState( saved );
    before.pause().stop().destroy();
    idle();
    ShadowDialog.reset();
    startedServiceActions();

    ActivityController<ZmanimActivity> after = Robolectric.buildActivity( ZmanimActivity.class ).setup( saved );
    idle();

    assertEquals( List.of( context.getString( R.string.welcome_title ) ), titlesOfShowingDialogs() );
    assertFalse( startedServiceActions().contains( "FIND_LOCATION" ) );

    dismissTheWelcome();
    assertTrue( startedServiceActions().contains( "FIND_LOCATION" ) );

    after.pause().stop().destroy();
  }


  @Test
  @Config( sdk = 24 )
  public void aScreenRecreatedAfterTheWelcomeWasDismissedDoesNotShowItAgain() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {

      scenario.onActivity( activity -> {
        idle();
        dismissTheWelcome();
      } );
      scenario.recreate();

      scenario.onActivity( activity -> {
        idle();
        assertNull( showingDialogWith( context.getString( R.string.welcome_title ) ) );
      } );
    }
  }


  @Test
  public void theLocationQuestionFollowsOnceTheWelcomeIsDismissed() {

    try ( ActivityScenario<ZmanimActivity> scenario = ActivityScenario.launch( ZmanimActivity.class ) ) {
      scenario.onActivity( activity -> {

        idle();
        dismissTheWelcome();

        // The answer to the request that dismissing the welcome started.
        publishError( new LocationError( LocationError.Code.NO_PERMISSIONS ) );

        assertEquals( List.of( context.getString( R.string.why_we_need_location_title ) ), titlesOfShowingDialogs() );
      } );
    }
  }


  private Dialog welcome() {

    Dialog welcome = showingDialogWith( context.getString( R.string.welcome_title ) );
    assertNotNull( "the welcome is up", welcome );
    return welcome;
  }


  private void dismissTheWelcome() {

    Dialog welcome = welcome();

    ( (AlertDialog)welcome ).getButton( DialogInterface.BUTTON_POSITIVE ).performClick();
    idle();
    assertFalse( welcome.isShowing() );
  }


  private List<String> startedServiceActions() {

    List<String> actions = new ArrayList<>();
    Intent intent;
    while ( ( intent = Shadows.shadowOf( (Application)context ).getNextStartedService() ) != null ) {
      actions.add( intent.getAction() );
    }
    return actions;
  }


  private static void publishError( LocationError error ) {

    LocationStore store = AppGraph.from( ApplicationProvider.getApplicationContext() ).getLocationStore();
    store.publishFirst( new LocationAnswer.Failed( error, null ), store.beginRequest() );
    idle();
  }


  /** The dialog on screen that shows {@code text}, or null. */
  private static Dialog showingDialogWith( String text ) {

    for ( Dialog dialog : ShadowDialog.getShownDialogs() ) {
      if ( dialog.isShowing() && showsText( dialog.getWindow().getDecorView(), text ) ) {
        return dialog;
      }
    }
    return null;
  }


  /** Something to tell each dialog on screen apart by: its first line of text. */
  private static List<String> titlesOfShowingDialogs() {

    List<String> titles = new ArrayList<>();
    for ( Dialog dialog : ShadowDialog.getShownDialogs() ) {
      if ( dialog.isShowing() ) {
        titles.add( firstText( dialog.getWindow().getDecorView() ) );
      }
    }
    return titles;
  }


  private static String firstText( View view ) {

    if ( ( view instanceof TextView ) && view.isShown() && ( ( (TextView)view ).getText().length() > 0 ) ) {
      return ( (TextView)view ).getText().toString();
    }
    if ( view instanceof android.view.ViewGroup ) {
      android.view.ViewGroup group = (android.view.ViewGroup)view;
      for ( int i = 0; i < group.getChildCount(); i++ ) {
        String text = firstText( group.getChildAt( i ) );
        if ( text != null ) {
          return text;
        }
      }
    }
    return null;
  }


  private static boolean showsText(
    View    root,
    String  text
  ) {

    ArrayList<View> matches = new ArrayList<>();
    root.findViewsWithText( matches, text, View.FIND_VIEWS_WITH_TEXT );
    for ( View view : matches ) {
      if ( view.isShown() && ( view instanceof TextView ) && text.contentEquals( ( (TextView)view ).getText() ) ) {
        return true;
      }
    }
    return false;
  }


  private static void idle() {
    Shadows.shadowOf( Looper.getMainLooper() ).idle();
  }

}  // End of UT_FirstRunWelcome class
