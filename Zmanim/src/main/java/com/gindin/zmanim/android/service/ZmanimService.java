/*
 * Copyright (c) 2023. Jay R. Gindin
 */

package com.gindin.zmanim.android.service;

import com.gindin.eventBus.EventBus;
import com.gindin.util.LogUtils;
import kotlin.Pair;
import com.gindin.zmanim.android.BuildConfig;
import com.gindin.zmanim.android.ZmanimActivity;
import com.gindin.zmanim.android.di.AppComponent;
import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.CachedLocationUsage;
import com.gindin.zmanim.android.location.LocationAcquiredEvent;
import com.gindin.zmanim.android.location.LocationError;
import com.gindin.zmanim.android.location.LocationRequester;
import com.gindin.zmanim.android.location.store.LocationAnswer;
import com.gindin.zmanim.android.location.store.LocationStore;
import com.gindin.zmanim.android.prefs.PersonalPreferences;
import com.gindin.zmanim.android.prefs.ZmanimPrefs;
import com.gindin.zmanlib.ZmanCallback;
import com.gindin.zmanlib.location.ZmanimLocation;
import com.gindin.zmanlib.notification.ZmanNotificationScheduler;
import com.gindin.zmanlib.zman.Zman;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.app.SafeJobIntentService;

import java.util.Calendar;
import java.util.Date;

/**
 * This is the service we use to schedule notifications. In order to do that, however, the service has to have all
 *  of the location determination code.
 *
 * So, this service is used in two different ways:
 *  <ol>
 *    <li>When the user invokes the Zmanim application, the main activity will get a hold of this service in order to
 *          determine the user's current location.
 *    <li>When we schedule an alarm, this service gets invoked so that we can display the notification and then schedule
 *          the next alarm.
 *  </ol>
 */
