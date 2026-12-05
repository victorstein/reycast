# Window Switcher Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Mac-style Cmd+Tab app switcher in ReyCast, so app switching no longer depends on Samsung's launcher.

**Architecture:** Key Mapper turns Cmd+Tab / Cmd+Shift+Tab into `SWITCH` / `SWITCH_BACK` broadcasts to
`ToggleReceiver`. The accessibility service keeps a most-recently-used list of app packages from window
focus changes (pure logic in `core/SwitchHistory`), and while a `SwitcherSession` is open it filters key
events to catch Cmd (ALT_LEFT/ALT_RIGHT) release and Esc. The session draws a frosted overlay bar and, on
release, launches the selected package's launcher intent.

**Tech Stack:** Kotlin, Android 16 (One UI 8), AccessibilityService, JUnit 4 unit tests, Gradle via `./gw`.
Key Mapper maps from Python (`~/Documents/gen_evdev.py`).

**Spec:** `docs/superpowers/specs/2026-12-04-window-switcher-design.md`

> As built: the frost was dropped (see the spec), Shift passes through, and the review fixes are in.

## Global Constraints

- One entry per app package, not per window. One list across all DeX desks.
- Excluded from the list: `dev.victorstein.reycast`, `com.android.systemui`, any package that is a HOME app
  (resolve `Intent.ACTION_MAIN` + `CATEGORY_HOME`), and packages without a launcher intent.
- Initial selection: the most recent entry that is not the currently focused package.
- Tab → next, Shift+Tab → previous, both wrap. Esc closes without switching. Cmd release switches.
- Quick tap (Cmd already released when SWITCH arrives) switches to the initial selection without showing the bar.
- Launch with `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_RESET_TASK_IF_NEEDED`, while a ReyCast overlay window
  is attached (that window is what exempts ReyCast from Android's background-activity-start block).
- Key filtering only while a switcher session is open; otherwise `onKeyEvent` returns `false` immediately.
- Target ≤ ~100 ms from broadcast to first frame (log it like `OverlaySession.logFirstFrame`).
- Code style: self-documenting names; comments only for a non-obvious why.
- Device testing: never `uiautomator dump` (suspends accessibility services); use `adb exec-out screencap`.
  Injected Alt+Tab doesn't behave like real keys: the user presses real keys for end-to-end checks.
- Don't commit unless the user asks (user's global rule overrides the skill's commit steps: stage and
  report instead).

## Review Focus

1. **App closed or uninstalled since it entered the list** — picking it must not crash; `ActivityNotFoundException`
   drops it from history and shows `R.string.cannot_open` (Task 1 test `removeDropsAnEntry`; Task 4 device check: uninstall nothing, but disable an app with `pm disable-user` only if the user OKs it — otherwise skip).
2. **Fewer than two apps in history** (fresh install, after clearing data) — Cmd+Tab with one entry selects it; with
   zero entries does nothing and shows no bar (Task 1 test `initialSelectionWithNoOtherApp`).
3. **Tab held down (key repeat)** — Key Mapper fires repeated SWITCH broadcasts; each one must step once, never reopen
   (Task 3: a SWITCH while open calls `step(+1)`, not `open`).
4. **Focus changes to ReyCast's own overlay or a HOME app** while switching must not reorder the list (Task 1 test
   `excludedPackagesNeverEnter`).
5. **Esc / Tab leaking to the app underneath** (e.g. Termux gets a Tab) — `onKeyEvent` consumes Esc, Tab and Shift
   while a session is open (Task 2 test via `SwitchKeys.route`).

---

