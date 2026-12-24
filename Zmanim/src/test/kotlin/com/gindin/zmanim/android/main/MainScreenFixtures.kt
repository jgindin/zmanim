/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zmanim.android.main

import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewDate
import com.gindin.zmanlib.location.ZmanimLocation
import com.gindin.zmanlib.zman.Zmanim
import java.util.Calendar
import java.util.TimeZone

/**
 * The invented place and days the main screen's tests share: the place and first day are the ones
 * the main screen's snapshot shows.
 */
internal object MainScreenFixtures {

  val yonkers: ZmanimLocation = yonkersFixedAt(0L)

  /** [yonkers] as a fix taken at [time], in milliseconds since the epoch. */
  fun yonkersFixedAt(time: Long): ZmanimLocation =
    ZmanimLocation.Builder()
      .locationName("Yonkers, NY")
      .atLatitude(40.9312)
      .atLongitude(-73.8988)
      .atElevation(0.0)
      .inTimeZone(TimeZone.getTimeZone("America/New_York"))
      .at(time)
      .build()

  val september7: HebrewDate = september(7)

  val september9: HebrewDate = september(9)

  /** 1 Tishrei 5787: Rosh Hashana, on Shabbat. */
  val september12: HebrewDate = september(12)

  fun september(day: Int): HebrewDate = HebrewCalendar.getForDate(2026, Calendar.SEPTEMBER, day)

  // The narrow no-break space the JDK's US time format puts before AM and PM.
  private const val NNBSP = "\u202F"

  /**
   * Each zman of September 7 at [yonkers], with the default choices and without seconds: its type,
   * the chosen zman's name and its formatted time.
   */
  val september7Zmanim: List<Triple<Zmanim.Type, String, String>> =
    listOf(
      Triple(Zmanim.Type.Alot, "16.1 deg", "5:05${NNBSP}AM"),
      Triple(Zmanim.Type.Talit, "10.2 deg", "5:38${NNBSP}AM"),
      Triple(Zmanim.Type.Hanetz, "Sunrise", "6:29${NNBSP}AM"),
      Triple(Zmanim.Type.SofZmanShema, "MG'A 16.1 deg", "8:58${NNBSP}AM"),
      Triple(Zmanim.Type.SofZmanTefila, "GR'A", "10:44${NNBSP}AM"),
      Triple(Zmanim.Type.Chatzot, "Mid-Day", "12:53${NNBSP}PM"),
      Triple(Zmanim.Type.MinchaGedola, "GR'A", "1:25${NNBSP}PM"),
      Triple(Zmanim.Type.MinchaKetana, "GR'A", "4:37${NNBSP}PM"),
      Triple(Zmanim.Type.PlagHaMincha, "GR'A", "5:57${NNBSP}PM"),
      Triple(Zmanim.Type.Shkia, "Sunset", "7:18${NNBSP}PM"),
      Triple(Zmanim.Type.LatestMincha, "Hacham Ovadia Yosef", "7:32${NNBSP}PM"),
      Triple(Zmanim.Type.BeinHashmashot, "2 Stars", "7:47${NNBSP}PM"),
      Triple(Zmanim.Type.TzaitHacochavim, "8.5 deg", "8:00${NNBSP}PM"),
      Triple(Zmanim.Type.NightChatzot, "Mid-night", "12:53${NNBSP}AM"),
    )

  /** The same for September 9. */
  val september9Zmanim: List<Triple<Zmanim.Type, String, String>> =
    listOf(
      Triple(Zmanim.Type.Alot, "16.1 deg", "5:07${NNBSP}AM"),
      Triple(Zmanim.Type.Talit, "10.2 deg", "5:40${NNBSP}AM"),
      Triple(Zmanim.Type.Hanetz, "Sunrise", "6:31${NNBSP}AM"),
      Triple(Zmanim.Type.SofZmanShema, "MG'A 16.1 deg", "8:59${NNBSP}AM"),
      Triple(Zmanim.Type.SofZmanTefila, "GR'A", "10:45${NNBSP}AM"),
      Triple(Zmanim.Type.Chatzot, "Mid-Day", "12:52${NNBSP}PM"),
      Triple(Zmanim.Type.MinchaGedola, "GR'A", "1:24${NNBSP}PM"),
      Triple(Zmanim.Type.MinchaKetana, "GR'A", "4:35${NNBSP}PM"),
      Triple(Zmanim.Type.PlagHaMincha, "GR'A", "5:55${NNBSP}PM"),
      Triple(Zmanim.Type.Shkia, "Sunset", "7:14${NNBSP}PM"),
      Triple(Zmanim.Type.LatestMincha, "Hacham Ovadia Yosef", "7:29${NNBSP}PM"),
      Triple(Zmanim.Type.BeinHashmashot, "2 Stars", "7:43${NNBSP}PM"),
      Triple(Zmanim.Type.TzaitHacochavim, "8.5 deg", "7:57${NNBSP}PM"),
      Triple(Zmanim.Type.NightChatzot, "Mid-night", "12:52${NNBSP}AM"),
    )

  /**
   * September 7 at [yonkers] with seconds shown and "GR'A 96 Minutes Zmaniyot" chosen for Alot
   * Hashachar.
   */
  val september7ZmanimWithSecondsAndAChoice: List<Triple<Zmanim.Type, String, String>> =
    listOf(
      Triple(Zmanim.Type.Alot, "GR'A 96 Minutes Zmaniyot", "4:45:45${NNBSP}AM"),
      Triple(Zmanim.Type.Talit, "10.2 deg", "5:37:24${NNBSP}AM"),
      Triple(Zmanim.Type.Hanetz, "Sunrise", "6:28:22${NNBSP}AM"),
      Triple(Zmanim.Type.SofZmanShema, "MG'A 16.1 deg", "8:58:34${NNBSP}AM"),
      Triple(Zmanim.Type.SofZmanTefila, "GR'A", "10:44:55${NNBSP}AM"),
      Triple(Zmanim.Type.Chatzot, "Mid-Day", "12:53:33${NNBSP}PM"),
      Triple(Zmanim.Type.MinchaGedola, "GR'A", "1:25:16${NNBSP}PM"),
      Triple(Zmanim.Type.MinchaKetana, "GR'A", "4:37:41${NNBSP}PM"),
      Triple(Zmanim.Type.PlagHaMincha, "GR'A", "5:57:51${NNBSP}PM"),
      Triple(Zmanim.Type.Shkia, "Sunset", "7:18:02${NNBSP}PM"),
      Triple(Zmanim.Type.LatestMincha, "Hacham Ovadia Yosef", "7:32:28${NNBSP}PM"),
      Triple(Zmanim.Type.BeinHashmashot, "2 Stars", "7:47:28${NNBSP}PM"),
      Triple(Zmanim.Type.TzaitHacochavim, "8.5 deg", "7:59:29${NNBSP}PM"),
      Triple(Zmanim.Type.NightChatzot, "Mid-night", "12:53:23${NNBSP}AM"),
    )

  /** The items as (type, zman's name, time), which is what the screen shows of each. */
  fun List<DayItem>.shown(): List<Triple<Zmanim.Type, String, String?>> = map {
    when (it) {
      is DayItem.ZmanItem -> Triple(it.zman.type, it.zman.name, it.time)
    }
  }
}