public class ZmanimService
  extends SafeJobIntentService {


  public enum Actions {
    /** Request to find the current location. */
    FIND_LOCATION,

    /** Ask the service to schedule the next alarm. May optionally have a boolean extra to force the alarm scheduling. */
    SCHEDULE_ALARM,

    /** Schedule the alarms from the location the app already has, without looking for it again. */
    SCHEDULE_FROM_CURRENT_LOCATION,

    /** Dummy in case somehow something unexpected is handed into the value() method. */
    NONE;


    /** Better than valueOf() since it won't throw any exception. */
    static Actions value( @Nullable String actionName ) {

      // Shouldn't ever be null. But...allowing the param to be nullable makes the code that calls this
      //  method cleaner...no warnings...
      if ( actionName == null ) {
        return NONE;
      }

      try {
        return Actions.valueOf( actionName );
      }
      catch ( Exception e ) {
        //Ignore this request...
        return NONE;
      }
    }
  }


  private enum ActionParams {

    /** Can be specified with the SCHEDULE_ALARM action to indicate the alarm should be scheduled no matter what. */
    FORCE_SCHEDULE
  }


  public static final EventBus                              ZMANIM_EVENT_BUS = new EventBus();

  private static final int                                  JOB_ID = 5170;

  private EventBus                                          eventBus = ZMANIM_EVENT_BUS;

  /** Asks for the location in place of the app graph's requester; null for the graph's. */
  @Nullable
  private final LocationRequester                           givenRequester;

  @Nullable
  private LocationRequester                                 locationRequester;

  @Nullable
  private LocationStore                                     locationStore;

  /** The request this service started; the requester is the whole app's, so it stops only this one. */
  private volatile long                                     ownRequest;

  @Nullable
  private LocationAcquiredEvent.Handler                     locationAcquiredHandler;

  private ZmanNotificationScheduler                         zmanNotificationScheduler;


  /** The service as Android makes it, which takes the location requester from the app's graph. */
  public ZmanimService() {
    this( null );
  }


  /**
   * @param givenRequester asks for the location in place of the app graph's requester, so that a test decides what
   *  each request's acquirer does.
   */
  @VisibleForTesting
  ZmanimService( @Nullable LocationRequester givenRequester ) {
    this.givenRequester = givenRequester;
  }


  public static void enqueueWork(
    Context context,
    Actions action,
    boolean force
  ) {

    Intent zmanimService = new Intent( context, ZmanimService.class );
    zmanimService.setAction( action.name() );

    if ( force ) {
      zmanimService.putExtra( ActionParams.FORCE_SCHEDULE.name(), true );
    }

    enqueueWork( context, ZmanimService.class, JOB_ID, zmanimService );
  }


  public void onCreate() {
    super.onCreate();

    final Thread.UncaughtExceptionHandler exceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
    Thread.setDefaultUncaughtExceptionHandler( exceptionHandler );

    if ( locationRequester == null ) {
      AppComponent graph = AppGraph.from( this );
      locationRequester = ( givenRequester != null ) ? givenRequester : graph.getLocationRequester();
      locationStore = graph.getLocationStore();
    }

    if ( zmanNotificationScheduler == null ) {
      ZmanCallback zmanCallback = new PrefsBasedZmanCallback( this ) {
        @Override public void scheduleAlert(
          Zman              zman,
          ZmanimLocation    location,
          Calendar          alertAt
        ) {
          scheduleUserAlert( zman, location, alertAt );
        }


        // Only passes moreInfo on to LogUtils, so callers can pass parameterized Pairs safely.
        @Override
        @SafeVarargs
        public final void log(
          String                  where,
          String                  message,
          Throwable               error,
          @Nullable Pair<String, String>... moreInfo
        ) {

          if ( BuildConfig.DEBUG ) {
            LogUtils.logError( where, message, error, moreInfo );
          }
        }
      };

      zmanNotificationScheduler = new ZmanNotificationScheduler( zmanCallback );

      DisplayNotificationService.createNotificationChannel( this, zmanCallback );
    }


    if ( locationAcquiredHandler == null ) {
      locationAcquiredHandler = new LocationAcquiredHandler();
      eventBus.addHandler( locationAcquiredHandler );
    }
  }


  @Override
  public void onDestroy() {

    // Might be null if we get stopped before we're fully started...
    if ( null != locationRequester ) {
      locationRequester.cancel( ownRequest );
      locationRequester = null;
    }

    if ( locationAcquiredHandler != null ) {
      eventBus.removeHandler( locationAcquiredHandler );
      locationAcquiredHandler = null;
    }

    super.onDestroy();
  }


  @SuppressWarnings( "FeatureEnvy" )
  @Override
  protected void onHandleWork( @NonNull Intent intent ) {

    boolean force = intent.getBooleanExtra( ZmanimService.ActionParams.FORCE_SCHEDULE.name(), false );

    switch ( Actions.value( intent.getAction() ) ) {
      case FIND_LOCATION:
        findCurrentLocation( force );
        break;

      case SCHEDULE_ALARM:
        findCurrentLocation( force );
        break;

      case SCHEDULE_FROM_CURRENT_LOCATION:
        scheduleFromCurrentLocation();
        break;
    }

  }


  private void findCurrentLocation( boolean force ) {

    // We have to figure out where we are in order to see when the next alarm is.
    final CachedLocationUsage cachedLocationUsage = force ? CachedLocationUsage.NEVER : CachedLocationUsage.PREFER;

    if ( ( locationRequester == null ) || ( locationStore == null ) ) {
      return;
    }

    long request = locationRequester.request( cachedLocationUsage );
    ownRequest = request;

    // The work is not done until the request has its answer, which the event bus hands to the alarm handler: the
    //  system may stop the app's process once this returns, and, in the background, before a fix arrives or is named.
    // The handler runs on the main thread, from the store's bridge to the bus. It runs before this service is
    //  destroyed only because the bridge's delivery is queued on the main thread before the service's teardown.
    locationRequester.awaitAcquisition();
    FirstAnswerWait.block( locationStore, request );
  }


  private void scheduleFromCurrentLocation() {

    if ( locationStore == null ) {
      return;
    }

    LocationAnswer answer = locationStore.getState().getValue().getAnswer();
    if ( answer instanceof LocationAnswer.Found ) {
      ZmanimLocation location = ( (LocationAnswer.Found)answer ).getLocation();
      if ( !location.isInvalid ) {
        scheduleAlarms( location );
      }
    }
  }


  private void handleLocation(
    final ZmanimLocation  location
  ) {

    if ( locationAcquiredHandler == null ) {
      // This is NOT supposed to happen. Send some data to try and diagnose.
      //  UPDATE: Yet, now all of a sudden, I am seeing it! For me, this is happening after I go into the emulator
      //    settings and change the time to test some alerting functionality...
      return;
    }
    else {

      eventBus.removeHandler( locationAcquiredHandler );
      locationAcquiredHandler = null;

      if ( location.isInvalid ) {
        // Generally, this means that we don't have permission to acquire the location. This can happen
        //  after the initial installation, before the user has had a chance to respond to the prompt.
        return;
      }
    }


    scheduleAlarms( location );
  }


  private void scheduleAlarms( final ZmanimLocation location ) {

    Calendar now = Calendar.getInstance();
    now.setTimeZone( location.getTimeZone() );
    zmanNotificationScheduler.run( location, now );
  }


  private void scheduleUserAlert(
    final Zman              zman,
    final ZmanimLocation    location,
    final Calendar          alertAt
  ) {

    // This rather convoluted mechanism of identifying the pending intent is necessary so that we don't
    //  wind up replacing an intent just because we wind up scheduling a second alarm for the same
    //  zman type on a different day...
    //noinspection MagicNumber
    int intentId = ( ( (byte)alertAt.get( Calendar.DAY_OF_MONTH ) << 8 ) | ( zman.type.ordinal() & 0xFF ) );

    PendingIntent pendingIntent = PendingIntent.getBroadcast( this, intentId,

      DisplayNotificationService.createIntentForService( this, zman, location, alertAt ),

      // Why no flags here? http://stackoverflow.com/a/39926854/17941
       //    "Never use FLAG_CANCEL_CURRENT with PendingIntents that you use when setting alarms. If you want to
       //    reschedule the alarm for a different time you don't need any flag at all; just create a duplicate
       //    PendingIntent with flags of zero and then use it to set() an alarm: this will implicitly cancel the
       //    existing alarm and then set it for the newly-specified time."
      PendingIntent.FLAG_MUTABLE
    );

    long alertTime = alertAt.getTimeInMillis();
    AlarmManager alarmManager = (AlarmManager)getSystemService( Context.ALARM_SERVICE );
    if ( alarmManager == null ) {
      LogUtils.logError( "scheuduleUserAlert", "failed to get alarm manager", null );
      return;
    }

    SharedPreferences personalPrefs = getSharedPreferences( ZmanimPrefs.PERSONAL.name(), Context.MODE_PRIVATE );
    boolean useAlarmClock = personalPrefs.getBoolean( PersonalPreferences.Prefs.USE_ALARM_CLOCK.name(), false );

    final boolean canSetExactAlarm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms();

    if ( ( Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP ) && useAlarmClock && canSetExactAlarm ) {
      Intent openZmanim = new Intent( this, ZmanimActivity.class );

      AlarmManager.AlarmClockInfo  alarmClockInfo = new AlarmManager.AlarmClockInfo( alertTime,
        PendingIntent.getActivity( this, 0, openZmanim,
        PendingIntent.FLAG_MUTABLE ) );
      alarmManager.setAlarmClock( alarmClockInfo, pendingIntent );
    }
    else if ( ( Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ) && canSetExactAlarm ) {
      alarmManager.setExactAndAllowWhileIdle( AlarmManager.RTC_WAKEUP, alertTime, pendingIntent );
    }
    else if ( ( Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT ) && canSetExactAlarm ) {
      alarmManager.setExact( AlarmManager.RTC_WAKEUP, alertTime, pendingIntent );
    }
    else {
      alarmManager.set( AlarmManager.RTC_WAKEUP, alertTime, pendingIntent );
    }


    // Leave this here ... it comes in handy...
    if ( BuildConfig.DEBUG ) {
      LogUtils.logError( "scheduleUserAlert", "scheduling alert", null,
        new Pair<>( "alert time", new Date( alertTime ).toString() ),
        new Pair<>( "zman type", zman.type.displayName ),
        new Pair<>( "zman", zman.name ),
        new Pair<>( "sched. location", location.toString() ),
        new Pair<>( "intent id", Integer.toString( intentId ) )
      );
    }

  }


  private class LocationAcquiredHandler
    extends LocationAcquiredEvent.Handler {


    @Override
    public void onLocationAcquired(
      ZmanimLocation location
    ) {
      handleLocation( location );
    }


    @Override
    public void onError(
      @NonNull  LocationError   error,
      @Nullable ZmanimLocation  location
    ) {
    }
  }


}
