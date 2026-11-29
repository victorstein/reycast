# Desktop dashboard

## Why

The ReyCast desktop (see `2026-11-29-omarchy-desktop-design.md`) is now Japan Alley under a
Catppuccin top bar, and it looks empty. Community Omarchy setups fill the desktop with widgets. The
user picked the fullest of them (cyelis1224/omarchy-desktop-widgets) as the reference, and layout "A ·
Centre stage" from the mockups, as the arrangement.

## Goals

The desktop shows, over the wallpaper and under the existing bar:

- **Centre:** a time-of-day greeting, a big `HH:mm` clock and the full date.
- **Left column:** a System card (battery, memory, storage, network speed) and an About card
  (fastfetch-style).
- **Right column:** a Weather card for the user's city and a month Calendar.
- **Bottom centre:** a Now playing card and a Focus (Pomodoro) card.

Everything is in the Catppuccin theme ReyCast already uses (`ReyCastColors`, `ReyCastFont`).

## Non-goals

- A to-do or notes card. The user deselected it.
- Calendar events. The grid only.
- Editing, moving or hiding widgets from the tablet. The layout is fixed in code.
- CPU usage. Android doesn't expose it to apps.
- Location-based weather.
- Widgets from other apps (AppWidget hosting).

## Anti-goals

- Anything that slows the launcher's summon, or makes the desktop slow to appear after Home.
- Background work while the desktop isn't visible, except the focus timer, which must still end on
  time.
- A dashboard that blocks app windows: windows still open over it, as today.

## Approaches

- **A. Native Android views in `DesktopActivity`**, with pure logic in `core/` under unit tests.
  *Picked.* It matches the bar and the codebase, starts instantly, and hint mode can click every
  button.
- **B. A WebView rendering the HTML mockup**, with a JS bridge for data. Dropped: it adds a browser
  engine to the home screen and puts logic in untested JavaScript. It only pays off if the look keeps
  changing.
- **C. Hosting existing AppWidgets** (Spotify, Samsung Weather). Dropped: they can't be themed, which
  defeats the purpose.

## Design

### Look (from the approved mockup, layout A)

Positions are fractions of the desktop's content area (2960×1848 px on the device), so they scale on
any landscape display.

**Portrait or narrow screens:** `DesktopActivity` is also the tablet's home outside DeX. When the
content area is taller than it is wide, only the centre greeting, clock and date are shown. The side
columns and bottom cards are hidden, because they'd crowd at the fixed text sizes. *(My call: DeX on
this tablet is always landscape, and a second arrangement has no mockup.)*

| Card | Position |
|---|---|
| Greeting + clock + date | horizontally centred, top at 9% |
| System | left 1.5%, top 6%, width 22% |
| About | left 1.5%, top 41%, width 22% |
| Weather | right 1.5%, top 6%, width 20% |
| Calendar | right 1.5%, top 24%, width 20% |
| Now playing | bottom 9%, left 30%, width 24% |
| Focus | bottom 9%, left 56%, width 14% |

- **Cards:** fill base `#1e1e2e` at about 86% opacity, a 1 dp border in surface0 (`#313244`), square
  corners, about 14 dp padding.
- **Card labels:** overlay0 (`#6c7086`), small (about 11 sp), uppercase, letter-spaced.
- **Body text:** text colour, 13 to 14 sp, JetBrainsMono Nerd Font.
- **Clock:** about 8% of the screen width in height. The greeting and date are about 1.3 to 1.4% of
  the width. All three carry a soft dark shadow so they read on a bright wallpaper. There is no card
  behind them.
- **Accents:**
  - Battery bar: green (`#a6e3a1`).
  - Memory bar: blue.
  - Storage bar: mauve.
  - Today in the calendar: a blue fill with base-coloured text.
  - Focus ring: red (`#f38ba8`).
  - Weather glyph: peach (`#fab387`).

  Add green, red and peach to `ReyCastColors` (and `colors.xml` only if XML needs them).

### Greeting and clock

- **Greeting** from the hour:
  - 05–11: "Good morning"
  - 12–17: "Good afternoon"
  - 18–21: "Good evening"
  - 22–04: "Good night"

  No name. *(The hour boundaries are my call.)*
- **Clock:** `HH:mm`. **Date:** `EEEE, MMMM d, yyyy` (e.g. "Sunday, November 29, 2026"), in the device
  locale. Both update on the bar's existing tick, time and time-zone receivers.

### System card

- **Battery:** percent, with ⚡ while charging, and a bar. Reuse `DeviceStatus`'s battery reading.
- **Memory:** used / total from `ActivityManager.MemoryInfo` (`totalMem - availMem`), shown in GB
  with one decimal. Bar.
- **Storage:** used / total of `/data` from `StatFs(Environment.getDataDirectory())`, in GB. Bar.
- **Network:** ↓ and ↑ speed from `TrafficStats.getTotalRxBytes/TxBytes` differences, sampled every
  2 s while the desktop is started. Shown in B/s, KB/s or MB/s.

### About card

- **Left:** the `BarGlyphs.MARK` glyph, large, in blue.
- **Right:** key-value lines, with keys in blue:
  - `device`: the user's device name (`Settings.Global.DEVICE_NAME`, falling back to `Build.MODEL`).
  - `android`: `Build.VERSION.RELEASE`.
  - `uptime`: `SystemClock.elapsedRealtime()` as `3d 14h` / `5h 12m`.
  - `theme`: "Catppuccin Mocha".

  The mockup's "mode DeX" line is dropped: there is no public API for it.

### Weather card

