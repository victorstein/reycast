# Omarchy-style Desktop Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make ReyCast the DeX home app (wallpaper plus an Omarchy-style top bar) and restyle every ReyCast surface in Omarchy's Catppuccin (Mocha) theme.

**Architecture:** A new `DesktopActivity` (HOME) shows the system wallpaper, hides Android's status bar and hosts a `DesktopBar` view. Pure logic (bar glyphs, clock placement) lives in `core/` with unit tests. Live device state comes from a small `android/DeviceStatus` class. The theme is one palette (`ReyCastColors` plus `res/values/colors.xml`) and one bundled font that every surface uses.

**Tech Stack:** Kotlin, Android framework views (no AndroidX), JUnit 4, Gradle via `./gw`.

**Spec:** `docs/superpowers/specs/2026-11-29-omarchy-desktop-design.md`

## Global Constraints

- minSdk/targetSdk 36. No new Gradle dependencies.
- Catppuccin Mocha values: base `#1e1e2e`, text `#cdd6f4`, overlay0 `#6c7086`, surface0 `#313244`, blue `#89b4fa`, yellow `#f9e2af`, mauve `#cba6f7`, lavender `#b4befe`.
- Font: JetBrainsMono Nerd Font Mono Regular, bundled as `res/font/jetbrains_mono_nerd.ttf`, with its OFL licence committed.
- Corners square everywhere (0 dp), except hint badges (2 dp).
- Bar: 26 dp tall, base fill, text colour, 12 sp.
- Clock format `EEEE HH:mm`, using the device locale.
- Code style: no comments that restate code; comments only for a non-obvious why (user's CLAUDE.md).
- Existing behaviour (keys, summon speed, overlays) must not change.
- Glyphs are Omarchy's Waybar ones (from `config/waybar/config.jsonc`), listed as codepoints in Task 3.

## Review Focus

1. **No top cutout** (portrait, an external monitor, another device): the clock must be centred, not pushed aside. → Task 3 `clockCentredWithoutCutout`.
2. **Battery at 0, 100, out of range, or charging at 100**: the right glyph, never an index crash. → Task 3 battery tests.
3. **Wi‑Fi off, or RSSI unavailable**: the disconnected glyph, no crash. → Task 3 `wifiNullIsDisconnected`, plus Task 4's null path.
4. **`BLUETOOTH_CONNECT` not granted** (installed without the script): the desktop must still start and show Bluetooth as off. → Task 4 Step 6, a manual revoke check.
5. **Activity recreated** (rotation, DeX toggle) or **paused**: the receivers and callbacks are unregistered and the clock tick stops, with no leaked receivers. → Task 4 Step 6, a logcat check for "leaked IntentReceiver".

---

### Task 0: Branch

- [ ] **Step 1: Keep the spike for reference, then branch from main**

The spike (`SpikeHomeActivity.kt`, the manifest edit) is uncommitted on `spike/dex-home`. The spec and plan are untracked.

```bash
git add app/src/main/java/dev/victorstein/reycast/SpikeHomeActivity.kt app/src/main/AndroidManifest.xml
git commit -m "spike: ReyCast as DeX home activity (throwaway)"
git switch -c feat/omarchy-desktop main
git add docs/superpowers/specs/2026-11-29-omarchy-desktop-design.md docs/superpowers/plans/2026-11-29-omarchy-desktop.md
git commit -m "docs: Omarchy desktop design and plan"
```

Expected: `git status` is clean, and `SpikeHomeActivity.kt` doesn't exist on the new branch.

---

### Task 1: Catppuccin palette, font, and the launcher restyle

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/ReyCastTheme.kt`
- Create: `app/src/main/res/values/colors.xml`
- Create: `app/src/main/res/font/jetbrains_mono_nerd.ttf`
- Create: `third_party/JetBrainsMono-OFL.txt`
- Modify: `app/src/main/java/dev/victorstein/reycast/SpinningBorder.kt:17-22` (remove `ReyCastColors` from here)
- Modify: `app/src/main/res/drawable/panel_bg.xml`, `row_selected_bg.xml`
- Modify: `app/src/main/res/layout/overlay_panel.xml`, `row_result.xml`
- Modify: `app/src/main/java/dev/victorstein/reycast/OverlaySession.kt` (`render()`)

**Interfaces:**
- Produces:
  - `internal object ReyCastColors` with `const val BASE`, `TEXT`, `OVERLAY0`, `SURFACE0`, `BLUE`, `YELLOW`, `MAUVE`, `LAVENDER: Int` (ARGB, alpha FF), `FILL = BASE`, and `val BORDER: IntArray = intArrayOf(BLUE, MAUVE, LAVENDER, BLUE)` (it ends where it starts, so the sweep has no seam).
  - `internal object ReyCastFont { fun get(context: Context): Typeface }`, which caches `context.resources.getFont(R.font.jetbrains_mono_nerd)`.
  - Colour resources `@color/ctp_base`, `ctp_text`, `ctp_overlay0`, `ctp_surface0`, `ctp_blue`, `ctp_yellow`, with the same values.

- [ ] **Step 1: Add the font and its licence**

```bash
mkdir -p app/src/main/res/font third_party
curl -fL -o app/src/main/res/font/jetbrains_mono_nerd.ttf \
  https://github.com/ryanoasis/nerd-fonts/raw/master/patched-fonts/JetBrainsMono/Ligatures/Regular/JetBrainsMonoNerdFontMono-Regular.ttf
curl -fL -o third_party/JetBrainsMono-OFL.txt \
  https://raw.githubusercontent.com/ryanoasis/nerd-fonts/master/patched-fonts/JetBrainsMono/OFL.txt
file app/src/main/res/font/jetbrains_mono_nerd.ttf
```

Expected: `TrueType Font data`, about 2 to 2.5 MB.

- [ ] **Step 2: Write `colors.xml` and `ReyCastTheme.kt`** with the values from Global Constraints. Put a one-line comment on `ReyCastColors` saying the values are mirrored in `res/values/colors.xml`, since the XML drawables can't read Kotlin constants. Delete the old `ReyCastColors` from `SpinningBorder.kt`. Its callers (`ScrollSession`, `NoticeBanner`, `SpinningBorder`) keep compiling because the names `TEXT`, `FILL` and `BORDER` still exist.

- [ ] **Step 3: Restyle the launcher**
  - `panel_bg.xml`: solid `@color/ctp_base`, a 2 dp `@color/ctp_blue` stroke, 0 dp corners.
  - `row_selected_bg.xml`: solid `@color/ctp_surface0`, 0 dp corners.
  - `overlay_panel.xml`: query `textColor` `@color/ctp_text`, `textColorHint` `@color/ctp_overlay0`, `fontFamily="@font/jetbrains_mono_nerd"`. Divider `@color/ctp_surface0`.
  - `row_result.xml`: label `textColor` `@color/ctp_text`, the same `fontFamily`.
  - `OverlaySession.render()`: also set each row's label colour, `ReyCastColors.BLUE` when `index == selected`, otherwise `ReyCastColors.TEXT`.

- [ ] **Step 4: Build and run the existing tests**

Run: `./gw testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 5: Check on the device**

Run `scripts/install.sh`, then
`adb shell am broadcast -a dev.victorstein.reycast.TOGGLE -n dev.victorstein.reycast/.ToggleReceiver`, type `ter`, and take a screenshot with `adb exec-out screencap -p`.
Expected: a square panel with a blue border, monospace text, and the selected row in blue on `#313244`.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/res third_party app/src/main/java/dev/victorstein/reycast/{ReyCastTheme,SpinningBorder,OverlaySession}.kt
git commit -m "feat: Catppuccin theme and font for the launcher"
```

---

### Task 2: Restyle hints, scroll mode and notices

**Files:**
- Modify: `app/src/main/res/drawable/hint_badge_bg.xml`
- Modify: `app/src/main/java/dev/victorstein/reycast/HintSession.kt` (`createBadge`, `TYPED_COLOR`)
- Modify: `app/src/main/java/dev/victorstein/reycast/ScrollSession.kt` (the `help` TextView)
- Modify: `app/src/main/java/dev/victorstein/reycast/NoticeBanner.kt` (the banner TextView)

**Interfaces:**
- Consumes: `ReyCastColors`, `ReyCastFont.get(context)` from Task 1.

- [ ] **Step 1: Hint badges.** `hint_badge_bg.xml`: solid `@color/ctp_yellow`, no stroke, 2 dp corners. In `createBadge`, set the text colour to `ReyCastColors.BASE` and the typeface to `Typeface.create(ReyCastFont.get(context), Typeface.BOLD)`. Set `TYPED_COLOR = ReyCastColors.OVERLAY0`.
- [ ] **Step 2: Scroll mode.** Set the `help` label's typeface to `ReyCastFont.get(root.context)`. Make the frame's and the label's `SpinningBorder` corner radius 0. Their colours already come from `ReyCastColors.BORDER`, which Task 1 changed.
- [ ] **Step 3: Notices.** Set the banner's typeface to `ReyCastFont.get(service)` and its corner radius to 0. Leave the animation and sound alone.
- [ ] **Step 4: Build and run the tests**

Run: `./gw testDebugUnitTest assembleDebug`. Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Check on the device.** Install, then trigger the `HINTS` and `SCROLL` broadcasts over any app, and send a notice:
`printf '%s notify %s\n' "$(cat ~/.config/reycast/link-token)" "Catppuccin test" | nc <tablet-ip> 47011`. Take a screenshot of each.
Expected: yellow `#f9e2af` badges with dark letters, typed letters in grey, and square blue, mauve and lavender spinning borders.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/res/drawable/hint_badge_bg.xml app/src/main/java/dev/victorstein/reycast/{HintSession,ScrollSession,NoticeBanner}.kt
git commit -m "feat: Catppuccin hints, scroll mode and notices"
```

---

### Task 3: Bar logic in `core/` (glyphs and clock placement)

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/core/DeviceState.kt`
- Create: `app/src/main/java/dev/victorstein/reycast/core/BarGlyphs.kt`
- Create: `app/src/main/java/dev/victorstein/reycast/core/ClockPlacement.kt`
- Test: `app/src/test/java/dev/victorstein/reycast/core/BarGlyphsTest.kt`, `ClockPlacementTest.kt`

**Interfaces:**
- Produces:
  - `enum class BluetoothState { Off, On, Connected }`
  - `data class DeviceState(val batteryPercent: Int, val charging: Boolean, val wifiLevel: Int?, val wifiMaxLevel: Int, val bluetooth: BluetoothState, val volumePercent: Int, val muted: Boolean, val headphones: Boolean)`. `wifiLevel == null` means not connected to Wi‑Fi.
  - `object BarGlyphs { fun battery(percent: Int, charging: Boolean): String; fun wifi(level: Int?, maxLevel: Int): String; fun bluetooth(state: BluetoothState): String; fun volume(percent: Int, muted: Boolean, headphones: Boolean): String; fun status(state: DeviceState): String; const val MARK: String }`
  - `object ClockPlacement { fun left(screenWidth: Int, clockWidth: Int, cutoutLeft: Int?, cutoutRight: Int?, gap: Int): Int }`

Glyph codepoints (Omarchy's Waybar config). Write them in code as `"󰁺"`-style surrogate pairs, or with `String(Character.toChars(0xF007A))`:

| Glyph | Codepoints |
|---|---|
| battery, discharging, index 0..9 | F007A F007B F007C F007D F007E F007F F0080 F0081 F0082 F0079 |
| battery, charging, index 0..9 | F089C F0086 F0087 F0088 F089D F0089 F089E F008A F008B F0085 |
| Wi‑Fi, level index 0..4 | F092F F091F F0922 F0925 F0928 |
| Wi‑Fi, disconnected | F092E |
| Bluetooth: Off / On / Connected | F00B2 / F294 / F00B1 |
| volume, index 0..2 | F026 F027 F028 |
| volume muted / headphones | EEE8 / F025 |
| MARK | F0349 |

Index rule, the same one Waybar uses for every icon list of length `n`: `index = (value.coerceIn(0, 100) * (n - 1) + 50) / 100`. For Wi‑Fi: `index = (level.coerceIn(0, maxLevel) * 4 + maxLevel / 2) / maxLevel`.

`status(state)` joins, with two spaces between them: bluetooth, wifi, volume, then `"${batteryPercent}% " + battery glyph`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class BarGlyphsTest {
    private fun g(cp: Int) = String(Character.toChars(cp))

    @Test fun batteryEmptyAndFull() {
        assertEquals(g(0xF007A), BarGlyphs.battery(0, charging = false))
        assertEquals(g(0xF0079), BarGlyphs.battery(100, charging = false))
        assertEquals(g(0xF0085), BarGlyphs.battery(100, charging = true))
    }
    @Test fun batteryHalfIsMiddleIcon() = assertEquals(g(0xF007F), BarGlyphs.battery(50, false))
    @Test fun batteryOutOfRangeIsClamped() {
        assertEquals(g(0xF007A), BarGlyphs.battery(-5, false))
        assertEquals(g(0xF0079), BarGlyphs.battery(140, false))
    }
    @Test fun wifiNullIsDisconnected() = assertEquals(g(0xF092E), BarGlyphs.wifi(null, 4))
    @Test fun wifiLevels() {
        assertEquals(g(0xF092F), BarGlyphs.wifi(0, 4))
        assertEquals(g(0xF0928), BarGlyphs.wifi(4, 4))
        assertEquals(g(0xF0928), BarGlyphs.wifi(9, 4))
        assertEquals(g(0xF0922), BarGlyphs.wifi(2, 4))
    }
    @Test fun bluetoothStates() {
        assertEquals(g(0xF00B2), BarGlyphs.bluetooth(BluetoothState.Off))
        assertEquals(g(0xF294), BarGlyphs.bluetooth(BluetoothState.On))
        assertEquals(g(0xF00B1), BarGlyphs.bluetooth(BluetoothState.Connected))
    }
    @Test fun volumeMutedWinsOverHeadphones() = assertEquals(g(0xEEE8), BarGlyphs.volume(80, muted = true, headphones = true))
    @Test fun volumeHeadphones() = assertEquals(g(0xF025), BarGlyphs.volume(80, muted = false, headphones = true))
    @Test fun volumeSteps() {
        assertEquals(g(0xF026), BarGlyphs.volume(10, false, false))
        assertEquals(g(0xF027), BarGlyphs.volume(50, false, false))
        assertEquals(g(0xF028), BarGlyphs.volume(90, false, false))
    }
    @Test fun statusOrderAndBatteryText() {
        val s = BarGlyphs.status(DeviceState(87, false, 4, 4, BluetoothState.On, 50, false, false))
        assertEquals("${g(0xF294)}  ${g(0xF0928)}  ${g(0xF027)}  87% ${g(0xF0082)}", s)
    }
}

class ClockPlacementTest {
    @Test fun clockCentredWithoutCutout() = assertEquals(900, ClockPlacement.left(2000, 200, null, null, gap = 16))
    @Test fun clockCentredWhenCutoutDoesNotOverlap() = assertEquals(900, ClockPlacement.left(2000, 200, 100, 200, gap = 16))
    @Test fun clockMovesRightOfOverlappingCutout() = assertEquals(1580 + 16, ClockPlacement.left(2960, 200, 1393, 1580, gap = 16))
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./gw testDebugUnitTest --tests '*BarGlyphsTest' --tests '*ClockPlacementTest'`
Expected: compilation fails with unresolved `BarGlyphs`, `ClockPlacement` and `DeviceState`.

- [ ] **Step 3: Implement `DeviceState.kt`, `BarGlyphs.kt` and `ClockPlacement.kt`** to the interfaces above. For `ClockPlacement.left`: the centred left edge is `(screenWidth - clockWidth) / 2`. If a cutout is given and the span from centred left to centred left plus clockWidth overlaps `[cutoutLeft, cutoutRight)`, return `cutoutRight + gap`. Otherwise return the centred left edge.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gw testDebugUnitTest`
Expected: all pass, the old tests included.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/victorstein/reycast/core/{DeviceState,BarGlyphs,ClockPlacement}.kt app/src/test/java/dev/victorstein/reycast/core/{BarGlyphsTest,ClockPlacementTest}.kt
git commit -m "feat: bar glyphs and notch-aware clock placement"
```

---

### Task 4: Desktop home activity, the bar and live device status

**Files:**
- Create: `app/src/main/java/dev/victorstein/reycast/android/DeviceStatus.kt`
- Create: `app/src/main/java/dev/victorstein/reycast/DesktopBar.kt`
- Create: `app/src/main/java/dev/victorstein/reycast/DesktopActivity.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `scripts/install.sh`
- Modify: `README.md` (a "Desktop" section, the layout list, and how to switch home back)

**Interfaces:**
- Consumes: `DeviceState`, `BluetoothState`, `BarGlyphs`, `ClockPlacement` (Task 3); `ReyCastColors`, `ReyCastFont` (Task 1); `ReyCastOverlay.toggle(appContext, requestedAtMs, display)`.
- Produces:
  - `class DeviceStatus(context: Context, onChange: (DeviceState) -> Unit) { fun start(); fun stop() }`. `start()` registers and pushes the current state immediately. `stop()` unregisters everything.
  - `class DesktopBar(context: Context) : FrameLayout { fun show(state: DeviceState); fun tickClock(); fun placeClock(cutout: Rect?) }`.

- [ ] **Step 1: `DeviceStatus`.** Its sources:
  - Battery: `ACTION_BATTERY_CHANGED` (`EXTRA_LEVEL`/`EXTRA_SCALE`, `EXTRA_STATUS == CHARGING or FULL`).
  - Wi‑Fi: `ConnectivityManager.registerDefaultNetworkCallback`. On `onCapabilitiesChanged`, with `TRANSPORT_WIFI`, use `(caps.transportInfo as? WifiInfo)?.rssi` and `WifiManager.calculateSignalLevel(rssi)` / `maxSignalLevel`. Anything else, `onLost` included, gives `wifiLevel = null`.
  - Bluetooth: `BluetoothAdapter.ACTION_STATE_CHANGED` and `BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED`. Read `adapter.isEnabled` and `getProfileConnectionState(A2DP or HEADSET) == STATE_CONNECTED`, wrapped in `try { } catch (e: SecurityException) { BluetoothState.Off }`. The why for a comment: the permission can be missing when installed without the script.
  - Volume: the `"android.media.VOLUME_CHANGED_ACTION"` broadcast, plus `AudioManager.getStreamVolume`/`getStreamMaxVolume(STREAM_MUSIC)`, `isStreamMute(STREAM_MUSIC)`, and headphones when `getDevices(GET_DEVICES_OUTPUTS)` has a wired or Bluetooth A2DP device.
  - Callbacks go to the main thread. Register the receivers with `RECEIVER_NOT_EXPORTED` where they are system broadcasts that allow it, and `RECEIVER_EXPORTED` for `VOLUME_CHANGED_ACTION`.

- [ ] **Step 2: `DesktopBar`.**
  - 26 dp tall, base background, three `TextView`s (text colour, 12 sp, `ReyCastFont`).
  - **Mark:** left, `BarGlyphs.MARK`, with horizontal padding of 13 dp (half the bar height, as in the spike). A click calls `ReyCastOverlay.toggle(context.applicationContext, SystemClock.uptimeMillis(), display)`.
  - **Clock:** `tickClock()` formats `EEEE HH:mm` with `SimpleDateFormat(…, Locale.getDefault())`. `placeClock(cutout)` measures the clock and sets its left margin from `ClockPlacement.left(width, clockWidth, cutout?.left, cutout?.right, gap = 8 dp)`.
  - **Status:** right, `BarGlyphs.status(state)`.

- [ ] **Step 3: `DesktopActivity`.**
  - Theme `@android:style/Theme.DeviceDefault.Wallpaper.NoTitleBar`, and content is a `FrameLayout` with the `DesktopBar` at `Gravity.TOP`.
  - `onResume`: hide `WindowInsets.Type.statusBars()` with `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`; register an `ACTION_TIME_TICK` receiver that calls `tickClock()`, then call it once; call `deviceStatus.start()`.
  - `onPause`: unregister the tick receiver and call `deviceStatus.stop()`.
  - The insets listener passes the top cutout rect (`displayCutout?.boundingRects?.firstOrNull { it.top == 0 }`) to `placeClock`, and also calls it from a layout pass so the measured width is known.

- [ ] **Step 4: Manifest, install script and README**
  - **Manifest:** register `.DesktopActivity` with `exported="true"`, `launchMode="singleTask"`, the theme above, `excludeFromRecents="true"`, and an intent filter of `MAIN` + `HOME` + `DEFAULT` + `SECONDARY_HOME`. Add `<uses-permission>` for `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` and `BLUETOOTH_CONNECT`.
  - **`install.sh`**, after the install:
    `adb -s "$serial" shell pm grant dev.victorstein.reycast android.permission.BLUETOOTH_CONNECT`
    `adb -s "$serial" shell cmd package set-home-activity dev.victorstein.reycast/.DesktopActivity`
  - **README:** a Desktop section covering what it is, the bar contents, the swipe from the top for notifications, and switching back with `adb shell cmd package set-home-activity com.sec.android.app.launcher/.activities.LauncherActivity` or Settings → Apps → Default apps → Home app.

- [ ] **Step 5: Build and install**

Run: `./gw testDebugUnitTest && scripts/install.sh`, then `adb shell input keyevent KEYCODE_HOME`.
Expected: `dumpsys activity activities | grep topResumedActivity` shows `dev.victorstein.reycast/.DesktopActivity`.

- [ ] **Step 6: Device checks** (screenshot each)
  1. The bar shows the mark, "Sunday HH:mm" right of the notch, and the four status glyphs with battery %. Android's status bar is hidden.
  2. Toggling Wi‑Fi off and on, Bluetooth off and on, and mute changes the glyph within about 2 s.
  3. Tapping the mark opens the launcher. Cmd+Space still works.
  4. Opening Termux and switching apps keeps the status bar hidden, and windows open below the bar.
  5. `adb shell pm revoke dev.victorstein.reycast android.permission.BLUETOOTH_CONNECT`, then press Home: the desktop starts and Bluetooth shows Off. Re-grant afterwards.
  6. Rotate the device or toggle DeX twice, then run `adb logcat -d | grep -i "leaked"`. Expected: no ReyCast lines.
  7. Open 5 apps in DeX, press Home and summon the launcher. Record whether DeX's five-app cap counts the desktop. This is an open question in the spec; note the answer in the README if it does.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/AndroidManifest.xml app/src/main/java/dev/victorstein/reycast/{DesktopActivity,DesktopBar}.kt app/src/main/java/dev/victorstein/reycast/android/DeviceStatus.kt scripts/install.sh README.md
git commit -m "feat: ReyCast desktop with an Omarchy-style bar"
```
