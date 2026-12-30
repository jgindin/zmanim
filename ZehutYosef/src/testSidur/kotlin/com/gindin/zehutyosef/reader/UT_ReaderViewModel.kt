/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.zehutyosef.reader

import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Service
import com.gindin.zehutyosef.day.DaySource
import com.gindin.zmanlib.calendar.HebrewCalendar
import com.gindin.zmanlib.calendar.HebrewMonth
import com.gindin.zmanlib.location.ZmanimLocation
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Calendar
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The prayer the view model resolves from the sample book; its `PUBLIC_FAST` block is "cp1". */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UT_ReaderViewModel {
  private val newYork = ZoneId.of("America/New_York")
  private val dispatcher = UnconfinedTestDispatcher()
  private val repository = sampleBook()

  // 10 Tevet, a public fast, and an ordinary Tuesday (8 December 2026) that is not one.
  private val fastDay: LocalDate =
    HebrewCalendar.getForJewishDate(5787, HebrewMonth.TEVET, 10).let {
      LocalDate.of(it.gregorianYear, it.gregorianMonth + 1, it.gregorianDayOfMonth)
    }
  private val ordinaryTuesday = LocalDate.of(2026, 12, 8)

  @Before fun mainIsTheTestDispatcher() = Dispatchers.setMain(dispatcher)

  @After fun resetMainDispatcher() = Dispatchers.resetMain()

  private fun clockAt(date: LocalDate, hour: Int): Clock =
    Clock.fixed(
      ZonedDateTime.of(date, LocalTime.of(hour, 0), newYork).toInstant(),
      newYork,
    )

  private fun viewModel(
    prefs: ReaderPreferences = InMemoryReaderPreferences(),
    hour: Int = 12,
    location: suspend () -> ZmanimLocation? = { null },
    clock: Clock = clockAt(ordinaryTuesday, hour),
    repo: BookRepository = repository,
  ) = ReaderViewModel(repo, clock, location, prefs, io = dispatcher)

  /** A clock that says what [now] says, which a test can change. */
  private class MovingClock(var now: ZonedDateTime) : Clock() {
    override fun getZone(): ZoneId = now.zone

    override fun withZone(zone: ZoneId): Clock = MovingClock(now.withZoneSameInstant(zone))

    override fun instant() = now.toInstant()
  }

  private fun Prayer.blockIds(): Set<String> {
    fun ids(blocks: List<Block>): List<String> = blocks.flatMap {
      listOf(it.id) + if (it is Conditional) ids(it.blocks) else emptyList()
    }
    return ids(blocks).toSet()
  }

  private fun Prayer.hasFastBlock() = blocks.any { it is Paragraph && it.id == "cp1" }

  @Test
  fun resolvesForTheDay() = runTest {
    val vm = viewModel()

    vm.chooseDate(fastDay)
    assertTrue(vm.state.value!!.prayer.hasFastBlock())

    vm.chooseDate(ordinaryTuesday)
    assertFalse(vm.state.value!!.prayer.hasFastBlock())
  }

  @Test
  fun choosingDateReResolves() = runTest {
    val vm = viewModel()
    val today = vm.state.value!!
    assertFalse(today.prayer.hasFastBlock())
    assertNull(today.chosenDate)

    vm.chooseDate(fastDay)
    val chosen = vm.state.value!!
    assertTrue(chosen.prayer.hasFastBlock())
    assertEquals(fastDay, chosen.chosenDate)
    assertEquals(DaySource.CHOSEN_DATE, chosen.day.source)

    vm.chooseDate(null)
    val back = vm.state.value!!
    assertFalse(back.prayer.hasFastBlock())
    assertNull(back.chosenDate)
    assertEquals(today.day, back.day)
  }

  @Test
  fun locationIsAskedForOnlyWhenAllowed() = runTest {
    var asked = 0
    val prefs = InMemoryReaderPreferences(useLocation = false)
    val vm = viewModel(prefs, hour = 20, location = { asked++.let { null } })
    assertEquals(DaySource.FALLBACK_HOUR, vm.state.value!!.day.source)
    assertEquals(0, asked)

    prefs.useLocation.value = true
    assertEquals(1, asked)
  }

  @Test
  fun anotherPreferenceReResolvesTheSameDay() = runTest {
    val prefs = InMemoryReaderPreferences()
    val vm = viewModel(prefs)
    vm.chooseDate(fastDay)

    prefs.style.value = ReaderStyle(textScale = 2f)

    val state = vm.state.value!!
    assertEquals(2f, state.style.textScale)
    assertEquals(fastDay, state.chosenDate)
    assertTrue(state.prayer.hasFastBlock())
  }

  @Test
  fun openingAPrayerKeepsTheChosenDate() = runTest {
    val vm = viewModel()
    vm.chooseDate(fastDay)

    vm.openPrayer("mincha")

    assertEquals(fastDay, vm.state.value!!.chosenDate)
    assertNotNull(vm.state.value)
  }

  @Test
  fun refreshMovesTheDayPastTheBoundary() = runTest {
    val clock = MovingClock(ZonedDateTime.of(ordinaryTuesday, LocalTime.of(12, 0), newYork))
    val vm = viewModel(clock = clock)
    val before = vm.state.value!!.day.date

    clock.now = clock.now.withHour(20)
    assertEquals("nothing asks for the day again", before, vm.state.value!!.day.date)
    vm.refresh()

    assertEquals(before.tomorrow(), vm.state.value!!.day.date)
  }

  @Test
  fun refreshesAtTheChangeAndNotBefore() = runTest {
    // No location, so the day changes at the fallback hour, 19:00: seven hours after noon.
    val clock = MovingClock(ZonedDateTime.of(ordinaryTuesday, LocalTime.of(12, 0), newYork))
    val vm = viewModel(clock = clock)
    val before = vm.state.value!!.day.date
    backgroundScope.launch { vm.refreshAtEachChange() }
    runCurrent()

    // The clock is already past the change, so any refresh would show the next day.
    clock.now = clock.now.withHour(20)
    advanceTimeBy(7.hours - 1.seconds)
    assertEquals("no refresh before the change", before, vm.state.value!!.day.date)

    advanceTimeBy(3.seconds)
    assertEquals(before.tomorrow(), vm.state.value!!.day.date)
  }

  @Test
  fun refreshLeavesAChosenDateAlone() = runTest {
    val clock = MovingClock(ZonedDateTime.of(ordinaryTuesday, LocalTime.of(12, 0), newYork))
    var reads = 0
    val vm =
      viewModel(
        clock = clock,
        repo =
          BookRepository { path ->
            reads++
            sampleBookText(path)
          },
      )
    vm.chooseDate(ordinaryTuesday)
    val chosen = vm.state.value!!.day
    val readsBefore = reads

    clock.now = clock.now.plusDays(3)
    vm.refresh()

    assertEquals(chosen, vm.state.value!!.day)
    assertEquals(ordinaryTuesday, vm.state.value!!.chosenDate)
    assertEquals("a chosen date is not worked out again", readsBefore, reads)
  }

  /**
   * The sample book with a second prayer, `arvit`: the sample prayer again, said at Arvit, with a
   * section that points at it.
   */
  private val withArvit = BookRepository { path ->
    when (path) {
      "book/arvit.json" ->
        sampleBookText("book/mincha.json")
          .replace("\"id\": \"mincha\"", "\"id\": \"arvit\"")
          .replace("\"service\": \"MINCHA\"", "\"service\": \"ARVIT\"")
      "book/book.json" ->
        sampleBookText(path)
          .replace(
            "\"children\": [",
            "\"children\": [ { \"id\": \"s-arvit\", \"title\": \"Arvit\", " +
              "\"prayerId\": \"arvit\", \"service\": \"ARVIT\" },",
          )
      else -> sampleBookText(path)
    }
  }

  private fun foodPassage(option: String) =
    """{"type":"Conditional","id":"$option","condition":{"option":"$option"},"blocks":[""" +
      """{"type":"Paragraph","id":"$option-p","segments":[{"id":"$option-s","runs":""" +
      """[{"type":"TextRun","text":"$option"}]}]}]}"""

  private val withBlessing = BookRepository { path ->
    when (path) {
      "book/blessing.json" ->
        """{"formatVersion":1,"prayer":{"id":"blessing","title":"Blessing","blocks":[""" +
          """{"type":"Heading","id":"food-heading","text":"Food","level":1},""" +
          foodPassage("grains") +
          "," +
          foodPassage("wine") +
          """],"notes":[],"selections":[{"id":"food","title":"Food","options":""" +
          """[{"id":"grains","title":"Grains"},{"id":"wine","title":"Wine"}]}]}}"""
      "book/book.json" ->
        sampleBookText(path)
          .replace(
            "\"children\": [",
            "\"children\": [ { \"id\": \"s-blessing\", \"title\": \"Blessing\", " +
              "\"prayerId\": \"blessing\" },",
          )
      else -> sampleBookText(path)
    }
  }

  @Test
  fun everyOptionIsChosenUntilTheReaderChooses() = runTest {
    val vm = viewModel(repo = withBlessing)
    vm.openPrayer("blessing")

    val shown = vm.state.value!!
    assertEquals(null, shown.chosen)
    assertEquals(
      setOf("grains-p", "wine-p"),
      shown.prayer.blockIds() - setOf("food-heading", "grains", "wine"),
    )
  }

  @Test
  fun theOptionsChosenForAPrayerAreKeptForIt() = runTest {
    val vm = viewModel(repo = withBlessing)
    vm.openPrayer("blessing")

    vm.choose("blessing", setOf("wine"))
    vm.openPrayer("mincha")
    assertEquals(null, vm.state.value!!.chosen)
    vm.openPrayer("blessing")

    val shown = vm.state.value!!
    assertEquals(setOf("wine"), shown.chosen)
    assertTrue("wine-p" in shown.prayer.blockIds())
    assertFalse("grains-p" in shown.prayer.blockIds())
  }

  @Test
  fun aSelectionKeepsItsHeadingWhenEveryOptionIsTurnedOff() = runTest {
    val vm = viewModel(repo = withBlessing)
    vm.openPrayer("blessing")

    vm.choose("blessing", emptySet())

    assertEquals(mapOf("food" to "food-heading"), vm.state.value!!.selectionHeadings)
  }

  @Test
  fun aPrayerIsResolvedForItsOwnService() = runTest {
    val vm = viewModel(repo = withArvit)
    // 7 Kislev 5787, a Tuesday with Tachanun (8 December is in Hanukkah, which has none).
    vm.chooseDate(LocalDate.of(2026, 11, 17))
    vm.openPrayer("mincha")
    val mincha = vm.state.value!!
    assertEquals(Service.MINCHA, mincha.day.service)

    vm.openPrayer("arvit")

    val arvit = vm.state.value!!
    assertEquals("arvit", arvit.prayer.id)
    assertEquals(Service.ARVIT, arvit.day.service)
    // Arvit is said at the start of the next Hebrew day.
    assertEquals(mincha.day.date.tomorrow(), arvit.day.date)
    // Its rules are Arvit's: that Mincha has Tachanun, so the passage for days
    //  without it ("cp0") is gone, and no Arvit has Tachanun.
    assertFalse("cp0" in mincha.prayer.blockIds())
    assertTrue("cp0" in arvit.prayer.blockIds())
  }

  @Test
  fun theReaderOpensOnThePrayerForTheTimeOfDay() = runTest {
    // With no location, Mincha runs from noon to 19:00 and Arvit from 19:00.
    assertEquals("mincha", viewModel(repo = withArvit, hour = 13).state.value!!.prayer.id)
    val evening = viewModel(repo = withArvit, hour = 20).state.value!!
    assertEquals("arvit", evening.prayer.id)
    assertEquals(
      listOf(Service.MINCHA to false, Service.ARVIT to true),
      evening.today.map { it.service to it.isNow },
    )
    // Shacharit is not converted, so the morning opens on the book's first prayer, which in this
    //  book is Arvit.
    assertEquals("arvit", viewModel(repo = withArvit, hour = 8).state.value!!.prayer.id)
  }

  @Test
  fun thePrayerFirstShownStaysAsTheTimeOfDayMovesOn() = runTest {
    val clock = MovingClock(ZonedDateTime.of(ordinaryTuesday, LocalTime.of(18, 0), newYork))
    val vm = viewModel(repo = withArvit, clock = clock)
    assertEquals("mincha", vm.state.value!!.prayer.id)

    clock.now = clock.now.plusHours(2)
    vm.refresh()

    val later = vm.state.value!!
    assertEquals("mincha", later.prayer.id)
    // The Today section moves on with the time.
    assertEquals(Service.ARVIT, later.today.single { it.isNow }.service)
  }

  @Test
  fun aChosenDateMarksNoPrayerAsNow() = runTest {
    val vm = viewModel(repo = withArvit, hour = 20)
    vm.chooseDate(fastDay)
    assertEquals(listOf(false, false), vm.state.value!!.today.map { it.isNow })
  }

  @Test
  fun unknownPrayerIsIgnored() = runTest {
    val vm = viewModel()
    val before = vm.state.value!!

    vm.openPrayer("no-such-prayer")

    assertEquals(before, vm.state.value)
    assertFalse(vm.failed.value)
  }

  @Test
  fun unreadableBookIsReported() = runTest {
    val vm = viewModel(repo = BookRepository { error("damaged") })

    assertNull(vm.state.value)
    assertTrue(vm.failed.value)
  }

  @Test
  fun unreadablePrayerKeepsWhatIsShown() = runTest {
    var broken = false
    val vm =
      viewModel(
        repo =
          BookRepository { path ->
            if (broken && path.endsWith("mincha.json")) error("damaged")
            sampleBookText(path)
          }
      )
    val before = vm.state.value!!

    broken = true
    vm.refresh()

    assertTrue(vm.failed.value)
    assertEquals(before, vm.state.value)
  }

  private val place =
    ZmanimLocation.Builder()
      .atLatitude(40.0)
      .atLongitude(-75.0)
      .atElevation(0.0)
      .inTimeZone(java.util.TimeZone.getTimeZone(newYork))
      .build()

  private val friday = LocalDate.of(2026, 12, 11)

  /** A view model on [friday] 17:00 (before nightfall, 17:19) whose lookups are counted. */
  private inner class Counted(
    prefs: ReaderPreferences = InMemoryReaderPreferences(),
    private val answer: () -> ZmanimLocation?,
  ) {
    var lookups = 0
    val clock = MovingClock(ZonedDateTime.of(friday, LocalTime.of(17, 0), newYork))
    val vm = viewModel(prefs, clock = clock, location = { lookups++.let { answer() } })

    fun later(minutes: Long) {
      clock.now = clock.now.plusMinutes(minutes)
      vm.refresh()
    }
  }

  @Test
  fun refreshesWithinThirtyMinutesLookOnce() = runTest {
    val c = Counted { place }
    assertEquals(DaySource.LOCATION, c.vm.state.value!!.day.source)
    val before = c.vm.state.value!!.day.date

    c.later(5)
    c.later(10)
    c.later(14)

    assertEquals(1, c.lookups)
    // 17:29 is past nightfall, and the kept location says so.
    assertEquals(before.tomorrow(), c.vm.state.value!!.day.date)
    assertEquals(DaySource.LOCATION, c.vm.state.value!!.day.source)
  }

  @Test
  fun aLocationThirtyMinutesOldIsLookedUpAgain() = runTest {
    val c = Counted { place }

    c.later(29)
    assertEquals(1, c.lookups)
    c.later(1)

    assertEquals(2, c.lookups)
  }

  @Test
  fun aLookupThatFoundNothingIsNotRepeatedForFifteenMinutes() = runTest {
    val c = Counted { null }
    assertEquals(1, c.lookups)

    c.later(5)
    c.later(9)
    assertEquals(1, c.lookups)
    c.later(1)

    assertEquals(2, c.lookups)
  }

  @Test
  fun refreshingTheLocationLooksAtOnce() = runTest {
    val c = Counted { place }

    c.vm.refreshLocation()

    assertEquals(2, c.lookups)
  }

  @Test
  fun aLookupThatHangsIsAFailureAfterThirtySeconds() = runTest {
    var lookups = 0
    val clock = MovingClock(ZonedDateTime.of(ordinaryTuesday, LocalTime.of(20, 0), newYork))
    val vm =
      viewModel(
        clock = clock,
        location = {
          lookups++
          awaitCancellation()
        },
      )
    assertEquals(
      "the day is shown at once, from the fallback hour",
      DaySource.FALLBACK_HOUR,
      vm.state.value!!.day.source,
    )

    advanceTimeBy(30.seconds + 1.milliseconds)

    val day = vm.state.value!!.day
    assertEquals(DaySource.FALLBACK_HOUR, day.source)
    assertEquals(HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 9), day.date)
    assertEquals(1, lookups)

    clock.now = clock.now.plusMinutes(14)
    vm.refresh()
    assertEquals("a failed lookup is not repeated for 15 minutes", 1, lookups)
    clock.now = clock.now.plusMinutes(1)
    vm.refresh()
    assertEquals(2, lookups)
  }

  @Test
  fun anAskAgainThatWasCancelledIsNotLost() = runTest {
    var lookups = 0
    var hang = false
    val clock = MovingClock(ZonedDateTime.of(friday, LocalTime.of(17, 0), newYork))
    val kept =
      KeptLocation(
        clock,
        {
          lookups++
          if (hang) awaitCancellation() else place
        },
      )
    kept.get()
    assertEquals(1, lookups)

    kept.askAgain()
    hang = true
    val asking = launch { kept.get() }
    runCurrent()
    asking.cancel()
    hang = false
    kept.get()

    assertEquals("the second ask went ahead", 3, lookups)
  }

  @Test
  fun allowingTheLocationAgainLooksAtOnce() = runTest {
    val prefs = InMemoryReaderPreferences()
    val c = Counted(prefs) { null }
    assertEquals(1, c.lookups)

    prefs.useLocation.value = false
    c.later(1)
    assertEquals(1, c.lookups)
    prefs.useLocation.value = true

    assertEquals("the failed lookup's wait is over", 2, c.lookups)
  }

  @Test
  fun theDayIsSettledWhenTheLookupReturns() = runTest {
    val answer = CompletableDeferred<ZmanimLocation?>()
    val clock = MovingClock(ZonedDateTime.of(friday, LocalTime.of(17, 30), newYork))
    val vm = viewModel(clock = clock, location = { answer.await() })

    val first = vm.state.value!!.day
    assertEquals(DaySource.FALLBACK_HOUR, first.source)
    assertEquals(HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 11), first.date)

    answer.complete(place)
    runCurrent()

    // 17:30 is past nightfall (17:19) at the location, which the fallback hour did not know.
    val settled = vm.state.value!!.day
    assertEquals(DaySource.LOCATION, settled.source)
    assertEquals(HebrewCalendar.getForDate(2026, Calendar.DECEMBER, 12), settled.date)
  }
}
