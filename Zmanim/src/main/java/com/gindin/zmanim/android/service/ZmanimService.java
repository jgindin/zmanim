/*
 * Copyright (c) 2023. Jay R. Gindin
 */

package com.gindin.zmanim.android.service;

import com.gindin.util.LogUtils;
import kotlin.Pair;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import com.gindin.zmanim.android.BuildConfig;
import com.gindin.zmanim.android.ZmanimActivity;
import com.gindin.zmanim.android.di.AppComponent;
import com.gindin.zmanim.android.di.AppGraph;
import com.gindin.zmanim.android.location.CachedLocationUsage;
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

import java.time.Clock;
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


  private static final int                                  JOB_ID = 5170;

  /** Makes the alarm path's {@link AlertScheduling} for this service's scheduler; null for the app graph's. */
  @Nullable
  private final Function1<Function1<? super ZmanimLocation, Unit>, AlertScheduling> alertSchedulingFactory;

  // Built by the first work, off the main thread, with the rest of what the work needs (see startIfNeeded). Volatile
  //  because onDestroy, on the main thread, reads it.
  @Nullable
  private volatile AlertScheduling                          alertScheduling;

  // Whether the first work has built what the work needs. Used, like clock and zmanNotificationScheduler, only by the
  //  work, which runs one item at a time on the service's worker threads; each processor starts after the last one
  //  finishes, so they need no volatile.
  private boolean                                           started;

  private Clock                                             clock;

  private ZmanNotificationScheduler                         zmanNotificationScheduler;


  /** The service as Android makes it, which takes the alarm path's scheduling from the app's graph. */
  public ZmanimService() {
    this( null );
  }


  /**
   * @param alertSchedulingFactory makes the alarm path's scheduling for the service's scheduler, in place of the app
   *  graph's, so that a test decides what each request's acquirer does.
   */
  @VisibleForTesting
  ZmanimService( @Nullable Function1<Function1<? super ZmanimLocation, Unit>, AlertScheduling> alertSchedulingFactory ) {
    this.alertSchedulingFactory = alertSchedulingFactory;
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
  }


  @Override
  public void onDestroy() {

    // Null if the service is stopped before its first work has started.
    AlertScheduling scheduling = alertScheduling;
    if ( null != scheduling ) {
      scheduling.cancel();
      alertScheduling = null;
    }

    super.onDestroy();
  }


  @SuppressWarnings( "FeatureEnvy" )
  @Override
  protected void onHandleWork( @NonNull Intent intent ) {

    startIfNeeded();

    boolean force = intent.getBooleanExtra( ZmanimService.ActionParams.FORCE_SCHEDULE.name(), false );

    switch ( Actions.value( intent.getAction() ) ) {
      case FIND_LOCATION:
        findCurrentLocation( force );
        break;

      case SCHEDULE_ALARM:
        findCurrentLocation( force );
        break;

      case SCHEDULE_FROM_CURRENT_LOCATION:
        AlertScheduling scheduling = alertScheduling;
        if ( scheduling != null ) {
          scheduling.scheduleFromCurrentAnswer();
        }
        break;
    }

  }


  /**
   * Builds what the work needs: the alarm path's scheduling, then the scheduler and the notification channel, before
   *  the first alert is scheduled. Building them reads the preferences and the saved notification files, so it runs
   *  with the work, off the main thread, not in onCreate on it.
   */
  private void startIfNeeded() {

    if ( started ) {
      return;
    }
    started = true;

    AppComponent graph = AppGraph.from( this );
    clock = graph.getClock();
    Function1<Function1<? super ZmanimLocation, Unit>, AlertScheduling> newAlertScheduling =
      ( alertSchedulingFactory != null ) ? alertSchedulingFactory : graph.getAlertScheduling();
    alertScheduling = newAlertScheduling.invoke( location -> {
      scheduleAlarms( location );
      return Unit.INSTANCE;
    } );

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


  private void findCurrentLocation( boolean force ) {

    // We have to figure out where we are in order to see when the next alarm is.
    final CachedLocationUsage cachedLocationUsage = force ? CachedLocationUsage.NEVER : CachedLocationUsage.PREFER;

    AlertScheduling scheduling = alertScheduling;
    if ( scheduling != null ) {
      scheduling.requestAndSchedule( cachedLocationUsage );
    }
  }


  private void scheduleAlarms( final ZmanimLocation location ) {

    Calendar now = Calendar.getInstance( location.getTimeZone() );
    now.setTimeInMillis( clock.millis() );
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


}