### Task 1: `SwitchHistory` — MRU list and selection logic (pure Kotlin)

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/core/SwitchHistory.kt`
- Test: `app/src/test/java/dev/victorstein/reycast/core/SwitchHistoryTest.kt`

**Interfaces:**
- Produces:
  - `class SwitchHistory(private val excluded: (String) -> Boolean)`
  - `fun focused(packageName: String): Boolean` — records a focus change; moves the package to the front unless
    excluded; always remembers it as `currentFocus` (even if excluded). Returns true if the order changed.
  - `val currentFocus: String?`
  - `fun entries(): List<String>` — MRU order, newest first, max `MAX_ENTRIES = 20`.
  - `fun remove(packageName: String)`
  - `fun initialSelection(): Int` — index of the first entry ≠ `currentFocus`; `-1` if none.
  - `fun serialize(): String` (one package per line) / `companion fun parse(text: String, excluded: (String) -> Boolean): SwitchHistory`
  - `fun step(index: Int, delta: Int, size: Int): Int` (companion) — wraps.

- [ ] **Step 1: Write the failing tests**

```kotlin
class SwitchHistoryTest {
    private val home = "dev.victorstein.reycast"
    private fun history() = SwitchHistory { it == home }

    @Test fun newestFocusComesFirst() {
        val h = history(); h.focused("a"); h.focused("b"); h.focused("a")
        assertEquals(listOf("a", "b"), h.entries())
    }
    @Test fun excludedPackagesNeverEnter() {
        val h = history(); h.focused("a"); h.focused(home)
        assertEquals(listOf("a"), h.entries()); assertEquals(home, h.currentFocus)
    }
    @Test fun initialSelectionSkipsTheFocusedApp() {
        val h = history(); h.focused("b"); h.focused("a")
        assertEquals(1, h.initialSelection())
    }
    @Test fun initialSelectionFromHomeIsTheLastApp() {
        val h = history(); h.focused("b"); h.focused("a"); h.focused(home)
        assertEquals(0, h.initialSelection())
    }
    @Test fun initialSelectionWithNoOtherApp() {
        assertEquals(-1, history().initialSelection())
        val h = history(); h.focused("a")
        assertEquals(-1, h.initialSelection())
    }
    @Test fun keepsAtMostTwentyEntries() {
        val h = history(); (1..25).forEach { h.focused("p$it") }
        assertEquals(20, h.entries().size); assertEquals("p25", h.entries().first())
    }
    @Test fun roundTripsThroughText() {
        val h = history(); h.focused("b"); h.focused("a")
        assertEquals(listOf("a", "b"), SwitchHistory.parse(h.serialize()) { it == home }.entries())
    }
    @Test fun parseSkipsBlankAndDuplicateLines() {
        assertEquals(listOf("a", "b"), SwitchHistory.parse("a\n\nb\na\n$home\n") { it == home }.entries())
    }
    @Test fun stepWrapsBothWays() {
        assertEquals(0, SwitchHistory.step(2, +1, 3)); assertEquals(2, SwitchHistory.step(0, -1, 3))
    }
    @Test fun removeDropsAnEntry() {
        val h = history(); h.focused("b"); h.focused("a"); h.remove("b")
        assertEquals(listOf("a"), h.entries())
    }
}
```

- [ ] **Step 2: Run to verify it fails** — `./gw testDebugUnitTest --tests '*SwitchHistoryTest'` → compile failure (class missing).
- [ ] **Step 3: Implement `SwitchHistory`** in `core/SwitchHistory.kt` (an `ArrayDeque`/`LinkedHashSet` is fine; no Android imports).
- [ ] **Step 4: Run** the same command → PASS.
- [ ] **Step 5: Stage** `git add` both files.

### Task 2: Service tracks focus and filters keys while switching

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/android/SwitchStore.kt`
- Create: `app/src/main/java/dev/victorstein/reycast/core/SwitchKeys.kt`
- Test: `app/src/test/java/dev/victorstein/reycast/core/SwitchKeysTest.kt`
- Modify: `app/src/main/res/xml/` accessibility config (the file with `accessibilityEventTypes="typeAnnouncement"`)
- Modify: `app/src/main/java/dev/victorstein/reycast/ReyCastAccessibilityService.kt`

