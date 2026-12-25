/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanim.android;

import com.gindin.zmanim.android.di.AppComponent;
import com.gindin.zmanim.android.di.AppComponentKt;

import android.app.Application;
import android.content.Context;
import android.widget.Toast;

import androidx.annotation.NonNull;

/**
 * Builds and holds the app's dependency graph, once per process.
 */
public class ZmanimApplication
  extends Application {


  private AppComponent                                      component;


  @Override
  protected void attachBaseContext( Context base ) {
    super.attachBaseContext( base );

    if ( BuildConfig.DEBUG ) {
      // Just so we *KNOW* we're dealing with a dev version...
      Toast toast = Toast.makeText( base, "This is dev...", Toast.LENGTH_LONG );
      toast.show();
    }
  }


  @Override
  public void onCreate() {
    super.onCreate();

    component = createComponent();

    // Before any receiver, service or screen computes zmanim, which the process may have been started for.
    component.getElevationSettingApplier().start();
  }


  /** Builds the app's dependency graph; a test's application can build a test component in its place. */
  @NonNull
  protected AppComponent createComponent() {
    return AppComponentKt.createAppComponent( this );
  }


  /** The app's dependency graph; reach it through {@link com.gindin.zmanim.android.di.AppGraph}. */
  @NonNull
  public AppComponent getComponent() {
    return component;
  }


} // End of ZmanimApplication class
