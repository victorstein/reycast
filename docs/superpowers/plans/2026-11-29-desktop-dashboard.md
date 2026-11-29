# Desktop Dashboard Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fill the ReyCast desktop with the approved "Centre stage" dashboard: greeting, clock and date, System, About, Weather, Calendar, Now playing and Focus.

**Architecture:** A `DesktopDashboard` view (a `FrameLayout` of cards placed by screen fractions) sits under the existing `DesktopBar` in `DesktopActivity`. Pure logic (greeting, month grid, focus timer, formatting, weather codes) lives in `core/` with JUnit tests. Android data sources live in `android/`: system stats, weather fetch, media sessions. The focus timer is a process-level object, so it outlives the activity.

**Tech Stack:** Kotlin, Android framework views (no AndroidX), JUnit 4, `java.time`, `org.json`, `HttpURLConnection`, `MediaSessionManager`.

**Spec:** `docs/superpowers/specs/2026-11-29-desktop-dashboard-design.md`

## Global Constraints

- minSdk/targetSdk 36. No new Gradle dependencies. No new runtime permissions. Notification access is granted by adb in `install.sh`.
- Catppuccin values: base `#1e1e2e`, text `#cdd6f4`, overlay0 `#6c7086`, surface0 `#313244`, surface1 `#45475a`, blue `#89b4fa`, mauve `#cba6f7`, green `#a6e3a1`, red `#f38ba8`, peach `#fab387`. Font: `ReyCastFont`.
- **Card style:** fill base at about 86% alpha (`0xDB1E1E2E`), a 1 dp surface0 border, square corners, about 14 dp padding. Labels in overlay0, about 11 sp, uppercase, letter spacing about 0.08.
- **Card positions** (fractions of the content area):

  | Card | Position |
  |---|---|
  | Centre clock | centred, top at 9% |
  | System | left 1.5%, top 6%, width 22% |
  | About | left 1.5%, top 41%, width 22% |
  | Weather | right 1.5%, top 6%, width 20% |
  | Calendar | right 1.5%, top 24%, width 20% |
  | Now playing | bottom 9%, left 30%, width 24% |
  | Focus | bottom 9%, left 56%, width 14% |

  When height > width, only the centre group is visible.