**Interfaces:**
- Consumes: `SwitchHistory` (Task 1).
- Produces:
  - `class SwitchStore(file: AtomicFile, writer: Executor, excluded: (String) -> Boolean)` with
    `fun focused(packageName: String)` (persists when order changed), `fun snapshot(): Pair<List<String>, Int>`
    (entries + initial selection), `fun remove(packageName: String)`. Same load/write pattern as `android/UsageStore`.
    File: `filesDir/switch.tsv`.
  - `enum class SwitchKey { Next, Previous, Cancel, Commit, Swallow, Pass }` and
    `object SwitchKeys { fun route(keyCode: Int, action: Int, shiftHeld: Boolean): SwitchKey }` —
    ALT_LEFT/ALT_RIGHT up → Commit; ESCAPE down → Cancel; TAB down → Next/Previous by shift; TAB up, ESCAPE up,
    SHIFT_* → Swallow; anything else → Pass.
  - `ReyCastAccessibilityService.switchStore: SwitchStore` (lazy) and
    `var switchKeyHandler: ((SwitchKey) -> Unit)?` — set by the session while open; `onKeyEvent` returns false
    when it is null.
  - `fun ReyCastAccessibilityService.altHeld(): Boolean` — true while an ALT key is down, tracked in
    `onKeyEvent` (always track Alt down/up, even with no session; return false for them when no session).

- [ ] **Step 1: Write failing `SwitchKeysTest`**: `altReleaseCommits` (both ALT_LEFT and ALT_RIGHT up → Commit),
  `tabStepsByShift` (TAB down, shift false → Next; true → Previous), `escapeCancels`, `tabUpIsSwallowed`,
  `otherKeysPass` (KEYCODE_A down → Pass), `altDownPasses` (ALT_LEFT down → Pass).
- [ ] **Step 2: Run** `./gw testDebugUnitTest --tests '*SwitchKeysTest'` → fails.
- [ ] **Step 3: Implement `SwitchKeys`, `SwitchStore`; wire the service:**
  - Config: `accessibilityEventTypes="typeAnnouncement|typeWindowStateChanged|typeWindowsChanged"`, add
    `flagRequestFilterKeyEvents` to `accessibilityFlags`, and `android:canRequestFilterKeyEvents="true"`.
  - `onAccessibilityEvent`: on those two types, find the focused (else active) `AccessibilityWindowInfo` of
    `TYPE_APPLICATION` in `windows`, take `root?.packageName`, call `switchStore.focused(it)` off the main thread
    (reuse `frostExecutor`-style single executor). Recycle nothing manually (API 33+).
  - Excluded predicate: own package, `com.android.systemui`, packages answering `CATEGORY_HOME`
    (resolve once per connect), and packages with `getLaunchIntentForPackage == null` (cache per package).
  - On connect: call `focused` for each on-screen application window in layer order, bottom → top, so the
    top window ends up newest (the true order of older windows is not knowable).
- [ ] **Step 4: Run** all unit tests `./gw testDebugUnitTest` → PASS; `./gw assembleDebug` → BUILD SUCCESSFUL.
- [ ] **Step 5: Device check** (install via `scripts/install.sh`): switch between Chrome, Termux and Settings by
  clicking; `adb shell run-as dev.victorstein.reycast cat files/switch.tsv` lists them newest first, no ReyCast or
  launcher lines. Type in Termux for a minute: no lag (key filter passes through).
- [ ] **Step 6: Stage.**

