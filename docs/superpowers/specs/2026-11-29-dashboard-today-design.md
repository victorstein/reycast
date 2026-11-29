# Dashboard: today's events, slightly bigger cards

Short design (a small change to `2026-11-29-desktop-dashboard-design.md`).

## Why

The user's screenshot of the dashboard looked empty: small cards and a bare lower third. The user
asked for slightly bigger cards and for their events for today.

## Decided

- **Bigger, by about 15%:**
  - Card body text goes from 13 to 15 sp, labels from 11 to 12.5 sp.
  - Widths: System and About 24%, Weather and Calendar 22%, Now playing 26%, Focus 15%.
  - The clock and the bar are unchanged.
- **A "Today" card,** on the right under the month calendar, 22% wide:
  - **Events:** up to 5 of today's events from every visible, syncing calendar on the tablet. Today
    that means one Google calendar; others appear once sync is on in the Calendar app.
  - **Order:** all-day events first, as `all day · Title`, then timed events by start, as
    `09:00  Title`. Each line has a 3 dp left edge in its calendar's colour.
  - **Past events:** events that have ended are dimmed. With more than 5 events, the ones that ended
    earliest are dropped first.
  - **Empty day:** "Nothing today".
  - **Tap:** an event opens in the calendar app (`ACTION_VIEW` on its event URI). Hint mode can click
    it like any other view.
  - **Refresh:** on the existing clock tick (every minute) and on desktop start.
  - **Permission:** `READ_CALENDAR`, granted by `install.sh` with `pm grant`. Without it, the card
    says "Calendar access needed" and nothing crashes.
- **All-day events and time zones:** an all-day event is stored at UTC midnight, so in a UTC−6 zone
  (UTC−6) tomorrow's all-day event starts at 18:00 today. All-day events count as today only when
  their UTC date is today's local date. Timed events count when they overlap today's local day.

## Approaches

- **A separate Today card** in the empty lower right. *Picked.*
- **The agenda inside the month card.** Dropped: it would make that card too tall for the column.
- **Google Calendar's own home-screen widget.** Dropped: it can't take the Catppuccin look.

## Left to the builder

- The query details: `CalendarContract.Instances` for today's local day bounds, filtered to visible
  calendars.
- The exact line layout.

## Revised after the user saw it (2026-11-29)

- **Layout:**
  - The month Calendar moved to the left column: System, then Calendar, then About.
  - The right column is Weather, then Today, 24% wide.
  - Today is pinned from 21% down to 9% from the bottom, level with Focus and Now playing, so it is
    tall whatever the number of events.
- **Events:** up to 12. Past events are no longer hidden. Once an event's end passes, it is struck
  through and dimmed. Only beyond 12 events do the earliest-ended ones make room.
- **Skipped calendars:** calendars named in `calendar.skip` lines of the local `desktop.properties`
  are left out. The user skips a team calendar of vacation and reward entries.

## Empty day (2026-11-29)

- **"Nothing today"** sits under a looping pixel-art steaming mug: 48×32, 8 frames, about 1 s.
  Catppuccin palette, with a darker mauve shade and a coffee brown added.
- **Files:** the source is `art/empty_today.aseprite`. The app uses the exported horizontal strip
  `res/drawable-nodpi/empty_today.png`.
- **Playback:** `PixelAnimation` draws it at ×8 with no smoothing, and runs only while the view is
  visible on screen.
