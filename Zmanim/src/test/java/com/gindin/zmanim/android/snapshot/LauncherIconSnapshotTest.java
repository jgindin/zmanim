/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.snapshot;

import com.github.takahirom.roborazzi.RoborazziContextKt;
import com.github.takahirom.roborazzi.RoborazziKt;
import com.github.takahirom.roborazzi.RoborazziOptions;

import com.gindin.zmanim.android.R;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Roborazzi snapshots of the adaptive launcher icon, as Robolectric's default (rounded square) mask
 *  shows it and clipped to a circle, and of its monochrome layer as a themed icon, tinted dark on a
 *  light background.
 */
@RunWith( RobolectricTestRunner.class )
@Config( sdk = 33 )
public class LauncherIconSnapshotTest {

  /** 72dp, the part of the 108dp layers a launcher shows, at 4 pixels per dp (xxxhdpi). */
  private static final int SIZE_PX = 288;


  @Test
  public void captureLauncherIcon() {

    Drawable icon = launcherIcon( R.mipmap.ic_launcher );
    capture( icon, "screenshots/launcher-icon.png", false );

    // Robolectric's mask is a rounded square; a circle cuts more off, so a foreground that grew past
    //  what a circular launcher shows would still look fine in the first image.
    capture( icon, "screenshots/launcher-icon-circle.png", true );

    // The round icon is the same adaptive icon; a launcher masks it the same way.
    launcherIcon( R.mipmap.ic_launcher_round );
  }


  @Test
  public void captureThemedLauncherIcon() {

    AdaptiveIconDrawable icon = launcherIcon( R.mipmap.ic_launcher );
    Drawable monochrome = icon.getMonochrome();
    assertNotNull( "The launcher icon has no monochrome layer", monochrome );

    monochrome = monochrome.mutate();
    monochrome.setTint( Color.rgb( 0x1B, 0x3A, 0x6B ) );
    AdaptiveIconDrawable themed = new AdaptiveIconDrawable(
      new ColorDrawable( Color.rgb( 0xD6, 0xE3, 0xFF ) ),
      monochrome
    );
    capture( themed, "screenshots/launcher-icon-themed.png", false );
  }


  private static AdaptiveIconDrawable launcherIcon( int resId ) {

    Context context = ApplicationProvider.getApplicationContext();
    Drawable drawable = context.getDrawable( resId );
    assertTrue( "Not an adaptive icon: " + drawable, drawable instanceof AdaptiveIconDrawable );
    return (AdaptiveIconDrawable)drawable;
  }


  private static void capture(
    Drawable  icon,
    String    filePath,
    boolean   circle
  ) {

    Bitmap bitmap = Bitmap.createBitmap( SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888 );
    bitmap.eraseColor( Color.WHITE );
    Canvas canvas = new Canvas( bitmap );
    if ( circle ) {
      Path mask = new Path();
      mask.addCircle( SIZE_PX / 2f, SIZE_PX / 2f, SIZE_PX / 2f, Path.Direction.CW );
      canvas.clipPath( mask );
    }
    icon.setBounds( 0, 0, SIZE_PX, SIZE_PX );
    icon.draw( canvas );

    RoborazziOptions options = RoborazziContextKt.provideRoborazziContext().getOptions();
    RoborazziKt.captureRoboImage( bitmap, filePath, options );
  }

} // End of LauncherIconSnapshotTest class
