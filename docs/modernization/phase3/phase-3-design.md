# Phase 3: The Zehut Yosef Siddur, Starting With Weekday Mincha

**Date:** 2026-12-02
**Status:** Approved by the maintainer on 2026-12-02. Decisions D1 to D22 were made with the maintainer between 2026-11-30 and 2026-12-02, and D23 to D25 on 2026-12-06 (Section 9). Where the text says "proposed", it is the author's call, with the reason given.
**Implementation status (2026-12-09):** the weekday Mincha reader is built in the `sidur` flavor: the converter, the day rules, the Compose reader with notes, contents, bookmarks and settings, and the accessibility checks. It is waiting on the maintainer's read-through of the real text on a phone (implementation plan, Task 21, Step 4) and on the emulator jobs passing for the last change. The milestones in Section 12 come after it.
**Scope:** `:ZehutYosef` (the `sidur` flavor only), a new `:PrayerEngine` module, a converter in the private text repository `jgindin/zehut-yosef`, and a new shared Android library that takes the device-location code out of `:Zmanim`. The `barMitzvah` flavor and the Zmanim app's behavior are unchanged.
**Depends on:** Phase 2 (complete on `main`).
**Estimated effort:** 7 to 10 weeks for the first slice, weekday Mincha end to end (Section 11). The rest of the siddur is content and rules added on the same base, and is sized after the slice.

---

## 1. Intent

Only the Bar Mitzvah edition of Zehut Yosef has ever been published: Mincha, Arvit, Birkat Hamazon and Me'en Shalosh, shown as plain text files. The goal is the **full Zehut Yosef siddur** on a phone, including Hamesh Taaniyot, Selichot and the rest. It must be faithful to the printed book, its instructions and footnotes included. It must follow the date, showing what is said today. And it must have a modern look whose first priority is readability.

The maintainer's sense is that the full siddur needs more from the screens than today's app can give. It has hundreds of pages, footnotes, instructions, passages that depend on the day, and two customs. So the look is designed together with the content model, not after it. This phase therefore builds **one prayer, weekday Mincha, all the way through**:

- exported from DavkaWriter;
- converted into a structured prayer model, with its footnotes and instructions;
- shown according to the date rules;
- in the new reader.

After that, widening to the rest of the siddur is mostly content and rules.

## 2. Current state (verified against `main` on 2026-12-02)

| Piece | What exists | Consequence |
|---|---|---|
| Text | About 110 `.txt` files under `ZehutYosef/src/main/assets/tefilla/…` and `berachot/…`, loaded by `LoadSectionTextTask` and shown in a `TextView`. No bold, no headings, no footnotes, no marking of special-day passages. | The text has lost the book's structure. The new pipeline starts again from the book's own source files. |
| Date logic | `tefilla/DoWeSay.java` holds a few rules (Barekhenu summer/winter by the Dec 4/5 rule, Morid HaTal, and so on) using `:ZmanLib`'s `HebrewCalendar`. There is no location, so the day does not change at sunset. | These rules are the source of the new rule set (D15). `UT_DoWeSay` and `UT_DoWeSayTachanun` test them by date; the Tachanun test lists page 43's days. |
| Flavors | `barMitzvah` (`com.gindin.barmitzvah`, published, real users) and `sidur` (`com.gindin.zehutyosef`, never published; adds `Shachrit.java`). | The new reader goes into `sidur` first; `barMitzvah` is cut over to it later (D9). |
| Fonts | `assets/fonts/Shlomo.ttf` and the Taamey CLM fonts (Frank, David, Ashkenaz). | The reader offers all four (Section 6.4). |
| Location | The rules are in `:ZmanLib` (`com.gindin.zmanlib.location`: `LocationSource`, `LocationState`, the elevation policy). The Android code that gets a fix, `FusedLocationSource` (about 290 lines), is in `:Zmanim` and imports Zmanim's preferences and `PlaceResolution`. | It must be untangled and moved before the siddur can use it (D11). |
| Source text | DavkaWriter `.dwd` files in the maintainer's `~/Documents/Siddur`. The maintainer exported Mincha to RTF (D2). | See 2.1. |

### 2.1 What the RTF export contains (checked on Mincha, 2026-12-01)

- **Encoding:** the RTF is ASCII. Every character is a `\uNNNN` escape, followed by a cp1255 fallback byte, or by `?` where cp1255 has no equivalent. The Hebrew is real Unicode with full nikud, and the cantillation in the Torah passages is intact (168 marks).
- **Presentation forms:** about 3,200 characters are Unicode presentation forms (for example U+FB35, vav with dagesh). NFC normalization turns them into letter plus point.
- **Footnotes:** real `{\*\footnote …}` groups at their anchor point, 23 in Mincha. They hold English text with Hebrew words mixed in.
- **Formatting:**
  - bold opening words (`\b`);
  - a boxed title;
  - centred headings (`\qc`), such as "תהלים פד" and source lines like "במדבר כח: א - ח".
