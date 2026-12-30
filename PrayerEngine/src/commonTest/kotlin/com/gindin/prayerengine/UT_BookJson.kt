/*
 * Copyright (c) 2026. Jay R. Gindin
 */

package com.gindin.prayerengine

import com.gindin.prayerengine.model.Aside
import com.gindin.prayerengine.model.Block
import com.gindin.prayerengine.model.Book
import com.gindin.prayerengine.model.Choice
import com.gindin.prayerengine.model.ChoiceOption
import com.gindin.prayerengine.model.Chosen
import com.gindin.prayerengine.model.Condition
import com.gindin.prayerengine.model.Conditional
import com.gindin.prayerengine.model.ConditionalRun
import com.gindin.prayerengine.model.Custom
import com.gindin.prayerengine.model.Framed
import com.gindin.prayerengine.model.Heading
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
import com.gindin.prayerengine.model.Section
import com.gindin.prayerengine.model.Segment
import com.gindin.prayerengine.model.Selection
import com.gindin.prayerengine.model.SelectionOption
import com.gindin.prayerengine.model.Series
import com.gindin.prayerengine.model.SeriesItem
import com.gindin.prayerengine.model.Service
import com.gindin.prayerengine.model.SpeakerRole
import com.gindin.prayerengine.model.TextRun
import com.gindin.prayerengine.model.Variant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UT_BookJson {
  private val series =
    Series(
      listOf(
        SeriesItem(
          Condition(rules = listOf(Rule.SHABBAT)),
          listOf(TextRun("al")),
          listOf(TextRun("ve'al")),
        )
      ),
      separator = "; ",
    )

  private fun samplePrayer(): Prayer {
    val runs =
      listOf(
        TextRun("shalom"),
        TextRun("bold", bold = true),
        NoteRef("n1"),
        Variant(
          mapOf(
            Custom.RHODESLI to listOf(TextRun("r")),
            Custom.TURKISH to listOf(TextRun("t")),
          )
        ),
        Response(listOf(TextRun("amen"))),
        Aside(listOf(TextRun("if ten, add"), TextRun("word", bold = true))),
        series,
        Link(listOf(TextRun("see")), "p2"),
        Link(listOf(TextRun("pending")), null),
        Choice(
          "c1",
          listOf(
            ChoiceOption("o1", listOf(TextRun("one"))),
            ChoiceOption("o2", listOf(TextRun("two"))),
          ),
        ),
        Chosen("c1", "o2", listOf(TextRun("two"))),
        ConditionalRun(
          Condition(listOf(Rule.TEN_DAYS_OF_REPENTANCE), negated = true),
          listOf(TextRun("usual")),
        ),
      )
    val blocks: List<Block> =
      listOf(
        Heading("h1", "Title", 2),
        Paragraph("p1", listOf(Segment("s1", runs))),
        Rubric(
          "r1",
          listOf(TextRun("say")),
          RubricRole.WHO_SAYS,
          Condition(listOf(Rule.TACHANUN, Rule.PURIM), negated = true, custom = Custom.TURKISH),
        ),
        Rubric("r2", listOf(TextRun("do")), RubricRole.INSTRUCTION),
        Framed("f1", "Framed", listOf(Rubric("r3", listOf(TextRun("in")), RubricRole.INSTRUCTION))),
        Framed("f2", null, emptyList()),
        Conditional(
          "k1",
          Condition(role = SpeakerRole.HAZZAN_REPETITION),
          listOf(Heading("h2", "Inner", 3)),
        ),
      )
    return Prayer(
      "mincha",
      "Mincha",
      Service.MINCHA,
      blocks,
      listOf(Note("n1", NoteKind.WHEN, listOf(TextRun("why")), attachedTo = "k1")),
    )
  }

  @Test
  fun prayerRoundTrips() {
    val prayer = samplePrayer()
    assertEquals(prayer, BookJson.decodePrayer(BookJson.encodePrayer(prayer)))
  }

  @Test
  fun bookRoundTrips() {
    val book =
      Book(
        BookJson.FORMAT_VERSION,
        listOf(
          Section(
            "a",
            "A",
            children =
              listOf(
                Section("b", "B", prayerId = "mincha", anchorId = "h1"),
                Section("c", "C", children = listOf(Section("d", "D"))),
                Section("e", "E", prayerId = "arvit", service = Service.ARVIT),
              ),
          )
        ),
      )
    assertEquals(book, BookJson.decodeBook(BookJson.encodeBook(book)))
  }

  @Test
  fun aSectionMayNameItsPrayersService() {
    val book =
      BookJson.decodeBook(
        """{"formatVersion":1,"sections":[
          {"id":"a","title":"A","prayerId":"arvit","service":"ARVIT"},
          {"id":"b","title":"B","prayerId":"mincha"}]}"""
      )
    assertEquals(listOf(Service.ARVIT, null), book.sections.map { it.service })
  }

  @Test
  fun onlyASectionThatOpensAWholePrayerNamesAService() {
    for (section in
      listOf(
        """{"id":"a","title":"A","service":"ARVIT"}""",
        """{"id":"a","title":"A","prayerId":"arvit","anchorId":"h1","service":"ARVIT"}""",
      )) {
      assertFailsWith<BookFormatException> {
        BookJson.decodeBook("""{"formatVersion":1,"sections":[$section]}""")
      }
    }
  }

  @Test
  fun rejectsOtherFormatVersion() {
    assertFailsWith<BookFormatException> {
      BookJson.decodeBook("""{"formatVersion":2,"sections":[]}""")
    }
    val wrapped =
      BookJson.encodePrayer(samplePrayer()).replace("\"formatVersion\":1", "\"formatVersion\":2")
    assertFailsWith<BookFormatException> { BookJson.decodePrayer(wrapped) }
  }

  @Test
  fun discriminatorIsType() {
    val json = BookJson.encodePrayer(samplePrayer())
    assertTrue(json.contains("\"type\":\"Heading\""), json)
  }

  @Test
  fun typeNamesAreStable() {
    val json = BookJson.encodePrayer(samplePrayer())
    listOf(
        "Heading",
        "Paragraph",
        "Rubric",
        "Conditional",
        "TextRun",
        "NoteRef",
        "Variant",
        "Response",
        "Link",
        "Choice",
        "Chosen",
        "ConditionalRun",
        "Aside",
        "Series",
        "Framed",
      )
      .forEach { assertTrue(json.contains("\"type\":\"$it\""), "$it in $json") }
  }

  @Test
  fun decodesHandWrittenPrayer() {
    val text =
      """
        {"formatVersion":1,"prayer":{"id":"p","title":"T","service":"SHACHRIT",
         "blocks":[
          {"type":"Heading","id":"h","text":"H","level":1},
          {"type":"Paragraph","id":"pa","segments":[{"id":"s","runs":[
            {"type":"TextRun","text":"a"},
            {"type":"NoteRef","noteId":"n"},
            {"type":"Variant","byCustom":{"RHODESLI":[{"type":"TextRun","text":"r"}]}},
            {"type":"Response","runs":[{"type":"TextRun","text":"amen","bold":true}]},
            {"type":"Link","runs":[{"type":"TextRun","text":"l"}]},
            {"type":"Choice","id":"c","options":[{"id":"o","runs":[{"type":"TextRun","text":"x"}]}]},
            {"type":"Chosen","choiceId":"c","optionId":"o","runs":[{"type":"TextRun","text":"x"}]},
            {"type":"ConditionalRun","condition":{"rules":["TEN_DAYS_OF_REPENTANCE"]},
             "runs":[{"type":"TextRun","text":"k"}]}
          ]}]},
          {"type":"Rubric","id":"r","runs":[{"type":"TextRun","text":"i"}],"role":"INSTRUCTION"},
          {"type":"Conditional","id":"k","condition":{"rules":["TACHANUN"]},"blocks":[]}
         ],
         "notes":[{"id":"n","kind":"SOURCE","runs":[]}]}}
        """
    val expected =
      Prayer(
        "p",
        "T",
        Service.SHACHRIT,
        listOf(
          Heading("h", "H", 1),
          Paragraph(
            "pa",
            listOf(
              Segment(
                "s",
                listOf(
                  TextRun("a"),
                  NoteRef("n"),
                  Variant(mapOf(Custom.RHODESLI to listOf(TextRun("r")))),
                  Response(listOf(TextRun("amen", bold = true))),
                  Link(listOf(TextRun("l")), null),
                  Choice("c", listOf(ChoiceOption("o", listOf(TextRun("x"))))),
                  Chosen("c", "o", listOf(TextRun("x"))),
                  ConditionalRun(
                    Condition(listOf(Rule.TEN_DAYS_OF_REPENTANCE)),
                    listOf(TextRun("k")),
                  ),
                ),
              )
            ),
          ),
          Rubric("r", listOf(TextRun("i")), RubricRole.INSTRUCTION),
          Conditional("k", Condition(listOf(Rule.TACHANUN)), emptyList()),
        ),
        listOf(Note("n", NoteKind.SOURCE, emptyList())),
      )
    assertEquals(expected, BookJson.decodePrayer(text))
  }

  @Test
  fun decodesConditionNamingSeveralRules() {
    val text =
      """
      {"formatVersion":1,"prayer":{"id":"p","title":"T","service":"MINCHA","blocks":[
        {"type":"Conditional","id":"k",
         "condition":{"rules":["HANUKKAH","PURIM"],"negated":true},"blocks":[]}
      ],"notes":[]}}
      """
    val block = BookJson.decodePrayer(text).blocks.single() as Conditional
    assertEquals(Condition(listOf(Rule.HANUKKAH, Rule.PURIM), negated = true), block.condition)
  }

  @Test
  fun negatedConditionWithoutRulesIsBookFormatException() {
    val text =
      """
      {"formatVersion":1,"prayer":{"id":"p","title":"T","service":"MINCHA","blocks":[
        {"type":"Conditional","id":"k","condition":{"negated":true},"blocks":[]}
      ],"notes":[]}}
      """
    assertFailsWith<BookFormatException> { BookJson.decodePrayer(text) }
  }

  @Test
  fun singularRuleFieldIsRejected() {
    val text =
      """
      {"formatVersion":1,"prayer":{"id":"p","title":"T","service":"MINCHA","blocks":[
        {"type":"Conditional","id":"k","condition":{"rule":"PURIM"},"blocks":[]}
      ],"notes":[]}}
      """
    assertFailsWith<BookFormatException> { BookJson.decodePrayer(text) }
  }

  @Test
  fun malformedJsonIsBookFormatException() {
    val e = assertFailsWith<BookFormatException> { BookJson.decodeBook("{not json") }
    assertNotNull(e.cause)
    assertFailsWith<BookFormatException> { BookJson.decodePrayer("[1]") }
  }

  @Test
  fun missingFormatVersionIsBookFormatException() {
    assertFailsWith<BookFormatException> { BookJson.decodeBook("""{"sections":[]}""") }
    assertFailsWith<BookFormatException> {
      BookJson.decodeBook("""{"formatVersion":"1","sections":[]}""")
    }
  }

  @Test
  fun unknownTypeIsBookFormatException() {
    val text =
      """{"formatVersion":1,"prayer":{"id":"p","title":"T","service":"MINCHA",
        "blocks":[{"type":"Nope","id":"h"}],"notes":[]}}"""
    val e = assertFailsWith<BookFormatException> { BookJson.decodePrayer(text) }
    assertNotNull(e.cause)
  }

  @Test
  fun aPrayerSaidAtAnyTimeNamesNoService() {
    val text = """{"formatVersion":1,"prayer":{"id":"p","title":"T","blocks":[],"notes":[]}}"""

    val prayer = BookJson.decodePrayer(text)

    assertEquals(null, prayer.service)
    assertEquals(prayer, BookJson.decodePrayer(BookJson.encodePrayer(prayer)))
  }

  @Test
  fun aPrayerDeclaresTheSelectionsItsConditionsName() {
    val options = listOf(SelectionOption("grains", "Grains"), SelectionOption("wine", "Wine"))
    val prayer =
      Prayer(
        "p",
        "T",
        blocks = listOf(Conditional("c", Condition(option = "wine"), emptyList())),
        notes = emptyList(),
        selections = listOf(Selection("food", "What did you eat?", options)),
      )

    assertEquals(prayer, BookJson.decodePrayer(BookJson.encodePrayer(prayer)))
  }

  @Test
  fun aSelectionNeedsOptionsWithDistinctIds() {
    assertFailsWith<IllegalArgumentException> { Selection("food", "Food", emptyList()) }
    assertFailsWith<IllegalArgumentException> {
      Selection("food", "Food", listOf(SelectionOption("a", "A"), SelectionOption("a", "B")))
    }
  }

  @Test
  fun aConditionMayNameOnlyAnOptionOfTheirPrayer() {
    assertFailsWith<IllegalArgumentException> {
      Prayer(
        "p",
        "T",
        blocks = listOf(Conditional("c", Condition(option = "wine"), emptyList())),
        notes = emptyList(),
      )
    }
  }

  @Test
  fun anOptionNamedInsideAParagraphMustBeDeclaredToo() {
    val run = ConditionalRun(Condition(option = "wine"), listOf(TextRun("x")))
    assertFailsWith<IllegalArgumentException> {
      Prayer(
        "p",
        "T",
        blocks = listOf(Paragraph("a", listOf(Segment("a.s", listOf(run))))),
        notes = emptyList(),
      )
    }
  }

  @Test
  fun anOptionNamedInsideAnAsideMustBeDeclaredToo() {
    val run = Aside(listOf(ConditionalRun(Condition(option = "wine"), listOf(TextRun("x")))))
    assertFailsWith<IllegalArgumentException> {
      Prayer(
        "p",
        "T",
        blocks = listOf(Paragraph("a", listOf(Segment("a.s", listOf(run))))),
        notes = emptyList(),
      )
    }
  }

  @Test
  fun anOptionNamedInsideAFrameMustBeDeclaredToo() {
    val inside = Conditional("c", Condition(option = "wine"), emptyList())
    assertFailsWith<IllegalArgumentException> {
      Prayer("p", "T", blocks = listOf(Framed("f", null, listOf(inside))), notes = emptyList())
    }
  }

  @Test
  fun anOptionNamedByASeriesItemMustBeDeclaredToo() {
    val item = SeriesItem(Condition(option = "wine"), listOf(TextRun("x")), listOf(TextRun("y")))
    assertFailsWith<IllegalArgumentException> {
      Prayer(
        "p",
        "T",
        blocks = listOf(Paragraph("a", listOf(Segment("a.s", listOf(Series(listOf(item))))))),
        notes = emptyList(),
      )
    }
  }

  @Test
  fun twoSelectionsOfAPrayerMayNotShareAnOptionId() {
    val wine = listOf(SelectionOption("wine", "Wine"))
    assertFailsWith<IllegalArgumentException> {
      Prayer(
        "p",
        "T",
        blocks = emptyList(),
        notes = emptyList(),
        selections = listOf(Selection("a", "A", wine), Selection("b", "B", wine)),
      )
    }
  }

  @Test
  fun missingRequiredFieldIsBookFormatException() {
    assertFailsWith<BookFormatException> { BookJson.decodeBook("""{"formatVersion":1}""") }
  }

  @Test
  fun unknownKeyIsRejected() {
    assertFailsWith<BookFormatException> {
      BookJson.decodeBook("""{"formatVersion":1,"sections":[],"extra":1}""")
    }
  }

  @Test
  fun encodeBookRequiresCurrentVersion() {
    assertFailsWith<IllegalArgumentException> { BookJson.encodeBook(Book(2, emptyList())) }
  }
}