- **Source:** Open-Meteo, no API key, for a fixed city read from the local `desktop.properties`
  (`weather.label`, `weather.latitude`, `weather.longitude`; kept out of the repo, pushed by `install.sh`):
  `https://api.open-meteo.com/v1/forecast?latitude=<lat>&longitude=<lon>&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1`.
  Only a fixed city's coordinates leave the device.
- **Shown:** the city label, the current temperature (°C, rounded), a condition word and glyph from
  the WMO `weather_code`, and "H 31° L 22°".
- **Refresh:** when the desktop starts, if the last fetch is older than 30 minutes, and every 30
  minutes while started.
- **Failure:** keep the last good reading and append "· stale" to the condition line. If there has
  never been a reading, show "—°" and "No weather yet".
- **Persistence:** the last reading lives in memory. A process restart fetches again.
- **Threading:** fetch off the main thread with `HttpURLConnection`, with a 10 s timeout.

### Calendar card

- **Label:** the month and year, e.g. "NOVEMBER 2026".
- **Grid:** 7 columns, Sunday first, with day-letter headers in overlay0. Leading and trailing days of
  the neighbouring months are dimmed (`#45475a`), and the grid is padded to whole weeks. Today has a
  blue fill.
- **Change:** it moves to the new month at midnight, on the clock tick.

### Now playing card

- **Source:** `MediaSessionManager.getActiveSessions(ComponentName)`, which requires ReyCast to declare
  a `NotificationListenerService` (`MediaListener`, no other behaviour) and have notification access.
  `install.sh` grants it with
  `adb shell cmd notification allow_listener dev.victorstein.reycast/dev.victorstein.reycast.MediaListener`.
  Listen with `addOnActiveSessionsChangedListener` and a `MediaController.Callback` on the chosen
  session.
- **Which session:** the first active session whose state is playing. Otherwise the first one that is
  paused. Otherwise none.
- **Shown:** the art (`METADATA_KEY_ALBUM_ART` / `ART` bitmap, otherwise a blue→mauve gradient
  square), title, artist (dim), and ⏮ ⏯ ⏭ as three clickable views calling `transportControls`. A
  thin mauve progress bar from position and duration, advanced every second while playing.
- **No session, or no notification access:** the card is hidden (`GONE`).

### Focus card

- **Label:** "FOCUS", with a ring (a red arc that shrinks as time passes), `mm:ss` in the middle, and
  two clickable text buttons, **start** and **reset**.
- **States:**
  - Idle: shows 25:00, start enabled.
  - Running: counts down.
  - Done: returns to Idle.
- **Start** while running is ignored. **Reset** always returns to Idle.
- **Ending:** ReyCast's existing notice banner appears ("Focus done · take a break") with its chime,
  through the accessibility service's `NoticeBanner`. If the service isn't connected, nothing shows;
  the timer still resets.
- **Ownership:** the timer belongs to a process-level object, not the activity, so it keeps running
  while the desktop is stopped or recreated. It stores only the end time (`SystemClock.elapsedRealtime`
  based) and posts one callback on the main looper at the end. Process death loses a running timer.
  *(My call: acceptable for a Pomodoro.)*
- **Sleep:** a main-looper callback doesn't advance while the device is in deep sleep, so if the tablet
  sleeps mid-timer the banner appears late, right after it wakes. On every desktop start and every
  screen-on, the timer checks its end time against `elapsedRealtime` and finishes at once if it has
  passed. No `AlarmManager` and no exact-alarm permission. *(My call: the user works with the screen
  on, and a new permission isn't worth it for a break reminder.)*
- **Banner tap:** `NoticeBanner.show` gets an optional tap action. It defaults to today's "open
  Termux", so link-server notices behave exactly as before, and the focus notice passes "just
  dismiss". The service exposes a way for the process-level timer to show a notice, which is a no-op
  when the service isn't connected. *(My call.)*

### Keyboard

Nothing new. Hint mode labels every clickable view (the transport buttons, start, reset) across
visible windows, as it does today.

### Lifecycle and refresh

- Every update starts in `DesktopActivity.onStart` and stops in `onStop`, as the bar's do.
- System stats refresh every 2 s. Uptime and calendar refresh on the clock tick. Weather refreshes as
  above. Media changes are pushed by callbacks, plus the 1 s progress tick while playing.
- The focus timer is the only thing that runs while stopped.

### Code layout

- **`core/`**, plain Kotlin with unit tests:
  - the greeting for an hour;
  - the month grid (cells, with in-month and today flags);
  - the focus timer state machine (start, reset, remaining time, done at time *t*);
  - byte, speed and uptime formatting;
  - WMO weather code to condition word and glyph.

  JSON parsing stays in the Android layer (`org.json`), because `org.json` doesn't work in JVM unit
  tests.
- **`android/`:** system stats, the media session watcher, the weather fetcher, `MediaListener`.
- **`DesktopActivity` / a `DesktopDashboard` view:** layout and binding.

## Constraints

- Android 16, Galaxy Tab S8 Ultra, DeX, One UI 8. No root. No new Gradle dependencies.
- The existing permissions, plus notification access through the adb grant. `INTERNET` is already
  declared.
- Must not change the existing launcher, hint, scroll, notice or bar behaviour.

## Left to the builder

- The exact view structure of each card, and the glyphs for weather conditions.
- How the ring is drawn (a custom `Drawable` or `View`).
- Exact text sizes within the ranges above.
- Whether the dashboard is one custom view or one per card.

## Revised after use (2026-11-29)

- **Now playing stays visible** with no media session. It shows the last track seen (kept for the
  process's lifetime) or "Nothing playing". Without a session, the controls send media-key presses
  (`AudioManager.dispatchMediaKeyEvent`), which Android routes to the app that played last, as a
  headset button would.