- **Special-day passages:** shaded, bordered paragraphs (`\shading`, `\cbpat`, `\brdr*`), each with an English label. The labels in Mincha:
  - "Between Rosh Ashana and Yom Kippur" and "T - Between Rosh Ashana and Yom Kippur";
  - "On a public Fast Day, the Ḥazzan says this at the repetition" and "…, an individual says";
  - "On Rosh Hodesh", "On Hanukkah", "On Purim", "On Hanukkah and Purim";
  - "On Erev Shabbat, …".
- **Summer and winter Barekhenu:** set in columns (`\cols`), labelled "(In summer)" and "(In winter)", with date footnotes.
- **Morid HaTal and Mashiv HaRuach** (the Amidah's second blessing): set the same way, in columns labelled "(summer)" and "(winter)", each label carrying a footnote with its date range. Both columns end in "(לִבְרָכָה)", the congregation's response during the repetition (D25).
- **A wording some say** (the Amidah's fourth blessing): the book prints "דֵּעָה וּבִינָה וְהַשְׂכֵּל" with a footnote at its start, "Some say חׇכְמָה בִּינָה וָדָֽעַת". The footnote does not say how many words it replaces.
- **Instructions in the text:** English rubrics, for example:
  - "(Congregation, repeated by Ḥazzan)";
  - "Take 3 steps back, bow to the left and say";
  - "On days Tahanunim ARE NOT said (see page 43), skip to …";
  - "(See page 481)".

  Some of these refer to **printed page numbers**.
- **Alternative readings:** "(נ״א …)", a variant that anyone may say. Mincha has two: "כַּכָּתוּב (נ״א וְכֵן כָּתוּב)" in the Kedusha and "לְהֶֽבֶל (נ״א לָהֶֽבֶל)" in Alenu. Each becomes a wording choice (D24).
- **Congregational responses:** "(לִבְרָכָה)" after Morid HaTal and after Mashiv HaRuach is said by the congregation during the Ḥazzan's repetition (D25).
- **Customs:** besides the "T - …" box, the book marks words and phrases with `{ R - … }` (Rhodesli) and `[ T - … ]` (Turkish), and in some places with bare braces `{ … }` (Rhodesli) and bare square brackets `[ … ]` (Turkish), with no letter (D7). Mincha has two inline: Turkish additions in the Vidui (`[ T - וְאַנְשֵׁי בֵיתֵֽינוּ ]` and `[ T - לֵיצָנוּת וְנִבְלוּת הַפֶּה, ]`). In the export the "- T" is a separate small bold English run, and the brackets are stored in logical (right-to-left) order, so the character the RTF stores as `[` is the one a reader sees as the closing bracket.
- **Judeo-Spanish:** the text includes the greetings "Buenas tadres" and "Buenas tengas, salud i vida".

## 3. Goals

1. **Weekday Mincha in the `sidur` app, faithful to the book.** Every word of the export appears where the book has it: Hebrew, nikud, cantillation, bold, headings, instructions and footnotes. Nothing is invented, and nothing is dropped without a report.
2. **The day's Mincha.** Passages that depend on the date are shown or hidden according to the rules, using the user's location for sunset (D10, D11). Covered for the slice:
   - Tachanun;
   - Aneinu (public fast; Ḥazzan and individual);
   - Ya'aleh VeYavo;
   - Al HaNissim (Hanukkah, Purim);
   - the Ten Days of Repentance;
   - Barekhenu summer/winter;
   - Morid HaTal / Mashiv HaRuach;
   - Erev Shabbat.

   Passages that do not apply are not shown (D19). The date the app uses is always in the header, and can be changed there.
3. **A modern reader built for readability:**
   - light and dark themes;
   - adjustable text size, with today's density (about 9 to 10 words a line) as the default (D6);
   - a table of contents that jumps to any section;
   - bookmarks.
4. **Instructions and footnotes present but not in the way:**
   - B, tap a marker, is the default, with A, inline, as a setting (D3);
   - notes are stored by kind (D4).
5. **The Rhodesli/Turkish switch.**
6. **A model that is ready for the rest of the siddur and for the English translation** (Section 7), so that neither forces a rework of the slice.

## 4. Non-goals and anti-goals

**Not in this phase's first slice:**
- any prayer other than weekday Mincha;
- the English translation and its three layouts (designed for in Section 7, built later);
- the user's own notes (D13);
- changes to the `barMitzvah` app;
- Shabbat and festival Mincha;
- iOS and Wear.

**Anti-goals** (a failure even if everything else works):
- **A passage silently missing or silently shown.** If the converter cannot read a label, a marker or a footnote, the build fails. The app shows the date its choices are based on, so a passage that is missing for the wrong reason can be traced to a wrong date.
- **Text that differs from the book** except where intended: NFC normalization, the English rewordings the maintainer approves (Section 7), and page references turned into links.
- **Lower density or readability than today's app.**
- **Bookmarks that break** when a corrected export arrives.
- **A second copy of the location code** (D11).

## 5. Approaches considered

| | A. New look first, on today's text | B. Engine first, look last (the roadmap's order) | C. One prayer end to end in the new look (**chosen**, D1) |
|---|---|---|---|
| What | Rebuild the screens around the existing `.txt` files; build the engine afterwards | Converter, model, rules; a bare-bones reader; then design the look | Weekday Mincha through every layer: export, converter, model, rules, new screens |
| For | Visible progress soonest | Screens are designed once, against finished content | Look and model are designed together, against real footnotes and date logic; the new app is visible early; Mincha is short and is in today's app for comparison |
| Against | The screens are designed for plain text, so they are reworked once footnotes, rules and customs arrive | Months before anything looks different; nobody sees how a footnote reads on a phone, and that should shape the model | The first slice is slow, because it builds every layer at once |

C blends the roadmap's Phase 3 with the reading parts of Phase 4b (Section 12).

## 6. Design

### 6.1 Pipeline and modules

```
DavkaWriter .dwd ──(maintainer exports)──> RTF ──> converter ──> book data (JSON) ──> :PrayerEngine ──> reader (Compose, `sidur` flavor)
                                                     │                                      ▲
                                    reviewed side files                             LiturgicalDay
                                    (labels, note kinds, ids)                    (:ZmanLib + location)
```

- **The text is private (D14).** The siddur's text, in every form, lives in the maintainer's private repository `github.com/jgindin/zehut-yosef`, never in the public `jgindin/zmanim`. That covers the RTF exports, the side files and the converted JSON.
- **The converter lives in the private repository too (D18).** It is a small Gradle JVM project there, with its own CI. Its tests run against the real exports, and it only ever serves this text. It depends on `:PrayerEngine` from the public repository, which the private repository pins with a git submodule of `jgindin/zmanim` (author's call; a composite build, `includeBuild`, of that submodule). The converter therefore always writes exactly the model the pinned app reads.
  - A model change is a public PR to `:PrayerEngine` (with the sample book updated), followed by a private PR that moves the submodule pin, adjusts the converter and regenerates the JSON.
  - The converter runs by hand when a new export arrives, and the maintainer commits its output in the private repository. The app never parses RTF or DavkaWriter.
- **Where the app finds the private text (proposed):** a Gradle property, for example `zehutyosef.textDir` in `~/.gradle/gradle.properties`, pointing to a local checkout of `jgindin/zehut-yosef`. This is the same approach as the signing properties. The private repository's existing 2017 contents (`src/…`) are left alone. The new material goes in new top-level folders, for example `converter/`, `sources/` (RTF), `book/` (side files) and `generated/` (JSON).
- **Building without the text (proposed):** when `zehutyosef.textDir` is not set, the `sidur` flavor builds with a small, hand-written, **invented sample book** (JSON) in the public repository. It exercises every block kind, rule, custom and note kind, so the public CI, forks and the screenshot and emulator tests need no access to the private repository and no secret. Because it is written against `:PrayerEngine`'s model in the same repository, a model change that breaks it fails the public CI. **A `sidur` release build fails if `zehutyosef.textDir` is not set,** so the sample book can never ship.
- **Its inputs** are the RTF exports plus small, reviewed side files, all in the private repository:
  - the label table (6.3);
  - the footnote-kind table (6.2);
  - the permanent-id map (6.5);
  - the page map (6.3).
- **Its output** is one JSON file per prayer, written with `kotlinx.serialization` against `:PrayerEngine`'s model. When `zehutyosef.textDir` is set, the build adds it to the `sidur` flavor's assets.
- **It fails the build on anything it cannot place:**
  - an unknown label;
  - an unclosed custom marker (`{ R -`, `[ T -`, or a bare `{` or `[`);
  - a footnote with no kind;
  - a page reference whose page the page map (6.3) places inside a converted prayer, but which it cannot resolve to a unit there.

  It also writes a short report of what changed since the last conversion.
- **Every run converts the whole book** (every export in `sources/`), not just the new export, so references between prayers are resolved against everything converted so far (6.3).
- **`:PrayerEngine`** is a Kotlin Multiplatform module, as in the roadmap's module graph (`commonMain`, `explicitApi()` on from the start). It holds the model, the rules, and the function that, given a `LiturgicalDay` and the user's settings, produces what to show. It has no Android dependency, so the converter, the app and later iOS can all use it.
- **The reader** is Compose, in the `sidur` flavor. The existing Java screens stay for `barMitzvah` until it is cut over (D9); since the cut-over, the reader is both flavors' only siddur screen.

### 6.2 The prayer model (proposed)

A tree, from the table of contents down to inline text:

- **`Book`** holds nested **`Section`**s (for example Weekday → Mincha). Sections are the table of contents. The tree has any depth, so the full siddur fits without change (D12).
- **`Prayer`** (for example Mincha) holds **blocks**:
  - **`Heading`**: a title, or a source line such as "תהלים פד".
  - **`Paragraph`**: a list of inline runs (below). Each paragraph is split into **units** (verse, line, or blessing sentence), the granularity that bookmarks and the future translation use. A unit is the smallest thing with a permanent id (6.5).
  - **`Rubric`**: an English instruction from the body of the book, such as "Led by the Ḥazzan…" or "Take 3 steps back…". A rubric has a role: a general instruction, or a who-says-it label ("Congregation, repeated by Ḥazzan").
  - **`Conditional`**: blocks shown only when a **rule** holds, and optionally only for one **custom**. Examples: the "T - Between Rosh Ashana and Yom Kippur" box, the Aneinu box, and the summer and winter Barekhenu (two conditionals with complementary rules).
- **Inline runs** within a paragraph:
  - text, plain or bold;
  - a note reference;
  - a **custom variant**, with one wording for each custom (`{ R - … }`, `[ T - … ]`), from a single word up to a whole sentence;
  - a **congregational response** (D25), such as "(לִבְרָכָה)": Hebrew the congregation says during the Ḥazzan's repetition, shown in parentheses as printed, in a quieter style, and announced as a response to screen readers;
  - a **link** to another place in the book, from a page reference;
  - a **wording choice** (D24): the book's printed wording and an alternative, from a "Some say" footnote (`ALT_WORDING`) or an inline "(נ״א …)", of which the reader shows only the one the user chose.
- **Selections:** a question a prayer asks before it is shown, such as Me'en Shalosh's "What did you eat?", with its options (grains, wine, fruit). A condition may name one option, and holds when the reader has chosen it. Every option is chosen until the reader chooses otherwise, so the text is complete by default. A prayer declares its selections, and a condition may name only one of their options.
- **Asides:** a short instruction inside a paragraph, such as the zimmun's "If ten or more, add אֱלֹהֵֽינוּ", is an aside run. It stays within the paragraph, so the words on either side read as one line.
- **Frames:** a passage the book prints in a frame, such as Modim D'Rabbanan, is a framed block holding its blocks, with the small title printed inside the frame. The title belongs to the passage, so it is not a heading and does not appear in the table of contents.
- **Series:** a list whose items each depend on a condition, such as the foods Me'en Shalosh names, is a series run. It shows the items whose conditions hold, joined by a separator (", "), so the sentence reads straight through whichever foods were eaten. Each item has the words it is said with first and the words it is said with after another (with "and"), since the list can start at any item.
- **`Note`**: a footnote with its anchor and its **kind**:
  - `SOURCE` ("Exodus 30, 34-36");
  - `ACTION` (a physical instruction, such as "At each קָדוֹשׁ raise the heels slightly");
  - `WHEN` (when something applies, such as the summer and winter date ranges);
  - `ALT_WORDING` ("Some say …"). Every `ALT_WORDING` note becomes a wording choice (D24). The words it replaces are recorded in a reviewed side file, since the footnote does not say, and the converter checks that they follow the anchor exactly.

  The RTF does not mark the kind. The converter proposes one by simple rules and records it in the footnote-kind table, which the maintainer reviews. An unreviewed footnote fails the build. A `WHEN` note attached to a conditional whose rule the app evaluates is not shown, since the app has already chosen for the user (D19).

The roadmap's sketch (`Prayer`/`PrayerSection`/`PrayerBlock`) is the starting point. The differences are inline runs instead of plain strings, units with ids, notes by kind, and customs as inline variants and conditional tags.

### 6.3 Rules, customs and the day

- **Customs:** a setting with Rhodesli and Turkish. The default is the book's own base custom (open item O1). The converter reads three things:
  - `{ R - … }` and `[ T - … ]` inline, and the bare forms `{ … }` (Rhodesli) and `[ … ]` (Turkish). A marker for one custom only means the other custom says nothing there. Every bare bracket or brace is listed in the conversion report, so the maintainer can catch one the book uses for something else;
  - a box label starting "R - " or "T - " as a custom tag. A Rhodesli-only box behaves exactly like a Turkish-only one: on a day its rule fails it shows nothing, and for the other custom it shows nothing;
  - the rest of the label as the date rule.

  A box with no prefix applies to everyone (D7). "נ״א" is not a custom: it is a wording choice open to everyone (D7, D24).
- **Rules** are named predicates in `:PrayerEngine`, for example:
  - `TACHANUN_SAID`;
  - `PUBLIC_FAST`;
  - `ROSH_CHODESH`;
  - `HANUKKAH`, `PURIM`;
  - `TEN_DAYS_OF_REPENTANCE`;
  - `BAREKHENU_SUMMER`;
  - `MORID_HATAL`;
  - `EREV_SHABBAT`.

  Each is evaluated on a **`LiturgicalDay`**: the Hebrew date and which service. The **label table** maps each exact English label to a rule (and a role where the label names one, such as "the Ḥazzan … at the repetition" versus "an individual says"). An unknown label fails the build.
- **Conditional instructions:** a rubric that begins with a day condition, such as "On Fast Days, Birkat Ko'anim (page 447) …", is itself conditional. The label table covers these openings too, so the rubric is shown only on the days it names (D20). A statement about one kind of day is shown only on that kind of day, even when it does not begin with the condition: the closing greeting of Mincha is shown on every day but Erev Shabbat, and the line saying it is withheld on Erev Shabbat only on Erev Shabbat (D26).
- **What the app already decides is not repeated (D26):** the reader does not show text whose only job the rules already do.
  - A box or column label that only names its passage's condition ("(winter)", "In summer", "On Hanukkah", "Between Rosh Ashana and Yom Kippur") is not shown, nor is a rubric that says only "On Erev Shabbat, say the following". A label's footnote opens its passage instead. A label that says who says the passage (the two Aneinu boxes) is kept.
  - A rubric that names a day and only sends the reader elsewhere ("If there are no Tahanunim, go to page 138", "continue on next page", "On Erev Shabbat, skip to …", "Between Rosh Ashana and Yom Kippur, continue with …") is not shown, with its page references.
- **Rule logic follows the community's rules already in the code, not KosherJava's `TefilaRules`** (D15). The source is `ZehutYosef/…/tefilla/DoWeSay.java` (Tachanun, Barekhenu, Morid HaTal, the Ten Days, Rosh Chodesh, Hanukkah, Purim, fast days, Erev Shabbat) and the `:ZmanLib` calendar details it calls (`Details.sayTachanun()`, `isTaanit()` and so on). Its Tachanun rule implements page 43 of the book. The rules move into `:PrayerEngine` with the same behavior. Every date in `UT_DoWeSay` and `UT_DoWeSayTachanun` is carried over as a parity test, and tests are added for the rules and edge cases they do not cover, including `DoWeSay` handles (Mincha on the day before Erev Rosh Hashana and Erev Yom Kippur, the first day of Pesach, Shemini Atzeret, Barekhenu's Dec 4/5). `DoWeSay` stays as it is for `barMitzvah` until the cut-over. KosherJava's `TefilaRules` is not used: its defaults follow other communities.
- **Israel and elsewhere (D16):** following these customs, Israel and elsewhere differ for the second day of Yom Tov, which arrives with the festivals, not in this slice. **Still open (O7):** the maintainer is checking whether Barekhenu starts on a different date in Israel. If it does not, the slice has no Israel setting. If it does, the slice adds one: derived from the location, with a manual setting when location is off. It is small either way, and `LiturgicalDay` is designed to take it.
- **The day (D10, D17):** the app works out the Hebrew date from the time and the user's location. Approximate location is enough (D11).
  - **Arvit** belongs to the next Hebrew date from sunset.
  - **Mincha** keeps the day's date until nightfall (tzeit, as `:ZmanLib`'s `TzaitHacochavim` computes it), so Mincha said just after sunset on a Friday or at the end of a fast day still gets the day's passages.
  - **A prayer said at any time of day**, such as Birkat Hamazon or Me'en Shalosh, names no service. It also takes the next Hebrew date from sunset, and a chosen date gives that date itself. When a meal began before sunset and the blessing is said after it, the earlier day's additions still apply; the reader then picks the earlier date (the maintainer's choice, December 2026). Its conditions use no rule that depends on the service (Tachanun, Barekhenu, Morid HaTal).
  - Without the location permission, the day changes at a fixed evening hour (open item O5).
  - The reader's header always shows the Hebrew date it is using, in Hebrew letters with the year in digits after it, for example "י׳ טבת תשפ״ז (5787)" (the maintainer's choice, December 2026).
  - **Choosing another date** works as it does today: tapping the date in the header opens a Gregorian date picker (D21). The chosen civil date and the service give the Hebrew date by the rules above; for example, Arvit on a chosen Tuesday uses Wednesday's Hebrew date. A Hebrew-calendar picker is a later enhancement (Section 12).
- **Passages that do not apply are not shown at all (D19).** A conditional block, inline variant or conditional rubric whose rule is false for the day, or whose custom is not the user's, is left out entirely, with no placeholder line. The safeguards against a wrong day are the date in the header and the date picker.
- **Page references:** the export carries no printed page numbers, so the converter cannot tell where "page 138" is by itself.
  - **The page map (author's call):** a committed side file that maps printed pages of the 507-page Hebrew edition to section or unit ids. It is filled in from that edition's PDF (`~/Documents/Siddur`) as each prayer is converted, and checked by hand. "Next page" and "top of next page" resolve by position within the same export.
  - "Skip to …", "go to page N" and "continue with/on …" instructions whose effect the rules already apply are not shown (D26).
  - Other references ("See page 481") become links when the page map points to converted content.
  - **Pending links (D22):** a reference whose target is not converted yet is recorded in a committed **pending-links list**, with the reference, its printed page and where it occurs. Until then the reader shows the text without the page number. Because every run converts the whole book (6.1), the run that converts the target resolves the reference into a link, removes it from the list and names it in the report. A reference still pending is not a build failure. A failure is only for a page the map places inside a converted prayer, which the converter then cannot resolve (6.1).
  - **Birkat Kohanim on fast days** ("page 447"): its rubric is conditional on fast days (above), so it does not appear on other days. Its reference is a pending link until the prayer that holds Birkat Kohanim is converted.

### 6.4 The reader

- **Look:**
  - modern and quiet, light and dark themes following the phone, with a sepia theme optional;
  - the book's structure shown: bold opening words, centred headings, space between passages;
  - the Hebrew date in the top bar.
- **Text size:** adjustable; the default matches today's app at about 9 to 10 words a line (D6). Keep-screen-on while reading (proposed).
- **Hebrew font:** the reader offers the four bundled fonts (Taamey Frank CLM, Taamey David CLM, Taamey Ashkenaz and Shlomo) in its settings. Taamey Frank CLM is the default, because it renders nikud and cantillation well. Each font has its own size factor, so that all four look about equally large at the same text size; Shlomo's letters are larger than the Taamey faces' and its factor is below 1.
- **Instructions and footnotes (D3):**
  - Rubrics are small, muted English.
  - **Default B:** a note is a small marker in the text, and tapping it opens a bottom sheet with the note (mockup: `.superpowers/brainstorm/170717-1796181603/content/footnotes.html`, option B; local and not committed).
  - **Setting A:** notes of kind `ACTION` appear inline as a quiet line at their place. The other kinds stay as markers.
- **Selections:** a prayer with selections asks them above its text, each option a stock Material filter chip, any combination allowed; the passages for options not chosen are not shown. The reader keeps each prayer's choice while it is open, and starts again from every option.
- **Frames:** a framed passage is shown in an outlined card, its title centered and bold inside it.
- **Asides:** an aside is shown in the muted color, in italics and in parentheses, as instructions are, without breaking its line.
- **Table of contents:** a drawer listing the section tree, so the user can jump straight to any section, including headings inside a prayer (for example Ashre, the Amidah, Kedusha). With only Mincha it is short; its structure does not change as the siddur grows (D12).
- **Bookmarks (D5, D27):**
  - the user bookmarks a heading (for example Ashre) with the toggle beside it, and jumps to it from the drawer's Bookmarks view (`reader-chrome-design.md`);
  - bookmarks are stored on the phone, by permanent id, and included in Android's backup (proposed; no account and no sync);
  - a bookmark whose heading has disappeared from a later export falls back to the nearest section that still exists, and says so.
- **Settings,** in three tabs (the maintainer's choice, December 2026). The screen opens on **Appearance**: theme as four swatches, font as cards that each show a line of Hebrew and a line of English in that font, text size, and note style. A short sample of text drawn the way the reader draws it is pinned to the bottom of that tab, so each change can be seen as it is made. **Prayer** holds the custom, the wordings and location use; **Screen** holds keeping the screen on and focus mode. The settings are:
  - custom;
  - wording (D24): one entry per wording choice in the converted text, named by its prayer and blessing, showing each wording in Hebrew. The default is the printed wording. The choice's marker in the text opens the same choice in a bottom sheet, so it can be changed where it is read. A choice that later disappears from the text is ignored;
  - note style (A/B);
  - theme;
  - text size;
  - location use (off means the fixed evening hour and the manual date);
  - focus mode, off by default (the maintainer's choice, December 2026): while the reader is on screen it hides the status and navigation bars and turns on Do Not Disturb, priority only, so the phone's own exceptions still come through. Leaving the reader turns Do Not Disturb off. It needs the user to grant Do Not Disturb access, which the app explains before opening the system page; without it only the bars hide. From Android 10 it is an automatic rule named after the app, visible in the phone's Do Not Disturb settings. Before Android 10 the phone's own setting is changed and the one found is put back. A Do Not Disturb left on by a process Android stopped is turned off the next time the reader is shown.
- **Accessibility:** screen-reader navigation by section and heading; text size follows the system font scale as well as the app's setting.

### 6.5 Permanent ids

Every section, heading, unit and note gets an id that **survives a corrected re-export**, because bookmarks, and later the translation, refer to it.
- The converter assigns ids the first time it sees a unit, and records them in the committed id map, keyed by a fingerprint of the unit's text and its position.
- On a later export, a unit that matches keeps its id. A new unit gets a new id. A removed or changed unit is listed in the report. A small spelling correction must not change an id; the matching tolerates it.
- Ids are readable, for example `mincha.ashre.3`.

### 6.6 Location (D11)

A new Android library module (proposed name `:ZmanAndroid`). It contains the device-location part of `FusedLocationSource`, untangled from `ZmanimPrefs` and `PlaceResolution` and parameterized by what each app needs: Zmanim asks for high accuracy, the siddur for approximate. `:Zmanim` is changed to use the moved code. That move is its own PR, with no behavior change, proven by the existing `UT_FusedLocationSource` tests and the emulator jobs. The siddur then asks for `ACCESS_COARSE_LOCATION` only.

## 7. The English translation (designed for now, built later)

The maintainer will provide the siddur's English. In the book, it is on the facing page, paragraph by paragraph, which is not exact enough (D8).

- **Layouts, chosen in settings:**
  1. stacked, with the English under each Hebrew unit, full width;
  2. two columns phrase by phrase on an upright phone, one row per phrase (mockup: `.superpowers/brainstorm/170717-1796181603/content/phrase-columns.html`);
  4. side by side, used when the screen is wide enough (a phone turned sideways, or a tablet).
- **Matching:**
  - Two levels: units (for layouts 1 and 4) and phrases inside units (for layout 2).
  - Both live in a committed matching file, separate from the RTF, so a re-export does not lose it.
  - A unit's phrases must add up to exactly that unit, in both languages.
- **Who does what:**
  - The author drafts the split, and proposes small rewordings where the English cannot follow the Hebrew order. Where it still cannot, phrases merge into one row.
  - The maintainer approves each pair and each rewording on a review page.
  - Once approved, the app's English is the matching file, not the book.
- **The converter's guards:**
  - it fails if a Hebrew unit lacks its English;
  - it stores the Hebrew each pair was approved against, and flags the pair for review when that Hebrew changes.
- **Effect on this slice:** only the unit ids (6.5), and a model that can carry a translation per unit and per phrase without a format change.

## 8. Constraints

- **Saved data:** none exists for the `sidur` flavor (it is unpublished). The new bookmark and settings stores are versioned from the start. The `barMitzvah` app's data is untouched.
- **R8:** `kotlinx.serialization` model classes and anything reached by name go in `ZehutYosef/r8-kept-names.txt` with their rules. `checkR8KeptNames` and the minified emulator job stay green.
- **Quality gates:** ktfmt, detekt with no baseline, `checkNewApi`, and Roborazzi screenshots for the new screens. The `barMitzvah` goldens must not change.
- **One purpose per PR (`AGENTS.md`):** the location move, the converter, the model, the rules, and each part of the reader are separate PRs.
- **minSdk 24:** Compose and the fonts must render nikud and cantillation correctly on API 24. The emulator job runs API 24.
- **Tests:**
  - the converter's tests, in the private repository and its CI, against the real exports;
  - every rule against a table of dates with the book's expected answers;
  - the model's output for chosen dates (golden JSON);
  - screenshots of the reader;
  - mutation-check every new test.
- **Fixtures:** the public repository holds only invented text, the sample book (6.1), in keeping with `AGENTS.md`. The siddur's text never enters it (D14); the converter's tests use the real text in the private repository.

## 9. Decisions (made with the maintainer, 2026-11-30 to 2026-12-02)

| | Decision | Effect |
|---|---|---|
| D1 | Approach C: weekday Mincha end to end, in the new look. | Section 5; roadmap change (Section 12). |
| D2 | Sources come as RTF exported from DavkaWriter. Mincha's export was checked and is good. | Section 2.1; the converter reads RTF only. |
| D3 | Notes: option B (tap a marker, bottom sheet) by default; option A (inline) as a setting. | 6.4. |
| D4 | Footnotes are treated by kind (source, physical instruction, when-it-applies, alternative wording). | 6.2. |
| D5 | Table of contents to jump anywhere, including places like the regular start of Arvit or the prayers in a house of mourning; user bookmarks (for example on Ashre). Both must be designed for now; the slice needs only Mincha's. | 6.4, 6.5. |
| D6 | Readability first, with about today's text density (9 to 10 words a line) as the default, adjustable. | 6.4. |
| D7 | Customs: Rhodesli/Turkish switch. Differences are mostly a word, sometimes a phrase. Marked in the book as `{ R - … }`, `[ T - … ]`, bare `{ … }` (Rhodesli) and `[ … ]` (Turkish), and boxes labelled "T - …" or "R - …"; "נ״א" is an alternative reading open to both, and becomes a wording choice (D24). | 6.2, 6.3. |
| D8 | English opposite the Hebrew, matched at phrase level; layouts 1, 2 and 4; the maintainer will provide the English and accepts rewording it for the app. | Section 7; not in the slice. |
| D9 | The new reader goes in the `sidur` app only. `barMitzvah` is cut over once the pieces it needs (Mincha, Arvit, Birkat Hamazon, Me'en Shalosh) are built. Done; see `barmitzvah-cutover-design.md`. | Scope; Section 12. |
| D10 | Use location, so the Hebrew date follows the user's sunset and nightfall. | 6.3. |
| D11 | Share the location code as a library; do not ask the Zmanim app by `Intent`; no duplicated code. | 6.6. |
| D12 | Add sections as they are built; no placeholders. | 6.4. |
| D13 | The user's own notes are set aside for now. | Non-goals. |
| D14 | The siddur's text is private. It lives in `github.com/jgindin/zehut-yosef`, never in the public repository. | 6.1 (private checkout, sample book, release guard), 8. |
| D15 | Tachanun and the other day rules follow `DoWeSay.java` and the `:ZmanLib` calendar it uses (its Tachanun rule is page 43). | 6.3; KosherJava's `TefilaRules` is not used. |
| D16 | Following the Rhodesli and Turkish customs, Israel and elsewhere differ only for the second day of Yom Tov. | 6.3; no Israel setting in the slice. |
| D17 | Mincha keeps the day's date until nightfall; Arvit takes the next date from sunset. | 6.3. |
| D18 | The converter lives in the private repository with the text (author's recommendation; the maintainer had no strong preference). | 6.1. |
| D19 | Passages that do not apply today are not shown at all. | 6.3; replaces the proposed collapsed lines. |
| D20 | An instruction that names a day (for example "On Fast Days, Birkat Ko'anim …") appears only on that day. | 6.3. |
| D21 | Choosing another date: tap the date in the header for a Gregorian date picker, as today. A Hebrew-calendar picker comes later. | 6.3, Section 12. |
| D22 | References to content not yet converted are recorded, and become links once that content is converted. | 6.3. |
| D23 | A footnote that says when a passage, or one of two alternative passages, is said (Morid HaTal and Mashiv HaRuach) makes that passage conditional on the day: only the one that applies is shown, and the footnote with it. | 6.2, 6.3. |
| D24 | A footnote offering another wording ("Some say …", the fourth blessing of the Amidah), and an inline "(נ״א …)", become personal preferences. Only the chosen wording is shown; the default is the printed one. | 6.2, 6.4. |
| D25 | "(לִבְרָכָה)" in the second blessing is the congregation's response during the repetition, shown as printed and marked as a response. | 6.2. |
| D26 | Text whose only job the app already does is not shown: labels that only name a passage's condition, and instructions that only say where to go on a day the rules decide. A statement about one kind of day is shown only on that kind of day (December 2026). | 6.3. |
| D27 | Bookmarks are on headings, saved and removed by a toggle beside each heading; a long press on a paragraph does not save one. The drawer's Bookmarks view lists them (`reader-chrome-design.md`, December 2026). | 6.4, 6.5. |
| D28 | The drawer opens with a Today section: Shacharit, Mincha and Arvit as the shown day calls for them, in whichever book holds each. Each prayer keeps its place, and Back returns to the place before. All prayers lists the books, each with its printed table of contents (`reader-chrome-design.md`, December 2026). | 6.4, 6.5. |

## 10. Open items for the builder

These are calls a sensible builder can make, with the stated default:

| | Item | Default |
|---|---|---|
| O1 | Which custom the book's base text follows, and so the default setting | Ask the maintainer when the first `{ R` / `[ T` appears; until then, Rhodesli |
| O4 | Hebrew font | Four bundled fonts offered in the settings; Taamey Frank CLM is the default; a size factor per font evens out their sizes |
| O5 | The fixed evening hour without location | 19:00 local, with the date picker |
| O7 | Whether Barekhenu starts on a different date in Israel (the maintainer is checking) | Assume not; if it does, add the Israel setting described in 6.3 |
| O6 | Judeo-Spanish and other non-Hebrew, non-English text | Shown as written, left-to-right |

## 11. Size of the slice

| Part | Estimate |
|---|---|
| Shared location library, Zmanim moved to it | 1 week |
| Converter (RTF reading, normalization, labels, notes, ids, page map, report) against Mincha; the private-text wiring and the invented sample book | 2.5 weeks |
| `:PrayerEngine` model, and the `DoWeSay` rules moved into it with tests by date | 1.5 weeks |
| Reader: text, notes (A/B), date header and date picker | 2 weeks |
| Table of contents, bookmarks, settings, themes | 1.5 weeks |
| Polish, accessibility, the screenshot and emulator tests | 1 week |
| **Total** | **7 to 10 weeks** |

## 12. Roadmap changes

The roadmap's Phase 3 (engine) and Phase 4b (Compose reader) merge into this phase for the `sidur` app.

- **3.1:** done by Sections 6.1 and 6.5.
- **3.2:** done by 6.2.
- **3.3:** done by 6.3, with the customs as marked in the book.
- **3.4:** done by 6.3, Mincha's rules first.
- **3.5:** the following milestones.
- **From 4b, now here:** 4b.2 notes, 4b.3 reading customizations, 4b.4 table of contents, and 4b.6 accessibility.
- **Still in 4b:** the Kotlin conversion of the `barMitzvah` Java screens, which disappear at the cut-over instead.
- **Not done:** 4b.5, a custom toggle in the toolbar. It is a setting, because users rarely switch.
- **Milestones after the slice:**
  1. Arvit, Birkat Hamazon and Me'en Shalosh (done);
  2. `barMitzvah` cut over to the new reader (done; see `barmitzvah-cutover-design.md`);
  3. Shacharit;
  4. Hamesh Taaniyot and Selichot;
  5. the English translation;
  6. a Hebrew-calendar date picker (D21);
  7. printable output from the converter, such as PDF (HTML and EPUB come nearly for free). To decide first: what it is for, whether the whole service with every day's additions marked or one day and one custom. The converter would write HTML in the reader's fonts and make the PDF from it with a renderer that shapes pointed Hebrew correctly;
  8. Shabbat and festivals, last: the app is not used on Shabbat or festivals, so these are only for reviewing and preparing the prayers ahead of time.

The roadmap is edited in its own PR when this design is approved.

## 13. Risks

| Risk | Mitigation |
|---|---|
| Other exports use formatting Mincha does not (for example tables or images) | The converter fails on anything unknown; each new export is checked by hand before its prayer is planned |
| A rule disagrees with the book | Rules are tested against the book's own statements; differences are raised with the maintainer, not settled in code |
| Permanent ids churn on re-export | The fingerprint matching is tested with invented fixtures edited the way real corrections are (spelling fixes, inserted and removed units); the report lists every id change on a real re-export |
| The invented sample book ships, or the real text leaks into the public repository | A `sidur` release build fails without `zehutyosef.textDir`; the build reads the private text from outside the repository and never copies it into a tracked path |
| Nikud and cantillation render badly on some phones | Bundled fonts; screenshots on API 24 and 36 |
| Scope creep into the full siddur or the translation before the slice ships | The slice ends at weekday Mincha; the next milestone is planned separately |
| The location move changes Zmanim's behavior | Its own PR, with the existing tests and the emulator jobs unchanged |
