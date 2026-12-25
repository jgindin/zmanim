/*
 * Copyright (c) 2021. Jay R. Gindin
 */

package com.gindin.zmanlib.zman

import com.gindin.zmanlib.calendar.HebrewDate
import com.kosherjava.zmanim.util.GeoLocation
import java.util.concurrent.ConcurrentHashMap
import org.jetbrains.annotations.VisibleForTesting

/** Handle creation of zmanim. */
public class ZmanimFactory
private constructor(
  location: GeoLocation,
  date: HebrewDate,
) {

  /** Cache so that we don't create the zmanim instances more than once. */
  private val typeToZmanimMap: MutableMap<Zmanim.Type, Zmanim> = HashMap()

  // TODO: If we were using Dagger to create as needed, we could just have each instance get
  //  injected with something that could be called when the user wants (doesn't want) to use
  //  elevation. Instead...well, we've got something more complicated to deal with...
  private val zmanimCalculator: ZmanimCalculator = ZmanimCalculator(location, date)

  private var usingElevation: Boolean = false

  // Under the lock that reads take, so that no read sees the calculator half switched.
  private fun usingElevation(useElevation: Boolean) {

    synchronized(typeToZmanimMap) {
      if (usingElevation != useElevation) {
        usingElevation = useElevation
        zmanimCalculator.setUseElevation(useElevation)

        typeToZmanimMap.clear()
      }
    }
  }

  private fun get(type: Zmanim.Type): Zmanim {

    synchronized(typeToZmanimMap) {
      var zmanim = typeToZmanimMap[type]
      if (null != zmanim) {
        return zmanim
      }

      zmanim = type.get(zmanimCalculator)
      typeToZmanimMap[type] = zmanim
      return zmanim
    }
  }

  public companion object {

    // The app switches elevation on the main thread whenever the user's setting changes, while the
    //  alarm path and the main screen compute zmanim on other threads. So the factories are kept
    //  in a map that can be walked while another thread adds to it, where two threads asking for
    //  the same place and day get the same factory, and the switch is volatile, so that each
    //  `get` that starts after a switch uses the new setting. A computation that overlaps a switch
    //  may still use the old one, and may set its factory back to it; the next `get` for that
    //  place and day puts it right.
    private val locationToFactory: ConcurrentHashMap<Pair<GeoLocation, HebrewDate>, ZmanimFactory> =
      ConcurrentHashMap()

    @Volatile private var useElevation: Boolean = false

    @JvmStatic
    public fun get(
      location: GeoLocation,
      date: HebrewDate,
      type: Zmanim.Type,
    ): Zmanim {

      val factory =
        locationToFactory.getOrPut(Pair(location, date)) { ZmanimFactory(location, date) }

      factory.usingElevation(useElevation)

      return factory.get(type)
    }

    @JvmStatic
    public fun useElevation(use: Boolean) {
      useElevation = use
      for (factory in locationToFactory.values) {
        factory.usingElevation(use)
      }
    }

    /**
     * Drops every factory, which the app keeps for the life of the process. Nothing in the app
     * needs this; the tests call it so that the factories one test makes do not stay for the next.
     */
    @VisibleForTesting
    internal fun forget() {
      locationToFactory.clear()
    }
  }
}
