# Dashboard Today Card Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Slightly bigger dashboard cards, and a "Today" card listing the user's events for today.

**Architecture:** Pure agenda logic (which events count as today, their order, the limit and the past flag) lives in `core/Agenda.kt` with tests. `android/CalendarSource.kt` reads `CalendarContract.Instances`. A `TodayCard` in `DashboardCards.kt` draws the result, and the desktop refreshes it on the clock tick.

**Tech Stack:** Kotlin, framework views, JUnit 4, `java.time`, `CalendarContract`.

**Spec:** `docs/superpowers/specs/2026-11-29-dashboard-today-design.md`

## Global Constraints

- Sizes: body 15 sp, labels 12.5 sp.
- Widths: System and About 0.24, Weather and Calendar 0.22, Now playing 0.26, Focus 0.15.
- The Today card goes at right 0.015, top 0.52, width 0.22.
- At most 5 events. All-day events first, then by start. When trimming, drop the events that ended earliest first.
- Permission is `READ_CALENDAR`, granted in `install.sh`. Without it, show "Calendar access needed".
- No comments that restate code.

## Review Focus

1. **All-day leak west of UTC:** tomorrow's all-day event (UTC midnight = 18:00 local today at UTC−6) must not appear. → `AgendaTest.tomorrowsAllDayEventIsNotToday`.
2. **More than 5 events late in the day:** keep the upcoming ones and drop the earliest-ended. → `AgendaTest.trimsEarliestEndedFirst`.
3. **No permission:** the card text, and no crash. → Task 2 Step 4.
4. **The new card must not overlap Calendar or Focus** at the new sizes. → Task 2 Step 5, by view bounds.

---

### Task 1: `core/Agenda.kt`

**Interfaces:**
- `object Agenda { data class Event(val id: Long, val title: String, val beginMs: Long, val endMs: Long, val allDay: Boolean, val color: Int); data class Line(val event: Event, val time: String, val past: Boolean); fun today(events: List<Event>, now: java.time.ZonedDateTime, max: Int = 5): List<Line> }`
- `time` is "all day" or `HH:mm` of the begin in `now`'s zone.

- [ ] **Step 1: Failing tests** in `AgendaTest`. Zone `America/Chicago` (UTC−6 in November), now = 2026-11-29 14:00.
  - `tomorrowsAllDayEventIsNotToday`: an all-day event beginning `2026-11-30T00:00Z` is excluded, and one beginning `2026-11-29T00:00Z` is included as "all day".
  - `allDayFirstThenByStart`: timed events at 16:00 and 09:00 plus one all-day event give the order all-day, 09:00, 16:00.
  - `pastFlag`: the event 09:00–10:00 is past, and 13:30–15:00 is not.
  - `excludesOtherDays`: a timed event yesterday 10:00–11:00 is excluded, and one from yesterday 23:00 to today 01:00 is included.
  - `trimsEarliestEndedFirst`: 7 timed events (08, 09, 10, 11, 15, 16, 17 o'clock, each 30 min) give `max` = 5: `["10:00", "11:00", "15:00", "16:00", "17:00"]`.
- [ ] **Step 2:** `./gw testDebugUnitTest` fails because `Agenda` is unresolved.
- [ ] **Step 3: Implement.**
  - All-day events count when `LocalDate.ofInstant(begin, UTC) == now.toLocalDate()`.
  - Timed events count when `begin < endOfDay && end > startOfDay`, with the day bounds in `now`'s zone.
  - Sort, then while the count is over `max`, drop the past event with the smallest end.
- [ ] **Step 4:** green. **Step 5:** commit `feat: agenda logic for the dashboard's Today card`.

### Task 2: Bigger cards, `CalendarSource`, Today card

**Files:**
- Create: `android/CalendarSource.kt`
- Modify: `DashboardCards.kt` (sizes, `TodayCard`), `DesktopDashboard.kt`, `DesktopActivity.kt`, `AndroidManifest.xml` (`READ_CALENDAR`), `scripts/install.sh`, `README.md`

**Interfaces:**
- `class CalendarSource(context: Context) { fun today(now: ZonedDateTime): List<Agenda.Event>? }`. It returns null without the permission.
  - It queries `Instances.CONTENT_URI` with `ContentUris.appendId` for the start of yesterday through the end of tomorrow, so UTC all-day events are covered.
  - The selection is `VISIBLE = 1`, with the projection `EVENT_ID, TITLE, BEGIN, END, ALL_DAY, DISPLAY_COLOR`.
- `DesktopDashboard.showToday(lines: List<Agenda.Line>?)`. Null means "Calendar access needed".

- [ ] **Step 1: Size bump.** Change the body sizes 13→15 and 14→16, the labels 11→12.5, and the widths to the values in Global Constraints. In the calendar grid, cells go 12→14.
- [ ] **Step 2: `CalendarSource`,** then `TodayCard`:
  - Label "today".
  - Each line is a horizontal row: a 3 dp colour edge, then the time in 15 sp (blue for timed, overlay0 for "all day"), then the title (ellipsized). Past lines get `alpha = 0.45`.
  - A tap starts `Intent(ACTION_VIEW, ContentUris.withAppendedId(Events.CONTENT_URI, id))` with `FLAG_ACTIVITY_NEW_TASK`, catching `ActivityNotFoundException`.
  - With no lines: "Nothing today". With null: "Calendar access needed".
- [ ] **Step 3: Wire it up.** `DesktopActivity` refreshes the Today card on start and on the clock receiver. The manifest gets `READ_CALENDAR`. `install.sh` gets `pm grant dev.victorstein.reycast android.permission.READ_CALENDAR`. The README gets a line in the dashboard list and in the install list.
- [ ] **Step 4: Device checks.**
  1. Install with `scripts/install.sh`. The Today card lists today's events, matching `content query` on the instances for today.
  2. `pm revoke … READ_CALENDAR`, then recreate the activity: "Calendar access needed" and no crash. Re-grant.
- [ ] **Step 5: Bounds.** Check the view bounds with `dumpsys activity …DesktopActivity`: the Today card starts below the Calendar card's bottom, and its left edge is right of Focus's right edge.
- [ ] **Step 6:** `./gw testDebugUnitTest`, then commit `feat: dashboard Today card and slightly bigger cards`.