### Task 3: `SwitcherSession` — the frosted bar, stepping and switching

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/SwitcherSession.kt`
- Modify: `app/src/main/java/dev/victorstein/reycast/ReyCastOverlay.kt` (add `switch`)
- Modify: `app/src/main/java/dev/victorstein/reycast/ToggleReceiver.kt` (`ACTION_SWITCH`, `ACTION_SWITCH_BACK`)
- Modify: `app/src/main/AndroidManifest.xml` (two `<action>`s on `.ToggleReceiver`)

**Interfaces:**
- Consumes: `SwitchStore.snapshot/remove`, `SwitchKey`, `switchKeyHandler`, `altHeld()`, `service.frost(...)`,
  `FrostedBackdrop`, `AppCatalog.loadIcon`-style icon loading (use `packageManager.getApplicationIcon(pkg)` and the
  shared `icons` cache in `ReyCastOverlay`), `ReyCastColors`.
- Produces:
  - `const val ACTION_SWITCH = "dev.victorstein.reycast.SWITCH"`, `ACTION_SWITCH_BACK = "dev.victorstein.reycast.SWITCH_BACK"`.
  - `fun ReyCastOverlay.switch(appContext: Context, requestedAtMs: Long, delta: Int)`:
    - session is a `SwitcherSession` → `it.step(delta)`; return.
    - other session open → close it.
    - no accessibility service → Toast `R.string.needs_accessibility_service`; return.
    - `(entries, initial) = switchStore.snapshot()`; `initial == -1` → return (no bar).
    - open `SwitcherSession(service, entries, initial, requestedAtMs) { session = null }`; if `delta < 0`
      start one step back from `initial`.
  - `class SwitcherSession(...) : Session` with `fun open()`, `fun step(delta: Int)`, `override fun close()`.
- Behaviour:
  - Window: `TYPE_ACCESSIBILITY_OVERLAY`, `WRAP_CONTENT`, centred, `FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCHABLE`
    (the app underneath keeps focus; keys come through `switchKeyHandler`).
  - On open: set `switchKeyHandler`; if `!service.altHeld()` → commit immediately (quick tap) — the window is
    added first, then launch, then close, so the BAL exemption applies; do not wait for the frost.
  - Row of up to 10 icons (48dp) with labels (12sp) under them; selected tile gets a `ReyCastColors` accent
    rounded highlight; scroll the row so the selection stays visible. Frost with `FrostedBackdrop` after the first
    frame, as `OverlaySession.frost()` does. Log `"switcher first frame +N ms"`.
  - Commit: launch `getLaunchIntentForPackage(pkg)` with the two flags; on `ActivityNotFoundException`/
    `SecurityException` → `switchStore.remove(pkg)`, Toast `R.string.cannot_open` with the app label; close.
  - Cancel: close. Next/Previous: `step(±1)`. Close clears `switchKeyHandler` and removes the window.

- [ ] **Step 1: Implement** the above; `./gw assembleDebug testDebugUnitTest` → BUILD SUCCESSFUL, tests PASS.
- [ ] **Step 2: Broadcast smoke test** (no Key Mapper map yet): with Chrome focused,
  `adb shell am broadcast -n dev.victorstein.reycast/.ToggleReceiver -a dev.victorstein.reycast.SWITCH` →
  since Alt isn't held it switches straight to the previous app (screencap shows it in front). Logcat shows the
  first-frame line ≤ ~100 ms.
- [ ] **Step 3: Stage.**

### Task 4: Key Mapper maps and end-to-end check on the tablet

**Files:**
- Modify: `~/Documents/gen_evdev.py`
- Regenerate: `~/Documents/mac-shortcuts.json` → push to `/sdcard/Download/mac-shortcuts.json`

- [ ] **Step 1:** Add `"Tab": (61, 15)` to `KEYS`. In the per-side Cmd loop add
  `keymap(f"Cmd{side}+Tab -> ReyCast switcher", [cmd], "Tab", broadcast("SWITCH", "ReyCast switcher"), False)` and
  `keymap(f"Cmd{side}+Shift+Tab -> ReyCast switcher back", [cmd, LSHIFT], "Tab", broadcast("SWITCH_BACK", "ReyCast switcher back"), False)`.
  The longer Shift trigger suppresses the shorter one (Key Mapper behaviour noted in memory).
- [ ] **Step 2:** `cd ~/Documents && python3 gen_evdev.py mac-shortcuts.json desk.sh` → map count = previous + 4
  (55 → 59); its duplicate-trigger assert passes. `adb push mac-shortcuts.json /sdcard/Download/`.
- [ ] **Step 3: User imports** (Key Mapper → Restore → Replace) and presses real keys:
  hold Cmd, tap Tab ×3, release → lands on the 4th app; Cmd+Shift+Tab steps back; Esc cancels; a quick
  Cmd+Tab flips between two apps; from the ReyCast desktop a quick Cmd+Tab returns to the last app;
  Samsung's switcher never appears; Tab never reaches Termux. Also note what happens when the picked app is
  on another DeX desk (record it in the spec).
- [ ] **Step 4:** Update the memory note `projects/home/Documents/development/personal/tab-s8-ultra-mac-keyboard-setup.md`
  (map count, Cmd+Tab now ReyCast) and `tools/samsung-dex/force-stop-launcher-breaks-alt-tab.md` (workaround).
