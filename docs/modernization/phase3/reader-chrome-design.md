# The reader's top bar, drawer and bookmarks (design)

A short design, agreed with the maintainer on 2026-12-12, for the controls around the text in the
`sidur` reader. Decision D27 in `phase-3-design.md` records the change to bookmarks. The Today
section and the way back to a place ("Today, and getting back") were agreed on 2026-12-25, and
D28 records them.

## Why

On the phone, the controls around the text get in the way of reading and of finding a place:

- the top bar's buttons are text characters (☰ ☆ ⚙), not icons, and the bar has the page's color,
  so it does not stand apart from the text;
- the star saves a bookmark for whatever paragraph is at the top of the screen, and a long press on
  a paragraph saves one too. Neither says what is being saved: a message after the fact is the only
  clue;
- the drawer shows the book's top section ("Weekday") as a floating label with the prayer indented
  under it, then "In this prayer" as another top-level group, although the prayer is the one shown.
  The rows are loose, the bookmarks looser, and a list of bookmarks under everything else does not
  scale;
- the date has its own row above the text, with a box around it and a "Today" button that looks out
  of place.

The bookmarks are there to get quickly to a place you go to often.

## Goals

- Material icons for every control.
- A top bar in a color that contrasts with the page, in every theme: menu button, the prayer's
  title, and the date at the far end.
- Bookmarks you save by a toggle on a heading, which shows whether that heading is saved.
- A drawer whose first view gets you around the shown prayer, with one tap to the bookmarks and to
  the whole book, and the settings pinned at the bottom.

Non-goals: a Hebrew-calendar date picker (D21 keeps the Gregorian one); syncing bookmarks; changing
the settings screen itself.

## The design

**Top bar.** Its own color in each theme (a little darker than the page in the light and sepia
themes, a little lighter in the dark one). From the start of the row: the menu icon, the prayer's
title, and the date at the end, in two lines, a little smaller than the title: the Hebrew date, and
under it what is special about the day ("Rosh Chodesh") when something is. Tapping the date opens the
calendar. While another day is shown, the date is drawn in the theme's accent color. The calendar has
a "Today" button that returns to today. There is no box around the date, no separate date row, no
star and no settings button.

**Bookmarks on headings.** Every heading in the text has a bookmark icon on its right: a faint
outline when the heading is not saved, filled when it is. Tapping it saves or removes the bookmark; the icon
itself is the confirmation, so no message appears. A long press on a paragraph does nothing. A
bookmark is a heading: its label is the heading's text, and it is found again by the heading's
permanent id, falling back to the nearest section as before.

**Drawer.** Three views, which slide in from the side; ‹ or Back returns to the one before, and
closing the drawer returns it to the first.

- First view: the Today section (below), a "Bookmarks" row with how many there are, an "All
  prayers" row, then the shown prayer's name as a small caption and its headings, in compact rows.
- Bookmarks: each row is the heading and, under it in small text, the prayer it is in. Tapping a row
  goes there; tapping the filled icon at its end removes it. With none, the view says to tap the
  bookmark icon by a heading.
- All prayers: the books (the siddur, then the books for the fast days, the festivals and Yom
  Kippur, as each is converted). A book opens its own table of contents, in the printed order and
  with the printed titles, one level per view; a section with children opens the next level. One
  that is a whole prayer opens it and goes back to the first view, which lists its headings; one
  that is a place in a prayer goes there and closes the drawer.
- A "Settings" row with its icon is pinned to the bottom of every view.

## Today, and getting back

With more than one book, the reader opens on the prayer the day calls for: on a fast day that is
the fast-day book's service, not the weekday one. Looking at something else for a minute must not
lose that place.

- **The Today section** heads the drawer's first view: Shacharit, Mincha and Arvit, each resolved
  to the prayer the shown day calls for, in whichever book holds it. The one for the time of day is
  marked. Arvit belongs to the evening's date from sunset (D17), so on the evening before Tisha
  B'Av it is Tisha B'Av's Arvit. While another date is shown, the section's heading is that date
  and it lists that day's prayers, with none marked. A service that is not converted yet is not
  listed (D12). The time of day is Shacharit from dawn (Alot Hashachar at 16.1°) to Mincha Gedola
  (the GR"A), Mincha from then to Bein Hashmashot (Rabbeinu Tam's, 13.5 minutes before nightfall at
  7.083°), and Arvit from then to the next dawn. Each is looked up by its opinion's name, so a
  change of the zmanim library's default does not move it. With no location, dawn is 05:00, Mincha
  Gedola noon and Bein Hashmashot 19:00, the hour the day otherwise changes at. The book's sections say which service each prayer is said at, so
  the section is found without reading every prayer.
- **Prayers said at any time of day** are listed in the Today section after the services, by the
  book section that gathers them, such as "Blessings on Food" for Birkat Ammazon and Me'en Shalosh
  (any section whose children each open a whole prayer at no service). Choosing it lists its
  prayers below the second separator, in place of the shown prayer's headings, until the drawer
  closes or a service is chosen. While one of its prayers is shown, the drawer lists the group's
  prayers there rather than that prayer's headings, which are few and short.
- **The reader opens on the prayer for the time of day**, or on the book's first prayer when that
  service is not converted. It stays on it as the time moves on; the mark in the Today section
  moves.
- **Each prayer keeps its place.** Opening a prayer from the Today section, from All prayers or
  from Back returns to where it was last read, not to its top; a bookmark or a heading goes to the
  place it names.
- **Back returns to the place before.** After going to another prayer, from All prayers or a
  bookmark, the system Back gesture returns to the prayer before it at the place it was read.
  Back from the first place the reader showed leaves the app, as it does with no history. While
  the drawer or a sheet is open, Back acts there first: a sheet closes, and the drawer goes back a
  view, then closes.

The Today section is built once weekday Arvit is converted: with one service it would list only
Mincha. Until the books for the fast days and festivals are converted, each service has one
prayer, the weekday one.

## Approaches considered

- Where bookmarks are listed: a group at the bottom of the drawer (does not scale), marks in the
  contents (finding one means scrolling the whole contents), a separate screen (one tap more and a
  screen to manage), or a view inside the drawer (chosen: one tap from the drawer, and the same
  pattern serves the book's sections).
- How to get back to the day's prayer: Back alone (it reaches only the places visited, in
  order), a "return" button in the top bar (one more control by the text), or a Today section in
  the drawer with Back as well (chosen: the drawer is where prayers are chosen, and it also serves
  someone who has not left the day's prayer yet).
- How the drawer changes views: Compose's `AnimatedContent` with a slide (chosen), or Navigation 3,
  which is for whole screens and would be heavy for panels inside one drawer.
- Icons: vector drawables of the Material icons (chosen), or the `material-icons-extended` library,
  which is no longer updated and is large.

## Left to the builder

The exact colors (each must pass the accessibility contrast checks on its background), spacing,
animation and strings. Bookmarks saved by earlier test builds (paragraph bookmarks, `bookmarks_v1`)
are not read: the `sidur` app is unpublished, so no user has any.
