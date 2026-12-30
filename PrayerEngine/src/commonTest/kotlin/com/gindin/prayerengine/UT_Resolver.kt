/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine

import com.gindin.prayerengine.model.Aside
import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.ChoiceOption
import com.gindin.prayerengine.model.Chosen
import com.gindin.prayerengine.model.Condition
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.ConditionalRun
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Link
import com.gindin.prayerengine.model.Note
import com.gindin.prayerengine.model.NoteKind
import com.gindin.prayerengine.model.NoteRef
import com.gindin.prayerengine.model.Paragraph
import com.gindin.prayerengine.model.Prayer
import com.gindin.prayerengine.model.Response
import com.gindin.prayerengine.model.Rubric
import com.gindin.prayerengine.model.RubricRole
import com.gindin.prayerengine.model.Rule
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Selection
import com.gindin.prayerengine.model.SelectionOption
import com.gindin.prayerengine.model.Series
import com.gindin.prayerengine.model.SeriesItem
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.model.SpeakerRole
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant
import com.gindin.prayerengine.rules.RuleEvaluator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UT_Resolver {
  private fun rules(vararg holding: Rule) = RuleEvaluator { it in holding }

  private val food =
    Selection(
      "food",
      "Food",
      listOf(
        SelectionOption("grains", "G"),
        SelectionOption("wine", "W"),
        SelectionOption("fruit", "F"),
      ),
    )

  private fun prayer(blocks: List<Block>, notes: List<Note> = emptyList()) =
    Prayer("p", "P", Service.SHACHRIT, blocks, notes, listOf(food))

  private fun para(id: String, text: String) =
    Paragraph(id, listOf(Segment("$id.s", listOf(TextRun(text)))))

  private fun cond(id: String, condition: Condition, vararg blocks: Block) =
    Conditional(id, condition, blocks.toList())

  private fun ids(prayer: Prayer) = prayer.blocks.map { it.id }

  private fun resolve(
    p: Prayer,
    rules: RuleEvaluator = rules(),
    custom: Custom = Custom.RHODESLI,
    wordings: Map<String, String> = emptyMap(),
    chosen: Set<String>? = null,
  ) = p.resolve(rules, custom, wordings, chosen)

  private val onGrains = Condition(option = "grains")
  private val onWine = Condition(option = "wine")

  @Test
  fun everyOptionIsChosenUntilTheReaderChooses() {
    val p = prayer(listOf(cond("g", onGrains, para("a", "x")), cond("w", onWine, para("b", "y"))))
    assertEquals(listOf("a", "b"), ids(resolve(p)))
  }

  @Test
  fun aPassageForAnOptionShowsOnlyWhenTheOptionIsChosen() {
    val p = prayer(listOf(cond("g", onGrains, para("a", "x")), cond("w", onWine, para("b", "y"))))
    assertEquals(listOf("b"), ids(resolve(p, chosen = setOf("wine"))))
    assertEquals(emptyList(), ids(resolve(p, chosen = emptySet())))
  }

  private val foods =
    Series(
      listOf(
        SeriesItem(onGrains, listOf(TextRun("al grains")), listOf(TextRun("ve'al grains"))),
        SeriesItem(onWine, listOf(TextRun("al wine")), listOf(TextRun("ve'al wine"))),
        SeriesItem(
          Condition(option = "fruit"),
          listOf(TextRun("al fruit")),
          listOf(TextRun("ve'al fruit")),
        ),
      )
    )

  private fun foodsFor(chosen: Set<String>?): String =
    runsOf(
        resolve(
          prayer(listOf(Paragraph("a", listOf(Segment("a.s", listOf(foods)))))),
          chosen = chosen,
        )
      )
      .joinToString("") { (it as TextRun).text }

  @Test
  fun aSeriesShowsTheChosenItemsJoinedTheFirstInItsOwnWords() {
    assertEquals("al grains, ve'al wine, ve'al fruit", foodsFor(null))
    assertEquals("al wine, ve'al fruit", foodsFor(setOf("wine", "fruit")))
    assertEquals("al fruit", foodsFor(setOf("fruit")))
    assertEquals("", foodsFor(emptySet()))
  }

  @Test
  fun aSeriesItemIsResolvedLikeAnyRun() {
    val custom =
      Series(
        listOf(
          SeriesItem(
            onGrains,
            listOf(
              Variant(
                mapOf(
                  Custom.TURKISH to listOf(TextRun("t")),
                  Custom.RHODESLI to listOf(TextRun("r")),
                )
              )
            ),
            listOf(TextRun("-")),
          )
        ),
        separator = "; ",
      )
    val p = prayer(listOf(Paragraph("a", listOf(Segment("a.s", listOf(custom))))))
    assertEquals(listOf(TextRun("t")), runsOf(resolve(p, custom = Custom.TURKISH)))
  }

  @Test
  fun anOptionCombinesWithTheDay() {
    val both = Condition(rules = listOf(Rule.SHABBAT), option = "grains")
    val p = prayer(listOf(cond("c", both, para("a", "x"))))
    assertEquals(emptyList(), ids(resolve(p, rules(), chosen = setOf("grains"))))
    assertEquals(listOf("a"), ids(resolve(p, rules(Rule.SHABBAT), chosen = setOf("grains"))))
  }

  @Test
  fun dropsConditionalWhenRuleFails() {
    val p = prayer(listOf(cond("c", Condition(rules = listOf(Rule.TACHANUN)), para("a", "x"))))
    assertEquals(emptyList(), ids(resolve(p, rules())))
  }

  @Test
  fun keepsContentsWhenRuleHolds() {
    val p = prayer(listOf(cond("c", Condition(rules = listOf(Rule.TACHANUN)), para("a", "x"))))
    assertEquals(listOf("a"), ids(resolve(p, rules(Rule.TACHANUN))))
  }

  @Test
  fun negatedRule() {
    val winter =
      cond("w", Condition(rules = listOf(Rule.BAREKHENU_SUMMER), negated = true), para("w1", "w"))
    val p = prayer(listOf(winter))
    assertEquals(listOf("w1"), ids(resolve(p, rules())))
    assertEquals(emptyList(), ids(resolve(p, rules(Rule.BAREKHENU_SUMMER))))
  }

  @Test
  fun anyOfRulesHoldsOnEitherDay() {
    val p =
      prayer(
        listOf(
          cond(
            "c",
            Condition(rules = listOf(Rule.HANUKKAH, Rule.PURIM)),
            para("a", "a"),
          )
        )
      )
    assertEquals(listOf("a"), ids(resolve(p, rules(Rule.HANUKKAH))))
    assertEquals(listOf("a"), ids(resolve(p, rules(Rule.PURIM))))
    assertEquals(listOf("a"), ids(resolve(p, rules(Rule.HANUKKAH, Rule.PURIM))))
  }

  @Test
  fun anyOfRulesDroppedWhenNoneHolds() {
    val p =
      prayer(
        listOf(cond("c", Condition(rules = listOf(Rule.HANUKKAH, Rule.PURIM)), para("a", "a")))
      )
    assertEquals(emptyList(), ids(resolve(p, rules(Rule.TACHANUN))))
  }

  @Test
  fun negatedAnyOfHoldsOnlyWhenNoneHolds() {
    val none =
      cond(
        "n",
        Condition(rules = listOf(Rule.HANUKKAH, Rule.PURIM), negated = true),
        para("n1", "n"),
      )
    val p = prayer(listOf(none))
    assertEquals(listOf("n1"), ids(resolve(p, rules(Rule.TACHANUN))))
    assertEquals(emptyList(), ids(resolve(p, rules(Rule.HANUKKAH))))
    assertEquals(emptyList(), ids(resolve(p, rules(Rule.PURIM))))
  }

  @Test
  fun anyOfCombinesWithCustom() {
    val turkish =
      cond(
        "t",
        Condition(rules = listOf(Rule.HANUKKAH, Rule.PURIM), custom = Custom.TURKISH),
        para("t1", "t"),
      )
    val p = prayer(listOf(turkish))
    assertEquals(listOf("t1"), ids(resolve(p, rules(Rule.PURIM), Custom.TURKISH)))
    assertEquals(emptyList(), ids(resolve(p, rules(Rule.PURIM), Custom.RHODESLI)))
    assertEquals(emptyList(), ids(resolve(p, rules(), Custom.TURKISH)))
  }

  @Test
  fun anyOfCombinesWithIgnoredRole() {
    val p =
      prayer(
        listOf(
          cond(
            "c",
            Condition(
              rules = listOf(Rule.HANUKKAH, Rule.PURIM),
              role = SpeakerRole.HAZZAN_REPETITION,
            ),
            para("a", "a"),
          )
        )
      )
    assertEquals(listOf("a"), ids(resolve(p, rules(Rule.PURIM))))
    assertEquals(emptyList(), ids(resolve(p, rules())))
  }

  @Test
  fun negatedWithoutRulesIsRejected() {
    assertFailsWith<IllegalArgumentException> { Condition(negated = true) }
  }

  @Test
  fun customOnlyBox() {
    val turkish =
      cond("t", Condition(rules = listOf(Rule.TACHANUN), custom = Custom.TURKISH), para("t1", "t"))
    val rhodesli =
      cond("r", Condition(rules = listOf(Rule.TACHANUN), custom = Custom.RHODESLI), para("r1", "r"))
    val p = prayer(listOf(turkish, rhodesli))
    val holding = rules(Rule.TACHANUN)
    assertEquals(listOf("t1"), ids(resolve(p, holding, Custom.TURKISH)))
    assertEquals(listOf("r1"), ids(resolve(p, holding, Custom.RHODESLI)))
  }

  @Test
  fun variantPicksCustom() {
    val variant =
      Variant(
        mapOf(Custom.TURKISH to listOf(TextRun("tk")), Custom.RHODESLI to listOf(TextRun("rh")))
      )
    val p = prayer(listOf(Paragraph("a", listOf(Segment("s", listOf(TextRun("x "), variant))))))
    assertEquals(
      listOf(TextRun("x "), TextRun("tk")),
      (resolve(p, custom = Custom.TURKISH).blocks[0] as Paragraph).segments[0].runs,
    )
    val onlyTurkish =
      prayer(
        listOf(
          Paragraph(
            "a",
            listOf(Segment("s", listOf(Variant(mapOf(Custom.TURKISH to listOf(TextRun("tk"))))))),
          )
        )
      )
    assertEquals(
      emptyList(),
      (resolve(onlyTurkish, custom = Custom.RHODESLI).blocks[0] as Paragraph).segments[0].runs,
    )
  }

  @Test
  fun conditionalRunReplacesWordsOnTheDaysItHolds() {
    val tenDays = Condition(rules = listOf(Rule.TEN_DAYS_OF_REPENTANCE))
    val otherDays = Condition(rules = listOf(Rule.TEN_DAYS_OF_REPENTANCE), negated = true)
    val p =
      prayer(
        listOf(
          Paragraph(
            "a",
            listOf(
              Segment(
                "s",
                listOf(
                  TextRun("x "),
                  ConditionalRun(otherDays, listOf(TextRun("usual"))),
                  ConditionalRun(tenDays, listOf(TextRun("king"))),
                ),
              )
            ),
          )
        )
      )
    assertEquals(listOf(TextRun("x "), TextRun("usual")), runsOf(resolve(p)))
    assertEquals(
      listOf(TextRun("x "), TextRun("king")),
      runsOf(resolve(p, rules(Rule.TEN_DAYS_OF_REPENTANCE))),
    )
  }

  @Test
  fun conditionalRunResolvesItsRuns() {
    val run = ConditionalRun(Condition(custom = Custom.TURKISH), listOf(turkishOnly))
    val p = prayer(listOf(Paragraph("a", listOf(Segment("s", listOf(run))))))
    assertEquals(listOf(TextRun("tk")), runsOf(resolve(p, custom = Custom.TURKISH)))
    assertEquals(emptyList(), runsOf(resolve(p, custom = Custom.RHODESLI)))
  }

  @Test
  fun conditionalRubricDropped() {
    val rubric =
      Rubric(
        "r",
        listOf(TextRun("say")),
        RubricRole.INSTRUCTION,
        Condition(rules = listOf(Rule.PURIM)),
      )
    val plain = Rubric("q", listOf(TextRun("always")), RubricRole.WHO_SAYS)
    val p = prayer(listOf(rubric, plain))
    assertEquals(listOf("q"), ids(resolve(p, rules())))
    assertEquals(listOf("r", "q"), ids(resolve(p, rules(Rule.PURIM))))
  }

  @Test
  fun aFrameKeepsWhatHoldsInsideIt() {
    val frame =
      Framed(
        "f",
        "Title",
        listOf(para("a", "x"), cond("c", Condition(rules = listOf(Rule.TACHANUN)), para("b", "y"))),
      )
    val out = resolve(prayer(listOf(frame)), rules())
    assertEquals(listOf(Framed("f", "Title", listOf(para("a", "x")))), out.blocks)
  }

  @Test
  fun aFrameWithNothingLeftForTheDayIsNotShown() {
    val frame =
      Framed("f", null, listOf(cond("c", Condition(rules = listOf(Rule.TACHANUN)), para("a", "x"))))
    assertEquals(emptyList(), ids(resolve(prayer(listOf(frame)), rules())))
  }

  @Test
  fun aWhenNoteOnAConditionalInsideAFrameIsRemovedAsOutsideOne() {
    val note = Note("n", NoteKind.WHEN, listOf(TextRun("when")), attachedTo = "c")
    val frame =
      Framed("f", null, listOf(cond("c", Condition(rules = listOf(Rule.TACHANUN)), para("a", "x"))))
    assertEquals(
      emptyList(),
      resolve(prayer(listOf(frame), listOf(note)), rules(Rule.TACHANUN)).notes,
    )
  }

  @Test
  fun whenNoteRemovedWithItsRef() {
    val note = Note("n", NoteKind.WHEN, listOf(TextRun("when")), attachedTo = "c")
    val kept = Note("k", NoteKind.SOURCE, listOf(TextRun("src")))
    val body =
      Paragraph("a", listOf(Segment("s", listOf(TextRun("x"), NoteRef("n"), NoteRef("k")))))
    val p =
      prayer(listOf(cond("c", Condition(rules = listOf(Rule.TACHANUN)), body)), listOf(note, kept))
    val out = resolve(p, rules(Rule.TACHANUN))
    assertEquals(listOf(kept), out.notes)
    assertEquals(
      listOf(TextRun("x"), NoteRef("k")),
      (out.blocks[0] as Paragraph).segments[0].runs,
    )
  }

  @Test
  fun nestedConditionals() {
    val inner = cond("in", Condition(rules = listOf(Rule.HANUKKAH)), para("a", "a"))
    val outer = cond("out", Condition(rules = listOf(Rule.TACHANUN)), inner, para("b", "b"))
    val p = prayer(listOf(outer))
    assertEquals(listOf("a", "b"), ids(resolve(p, rules(Rule.TACHANUN, Rule.HANUKKAH))))
    assertEquals(listOf("b"), ids(resolve(p, rules(Rule.TACHANUN))))
    assertEquals(emptyList(), ids(resolve(p, rules(Rule.HANUKKAH))))
  }

  @Test
  fun roshChodeshDuringHanukkah() {
    val p =
      prayer(
        listOf(
          cond("rc", Condition(rules = listOf(Rule.ROSH_CHODESH)), para("a", "a")),
          cond("h", Condition(rules = listOf(Rule.HANUKKAH)), para("b", "b")),
        )
      )
    assertEquals(listOf("a", "b"), ids(resolve(p, rules(Rule.ROSH_CHODESH, Rule.HANUKKAH))))
  }

  @Test
  fun fastOnErevShabbat() {
    val p =
      prayer(
        listOf(
          cond("f", Condition(rules = listOf(Rule.PUBLIC_FAST)), para("a", "a")),
          cond("e", Condition(rules = listOf(Rule.EREV_SHABBAT)), para("b", "b")),
        )
      )
    assertEquals(listOf("a", "b"), ids(resolve(p, rules(Rule.PUBLIC_FAST, Rule.EREV_SHABBAT))))
  }

  @Test
  fun turkishBoxRuleFails() {
    val p =
      prayer(
        listOf(
          cond(
            "t",
            Condition(rules = listOf(Rule.TACHANUN), custom = Custom.TURKISH),
            para("a", "a"),
          )
        )
      )
    assertEquals(emptyList(), ids(resolve(p, rules(), Custom.TURKISH)))
  }

  @Test
  fun rhodesliBoxRuleFails() {
    val p =
      prayer(
        listOf(
          cond(
            "r",
            Condition(rules = listOf(Rule.TACHANUN), custom = Custom.RHODESLI),
            para("a", "a"),
          )
        )
      )
    assertEquals(emptyList(), ids(resolve(p, rules(), Custom.RHODESLI)))
  }

  private val choice =
    Choice(
      "ch",
      listOf(
        ChoiceOption("o1", listOf(TextRun("one"))),
        ChoiceOption("o2", listOf(TextRun("two"))),
      ),
    )
  private val choicePrayer = prayer(listOf(Paragraph("a", listOf(Segment("s", listOf(choice))))))

  private fun runsOf(p: Prayer) = (p.blocks[0] as Paragraph).segments[0].runs

  @Test
  fun choiceDefaultsToPrinted() {
    assertEquals(listOf(Chosen("ch", "o1", listOf(TextRun("one")))), runsOf(resolve(choicePrayer)))
  }

  @Test
  fun choiceUsesPreference() {
    val out = resolve(choicePrayer, wordings = mapOf("ch" to "o2"))
    assertEquals(listOf(Chosen("ch", "o2", listOf(TextRun("two")))), runsOf(out))
  }

  @Test
  fun choiceUnknownOptionFallsBack() {
    val out = resolve(choicePrayer, wordings = mapOf("ch" to "zzz"))
    assertEquals(listOf(Chosen("ch", "o1", listOf(TextRun("one")))), runsOf(out))
  }

  @Test
  fun emptyChoiceDropped() {
    val p =
      prayer(
        listOf(Paragraph("a", listOf(Segment("s", listOf(TextRun("x"), Choice("c", emptyList()))))))
      )
    assertEquals(listOf(TextRun("x")), runsOf(resolve(p)))
  }

  @Test
  fun emptiedSegmentKept() {
    val p = prayer(listOf(Paragraph("a", listOf(Segment("s", listOf(Variant(emptyMap())))))))
    val out = resolve(p)
    assertEquals(listOf(Segment("s", emptyList())), (out.blocks[0] as Paragraph).segments)
  }

  @Test
  fun resolvesNestedRuns() {
    val variant = Variant(mapOf(Custom.TURKISH to listOf(TextRun("tk"))))
    val nested = Choice("c", listOf(ChoiceOption("o", listOf(variant))))
    val wrapped = Response(listOf(Link(listOf(nested, NoteRef("gone")), "t")))
    val p = prayer(listOf(Paragraph("a", listOf(Segment("s", listOf(wrapped))))))
    assertEquals(
      listOf(Response(listOf(Link(listOf(Chosen("c", "o", listOf(TextRun("tk")))), "t")))),
      runsOf(resolve(p, custom = Custom.TURKISH)),
    )
  }

  @Test
  fun resolvesTheRunsOfAnAside() {
    val variant = Variant(mapOf(Custom.TURKISH to listOf(TextRun("tk"))))
    val p = prayer(listOf(Paragraph("a", listOf(Segment("s", listOf(Aside(listOf(variant))))))))
    assertEquals(
      listOf(Aside(listOf(TextRun("tk")))),
      runsOf(resolve(p, custom = Custom.TURKISH)),
    )
  }

  @Test
  fun roleIsIgnored() {
    val p =
      prayer(listOf(cond("c", Condition(role = SpeakerRole.HAZZAN_REPETITION), para("a", "a"))))
    assertEquals(listOf("a"), ids(resolve(p)))
  }

  private val turkishOnly = Variant(mapOf(Custom.TURKISH to listOf(TextRun("tk"))))

  @Test
  fun rubricRunsResolved() {
    val rubric = Rubric("r", listOf(turkishOnly), RubricRole.INSTRUCTION)
    val out = resolve(prayer(listOf(rubric)), custom = Custom.TURKISH)
    assertEquals(listOf(TextRun("tk")), (out.blocks[0] as Rubric).runs)
  }

  @Test
  fun noteRunsResolved() {
    val note = Note("n", NoteKind.SOURCE, listOf(turkishOnly))
    val out = resolve(prayer(emptyList(), listOf(note)), custom = Custom.TURKISH)
    assertEquals(listOf(TextRun("tk")), out.notes[0].runs)
  }

  @Test
  fun chosenRunsResolved() {
    val chosen = Chosen("c", "o", listOf(turkishOnly))
    val p = prayer(listOf(Paragraph("a", listOf(Segment("s", listOf(chosen))))))
    assertEquals(
      listOf(Chosen("c", "o", listOf(TextRun("tk")))),
      runsOf(resolve(p, custom = Custom.TURKISH)),
    )
  }
}