- Every update starts in `DesktopActivity.onStart` and stops in `onStop`. Only the focus timer runs while stopped.
- Existing behaviour (launcher, hints, scroll, bar, link-server notices that open Termux on tap) must not change.
- Code style: no comments that restate code; comments only for a non-obvious why (user's CLAUDE.md).

## Review Focus

1. **Weather offline or erroring** (no network, HTTP 5xx, malformed JSON): keep the last reading with "· stale". On a first run, show "—°" / "No weather yet". No crash and no main-thread network. → Task 4 Step 5, a device check with Wi‑Fi still on, using a bad host.
2. **No media session, or notification access not granted:** the Now playing card is `GONE`, with no `SecurityException` crash. → Task 6 Step 5, a revoke check.
3. **Focus ends while the desktop is stopped or recreated:** the banner still fires once, and a stale end time resets on the next start. → Task 1 `FocusTimerTest.finishedTimerReportsDoneOnce`, plus Task 5 Step 5.
4. **Month and year edges:** December to January, months starting on Saturday (6 rows), today being the 1st or the last day. → Task 1 `MonthGridTest`.
5. **Portrait / outside DeX:** only the centre group shows, and nothing overlaps. → Task 2 Step 4, a device check with `wm size` swapped.

---

### Task 0: Commit the spec and plan

- [ ] Commit both docs on `feat/omarchy-desktop`:

```bash
git add docs/superpowers/specs/2026-11-29-desktop-dashboard-design.md docs/superpowers/plans/2026-11-29-desktop-dashboard.md
git commit -m "docs: desktop dashboard design and plan"
```

---

### Task 1: Pure logic in `core/`

**Files:**
- Create in `app/src/main/java/dev/victorstein/reycast/core/`: `Greeting.kt`, `MonthGrid.kt`, `FocusTimer.kt`, `Formats.kt`, `WeatherCodes.kt`
- Tests: `app/src/test/java/dev/victorstein/reycast/core/{GreetingTest,MonthGridTest,FocusTimerTest,FormatsTest,WeatherCodesTest}.kt`

**Interfaces (produced):**
- `object Greeting { fun forHour(hour: Int): String }`
- `object MonthGrid { data class Cell(val day: Int, val inMonth: Boolean, val today: Boolean); fun of(month: java.time.YearMonth, today: java.time.LocalDate): List<Cell> }`. Sunday first. Its size is a multiple of 7 (35 or 42).
- `class FocusTimer(val durationMs: Long = 25 * 60_000L)`, with these members:
  - `fun start(nowMs: Long)`: ignored while running.
  - `fun reset()`
  - `fun isRunning(): Boolean`
  - `fun remainingMs(nowMs: Long): Long`: `durationMs` when idle, never negative.
  - `fun fraction(nowMs: Long): Float`: remaining ÷ duration.
  - `fun finishIfDue(nowMs: Long): Boolean`: true exactly once when the end has passed, then the timer is idle.
- `object Formats`, with these functions:
  - `fun gb(bytes: Long): String`: one decimal, using 1024³.
  - `fun speed(bytesPerSecond: Long): String`: "0 B/s", "512 B/s", "180 KB/s", "2.4 MB/s", using 1024 steps, KB without decimals, MB with one decimal.
  - `fun uptime(ms: Long): String`: "3d 14h", "5h 12m", "12m".
  - `fun mmss(ms: Long): String`: rounds up to the second, so "25:00" or "00:59".
- `object WeatherCodes { data class Condition(val word: String, val glyph: String); fun of(code: Int): Condition }`

**WMO mapping** (word, then the Nerd Font codepoint):

| Codes | Word | Codepoint |
|---|---|---|
| 0 | Clear | F0599 |
| 1, 2 | Partly cloudy | F0595 |
| 3 | Overcast | F0590 |
| 45, 48 | Fog | F0591 |
| 51–57 | Drizzle | F0597 |
| 61–67, 80–82 | Rain | F0597; 65, 67 and 82 use F0596 |
| 71–77, 85, 86 | Snow | F0598 |
| 95–99 | Thunderstorm | F0593 |
| anything else | Unknown | F0590 |

- [ ] **Step 1: Write the failing tests**

```kotlin
class GreetingTest {
    @Test fun boundaries() {
        assertEquals("Good night", Greeting.forHour(4))
        assertEquals("Good morning", Greeting.forHour(5))
        assertEquals("Good morning", Greeting.forHour(11))
        assertEquals("Good afternoon", Greeting.forHour(12))
        assertEquals("Good afternoon", Greeting.forHour(17))
        assertEquals("Good evening", Greeting.forHour(18))
        assertEquals("Good evening", Greeting.forHour(21))
        assertEquals("Good night", Greeting.forHour(22))
        assertEquals("Good night", Greeting.forHour(0))
    }
}

class MonthGridTest {
    @Test fun november2026StartsSundayFiveRows() {
        val cells = MonthGrid.of(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 29))
        assertEquals(35, cells.size)
        assertEquals(MonthGrid.Cell(1, inMonth = true, today = false), cells[0])
        assertEquals(MonthGrid.Cell(29, inMonth = true, today = true), cells[28])
        assertEquals(MonthGrid.Cell(1, inMonth = false, today = false), cells[30])
        assertEquals(1, cells.count { it.today })
    }
    @Test fun saturdayStartNeedsSixRows() {
        val cells = MonthGrid.of(YearMonth.of(2026, 8), LocalDate.of(2026, 1, 1))
        assertEquals(42, cells.size)
        assertEquals(MonthGrid.Cell(26, inMonth = false, today = false), cells[0])
        assertEquals(MonthGrid.Cell(1, inMonth = true, today = false), cells[6])
        assertEquals(0, cells.count { it.today })
    }
    @Test fun decemberSpillsIntoJanuary() {
        val cells = MonthGrid.of(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 31))
        assertTrue(cells.last { it.inMonth }.today)
        assertEquals(31, cells.last { it.inMonth }.day)
        assertEquals(cells.size % 7, 0)
    }
}

class FocusTimerTest {
    @Test fun idleShowsFullDuration() {
        val t = FocusTimer(1500_000)
        assertFalse(t.isRunning())
        assertEquals(1500_000, t.remainingMs(10))
    }
    @Test fun countsDownAndNeverNegative() {
        val t = FocusTimer(1000).apply { start(0) }
        assertEquals(400, t.remainingMs(600))
        assertEquals(0, t.remainingMs(5000))
        assertEquals(0.4f, t.fraction(600), 0.001f)
    }
    @Test fun startWhileRunningIsIgnored() {
        val t = FocusTimer(1000).apply { start(0); start(500) }
        assertEquals(200, t.remainingMs(800))
    }
    @Test fun finishedTimerReportsDoneOnce() {
        val t = FocusTimer(1000).apply { start(0) }
        assertFalse(t.finishIfDue(999))
        assertTrue(t.finishIfDue(1000))
        assertFalse(t.finishIfDue(2000))
        assertFalse(t.isRunning())
    }
    @Test fun resetReturnsToIdle() {
        val t = FocusTimer(1000).apply { start(0); reset() }
        assertFalse(t.isRunning())
        assertFalse(t.finishIfDue(5000))
    }
}

class FormatsTest {
    @Test fun gb() = assertEquals("7.1", Formats.gb((7.1 * 1024 * 1024 * 1024).toLong()))
    @Test fun speed() {
        assertEquals("0 B/s", Formats.speed(0))
        assertEquals("512 B/s", Formats.speed(512))
        assertEquals("180 KB/s", Formats.speed(180 * 1024))
        assertEquals("2.4 MB/s", Formats.speed((2.4 * 1024 * 1024).toLong()))
    }
    @Test fun uptime() {
        assertEquals("12m", Formats.uptime(12 * 60_000L))
        assertEquals("5h 12m", Formats.uptime((5 * 60 + 12) * 60_000L))
        assertEquals("3d 14h", Formats.uptime(((3 * 24 + 14) * 60 + 5) * 60_000L))
    }
    @Test fun mmssRoundsUp() {
        assertEquals("25:00", Formats.mmss(1500_000))
        assertEquals("00:59", Formats.mmss(58_001))
        assertEquals("00:00", Formats.mmss(0))
    }
}

class WeatherCodesTest {
    private fun g(cp: Int) = String(Character.toChars(cp))
    @Test fun mapping() {
        assertEquals(WeatherCodes.Condition("Clear", g(0xF0599)), WeatherCodes.of(0))
        assertEquals("Partly cloudy", WeatherCodes.of(2).word)
        assertEquals("Overcast", WeatherCodes.of(3).word)
        assertEquals(g(0xF0596), WeatherCodes.of(65).glyph)
        assertEquals("Rain", WeatherCodes.of(81).word)
        assertEquals("Thunderstorm", WeatherCodes.of(99).word)
        assertEquals("Unknown", WeatherCodes.of(42).word)
    }
}
```

- [ ] **Step 2: Run them and watch them fail.** `./gw testDebugUnitTest`. Expected: compilation fails with unresolved `Greeting`, `MonthGrid`, `FocusTimer`, `Formats` and `WeatherCodes`.
- [ ] **Step 3: Implement the five objects** to the interfaces above. `MonthGrid` pads before the 1st with the previous month's trailing days (Sunday-first offset = `dayOfWeek.value % 7`) and after the last day up to a multiple of 7.
- [ ] **Step 4: Run them and watch them pass.** `./gw testDebugUnitTest`. Expected: all green, the old tests included.
- [ ] **Step 5: Commit** with `git commit -m "feat: dashboard logic (greeting, month grid, focus timer, formats, weather codes)"`.

---

### Task 2: Dashboard frame, centre clock and portrait rule

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/DesktopDashboard.kt`
- Modify: `ReyCastTheme.kt` (add `GREEN`, `RED`, `PEACH`, `SURFACE1`, `CARD_FILL = 0xDB1E1E2E.toInt()`)
- Modify: `DesktopActivity.kt`, which adds the dashboard below the bar and forwards ticks

**Interfaces (produced):**
- `class DesktopDashboard(context: Context) : FrameLayout`, with these members:
  - `fun tick()`: greeting, clock, date and the calendar's month.
  - `fun card(label: String): LinearLayout`: makes a styled card with its label, and returns the body to fill.
  - `fun place(card: View, left: Float?, top: Float?, right: Float?, bottom: Float?, width: Float)`: places a card by fractions, re-applied in `onSizeChanged`.
  - `val sideCards: MutableList<View>`: hidden when height > width.
- `DesktopActivity` holds `dashboard` and calls `dashboard.tick()` wherever it calls `bar.tickClock()`.

- [ ] **Step 1: Build the centre group.**
  - The greeting comes from `Greeting.forHour(LocalTime.now().hour)`. The clock is `HH:mm`, with a text size of 8% of the width in px. The date is `EEEE, MMMM d, yyyy` in `Locale.getDefault()`.
  - All three are text-coloured with `setShadowLayer(radius = 12dp, 0, 0, 0x99000000)`, centred, with the top at 9%.
  - Add `card()` and `place()`, and the portrait rule in `onSizeChanged`.
- [ ] **Step 2: Wire it into `DesktopActivity`.** The dashboard is `MATCH_PARENT`, added before the bar so the bar draws on top. `tick()` runs on start and on the time, tick and time-zone receivers.
- [ ] **Step 3: Build, install and take a screenshot.** Run `./gw testDebugUnitTest assembleDebug && adb install -r app/build/outputs/apk/debug/app-debug.apk`, press Home, then run `adb exec-out screencap -p`. Expected: the greeting, big clock and date centred over Japan Alley, and the bar unchanged.
- [ ] **Step 4: Portrait check.** Run `adb shell wm size 1848x2960`, take a screenshot, then `adb shell wm size reset`. Expected: only the centre group shows, with no overlap.
- [ ] **Step 5: Commit** with `git commit -m "feat: desktop dashboard frame and centre clock"`.

---

### Task 3: System and About cards

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/android/SystemStats.kt`
- Modify: `DesktopDashboard.kt`, `DesktopActivity.kt`

**Interfaces:**
- **Consumes:** `DeviceState` (from the bar's `DeviceStatus`, so the battery reading is shared), `Formats`, `BarGlyphs.MARK`.
- **Produces:**
  - `class SystemStats(context: Context) { data class Snapshot(val memUsed: Long, val memTotal: Long, val storageUsed: Long, val storageTotal: Long, val rxPerSec: Long, val txPerSec: Long, val uptimeMs: Long); fun sample(): Snapshot }`. Speed is the `TrafficStats` total difference ÷ the time since the previous `sample()`. The first sample is 0.
  - `DesktopDashboard.showDevice(state: DeviceState)` and `DesktopDashboard.showSystem(s: SystemStats.Snapshot)`.

- [ ] **Step 1: Implement `SystemStats`** (`ActivityManager.MemoryInfo`, `StatFs(Environment.getDataDirectory())`, `TrafficStats.getTotalRxBytes/TxBytes`, `SystemClock.elapsedRealtime`).
- [ ] **Step 2: System card.** Four rows: Battery `88% ⚡` (green bar), Memory `7.1 / 12.0 GB` (blue bar), Storage `311.4 / 476.9 GB` (mauve bar), and Network `↓ 2.4 MB/s ↑ 180 KB/s`. Bars are 4 dp tall on a surface0 track.
- [ ] **Step 3: About card.** The MARK glyph large in blue on the left. On the right, `device`, `android`, `uptime` and `theme` lines with blue keys. The device name is `Settings.Global.getString(cr, Settings.Global.DEVICE_NAME) ?: Build.MODEL`.
- [ ] **Step 4: Wire the refresh.** `DesktopActivity` posts a 2 s repeating sample from `onStart` and removes it in `onStop`. It also gives `DeviceStatus`'s callback to both `bar.show` and `dashboard.showDevice`.
- [ ] **Step 5: Install and take a screenshot.** Expected: both left cards are placed as in the mockup, and the numbers are plausible. The network speed changes while downloading, for example while `adb install` runs.
- [ ] **Step 6: Commit** with `git commit -m "feat: dashboard system and about cards"`.

---

### Task 4: Weather and Calendar cards

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/android/WeatherFetcher.kt`
- Modify: `DesktopDashboard.kt`, `DesktopActivity.kt`

**Interfaces:**
- **Produces:**
  - `class WeatherFetcher(executor: ExecutorService, mainHandler: Handler) { data class Reading(val tempC: Int, val code: Int, val highC: Int, val lowC: Int, val atMs: Long); var last: Reading?; fun refreshIfOlderThan(maxAgeMs: Long, onDone: (Reading?, failed: Boolean) -> Unit) }`. The URL is fixed as in the spec. The connect and read timeouts are 10 s. Parsing uses `org.json`, reading `current.temperature_2m`, `current.weather_code`, `daily.temperature_2m_max[0]` and `daily.temperature_2m_min[0]`, rounded. `last` lives in a companion object so it survives activity recreation.
  - `DesktopDashboard.showWeather(reading: Reading?, stale: Boolean)` and `DesktopDashboard.showMonth(cells: List<MonthGrid.Cell>, title: String)`.
- **Consumes:** `WeatherCodes`, `MonthGrid`.

- [ ] **Step 1: Implement `WeatherFetcher`** on a single-thread executor that the activity owns. Shut it down in `onDestroy`.
- [ ] **Step 2: Weather card.**
  - Label: the configured city name.
  - A row with the temperature on the left (24°, about 2.6% of the width) and the condition glyph in peach on the right.
  - Below, in dim text: `Partly cloudy · H 31° L 22°`, with `· stale` appended when the reading is stale.
  - When the reading is null: `—°` / `No weather yet`.
- [ ] **Step 3: Calendar card.**
  - Label: the month and year in capitals.
  - A 7-column grid with the headers `S M T W T F S` in overlay0. Days outside the month are in surface1, and today has a blue fill with base-coloured text.
  - It refreshes on `tick()` when the date changes.
- [ ] **Step 4: Wire the refresh.** `onStart` calls `refreshIfOlderThan(30 min)` and posts a 30-minute repeat, which is removed in `onStop`.
- [ ] **Step 5: Device checks.** First, take a screenshot. Expected: real weather for the configured city and the month with the 29th highlighted. Second, temporarily point the URL at `https://api.open-meteo.invalid/` and install. Expected: "—°" / "No weather yet" on a fresh process, and no crash in logcat. Restore the URL afterwards.
- [ ] **Step 6: Commit** with `git commit -m "feat: dashboard weather and calendar"`.

---

### Task 5: Focus card and notice banner tap action

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/FocusSession.kt`
- Create: `app/src/main/java/dev/victorstein/reycast/FocusRing.kt` (a `View` that draws the arc)
- Modify: `NoticeBanner.kt`: `fun show(text: String, onTap: () -> Unit = ::openTermux)`. Existing callers are unchanged.
- Modify: `ReyCastAccessibilityService.kt`: `fun notice(text: String, onTap: () -> Unit)`, which forwards to the banner.
- Modify: `DesktopDashboard.kt`, `DesktopActivity.kt`

**Interfaces:**
- **Produces:**
  - `object FocusSession { val timer: FocusTimer; fun start(); fun reset(); fun checkDue(); var onChange: (() -> Unit)? }`.
    - `start()` calls `timer.start(SystemClock.elapsedRealtime())` and posts the end callback on a main-looper `Handler`.
    - `reset()` cancels it.
    - When due, it calls `ReyCastOverlay.accessibilityService?.notice("Focus done · take a break") {}`. The tap just dismisses, because the banner already dismisses on tap before running the action.
    - `checkDue()` calls `finishIfDue(now)` and fires the same notice. `DesktopActivity.onStart` calls it.
  - `DesktopDashboard.showFocus()`. Inside the card: a `FocusRing` (red arc of `timer.fraction`), `Formats.mmss`, and clickable **start** and **reset** text views calling `FocusSession`. While running, the card refreshes every second.

- [ ] **Step 1: Banner tap action.** Change `show` and `display` to carry `onTap`. Check that `LinkServer`'s `banner::show` still compiles. The default keeps Termux.
- [ ] **Step 2: `FocusSession` and the service's `notice`.**
- [ ] **Step 3: `FocusRing` and the Focus card.** Wire `onChange` and the 1 s refresh while running, started in `onStart` and removed in `onStop`.
- [ ] **Step 4: Build and run the tests.** `./gw testDebugUnitTest assembleDebug`. Expected: green.
- [ ] **Step 5: Device checks**, with a debug-only short duration. Temporarily construct `FocusTimer(10_000)`, then revert before committing.
  1. Tap start: the ring counts down from 00:10, and at 0 the banner "Focus done · take a break" appears with the chime. Tapping it does not open Termux.
  2. Start, then open Termux maximized so the desktop stops. The banner still appears at about 10 s.
  3. Start, then recreate the activity with `adb shell cmd uimode night no` followed by `yes`. The timer keeps counting.
  4. Send a link-server notice from the Mac. Tapping it still opens Termux.
- [ ] **Step 6: Restore the 25-minute duration and commit** with `git commit -m "feat: dashboard focus timer with notice banner"`.

---

### Task 6: Now playing card

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/MediaListener.kt` (an empty `NotificationListenerService`)
- Create: `app/src/main/java/dev/victorstein/reycast/android/MediaWatcher.kt`
- Modify: `AndroidManifest.xml`. Declare `.MediaListener` with `android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"` and the `android.service.notification.NotificationListenerService` intent filter, `exported="true"`.
- Modify: `scripts/install.sh`. After the install, add `adb -s "$serial" shell cmd notification allow_listener dev.victorstein.reycast/dev.victorstein.reycast.MediaListener`.
- Modify: `README.md`, adding a Desktop section on the dashboard and the grant.
- Modify: `DesktopDashboard.kt`, `DesktopActivity.kt`

**Interfaces:**
- **Produces:**
  - `class MediaWatcher(context: Context, onChange: (MediaController?) -> Unit) { fun start(); fun stop() }`.
    - It uses `getActiveSessions(ComponentName(context, MediaListener::class.java))` and `addOnActiveSessionsChangedListener`.
    - It picks the first session that is playing, otherwise the first that is paused, otherwise null.
    - It registers a `MediaController.Callback` on the chosen session and calls `onChange` on metadata or state changes.
    - It catches `SecurityException` (no notification access) and treats that as null.
  - `DesktopDashboard.showMedia(controller: MediaController?)`.
    - A null controller makes the card `GONE`.
    - Otherwise: the art bitmap (`METADATA_KEY_ALBUM_ART`, else `METADATA_KEY_ART`, else a blue→mauve `GradientDrawable`) at 5% of the width, square. The title, and the artist dimmed.
    - Clickable ⏮ ⏯ ⏭ text views calling `transportControls.skipToPrevious` / `play` or `pause` / `skipToNext`.
    - A mauve progress bar from `playbackState.position` plus the time elapsed since `lastPositionUpdateTime` while playing, ÷ `METADATA_KEY_DURATION`. It advances every second while playing.

- [ ] **Step 1: `MediaListener`, the manifest entry, the `install.sh` grant.**
- [ ] **Step 2: `MediaWatcher`.**
- [ ] **Step 3: The Now playing card and the 1 s progress tick,** started in `onStart` and removed in `onStop`.
- [ ] **Step 4: Install with `scripts/install.sh`,** then play something (for example YouTube Music in Chrome). Expected: the card shows the art, title and artist, ⏯ toggles playback, the bar advances, and the card hides when the session goes away.
- [ ] **Step 5: Without access.** Run `adb shell cmd notification disallow_listener dev.victorstein.reycast/dev.victorstein.reycast.MediaListener`, press Home, and expect the card hidden with no crash in logcat. Re-allow afterwards.
- [ ] **Step 6: README:** a dashboard paragraph under Desktop (the cards, the city's weather from Open-Meteo, the notification-access grant), and the `install.sh` bullet list.
- [ ] **Step 7: Run the full suite and commit** with `./gw testDebugUnitTest` and `git commit -m "feat: dashboard now playing card"`.
