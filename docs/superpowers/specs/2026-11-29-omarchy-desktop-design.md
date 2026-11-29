# Omarchy-style desktop and Catppuccin restyle

## Why

The tablet in DeX should look like an Omarchy desktop: an empty wallpaper, a thin top bar, and apps
opened from the keyboard. The features ReyCast already has are all that's needed; this is a visual
overhaul, not new functionality.

## Goals

- ReyCast is the home app, so DeX uses it as the desktop.
- The desktop shows the system wallpaper (Japan Alley from `orangci/walls-catppuccin-mocha`, set by
  the user in Gallery) under an Omarchy-style top bar that replaces Android's status bar.
- Every ReyCast surface uses Omarchy's Catppuccin theme (Catppuccin Mocha): the launcher, hint
  badges, the scroll-mode outline and label, notices, and the bar.

## Non-goals

- New launcher features, commands, menus or pickers.
- Workspaces or window management: DeX doesn't let a non-system app move or resize other apps'
  windows. The bar has no workspace numbers.
- A wallpaper picker or a wallpaper built into the app. The licences of the community wallpapers
  don't allow shipping them in the app, and Gallery already sets wallpapers.
- Tap actions on the bar's status icons, desktop icons, a dock, or a theme switcher.

## Anti-goals

- Anything that slows the launcher's summon or makes the existing keys behave differently.
- A bar that covers app windows: apps must still open below it.

## What the spike showed (Tab S8 Ultra, One UI 8, DeX)

Throwaway build on `spike/dex-home`, set as home with `cmd package set-home-activity`:

- DeX uses a third-party HOME activity as its desktop. Apps still open as freeform windows over it,
  with their caption bars, and Samsung's taskbar stays at the bottom.
- `insetsController.hide(statusBars())` from the home activity hides Android's status bar, and it
  stays hidden while other apps have focus. Freeform windows open below the bar. A swipe from the top
  edge still reveals the status bar and notifications for a moment
  (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`).
- The front camera is a notch at the top centre in landscape (about x 1393 to 1567 px, 28 px deep).
  A centred clock is hidden behind it. Placing the clock at the right edge of the cutout's bounding
  rect from `WindowInsets.displayCutout` fixed it, and the user confirmed it on the device.

## Approaches

- **A. ReyCast becomes the home app** with the system wallpaper and its own top bar. *Picked.* Small,
  proven by the spike, and it leaves the existing overlays untouched.
- **B. Same, but ReyCast draws its own bundled wallpaper.** Dropped: it duplicates what Gallery
  already does, and the wallpaper licences don't allow bundling.
- **C. A bar drawn as an accessibility overlay over every app, without replacing home.** Dropped: it
  covers the top strip of every window and fights Android's status bar. The spike showed A works, so
  C isn't needed.

## Design

### Desktop (home activity)

- Replaces `SpikeHomeActivity`: a `HOME` + `DEFAULT` + `SECONDARY_HOME` activity, `singleTask`, with
  a wallpaper-showing theme and no title bar.
- Hides the status bar in `onResume` as the spike does.
- Its only content is the bar. Nothing on the desktop itself.
- `LauncherActivity` (the app-drawer entry) and `ToggleReceiver` stay as they are; Cmd+Space
  through Key Mapper is still how apps are opened.
- `scripts/install.sh` sets ReyCast as the home activity (`cmd package set-home-activity`), and the
  README says how to switch back to Samsung's launcher. *(My call: the user is the only one
  installing.)*

### Bar

Modelled on Omarchy's Waybar (`config/waybar` in basecamp/omarchy): 26 dp tall, solid base colour,
12 sp monospace text.

- **Left:** a small ReyCast mark. Tapping it toggles the launcher, as Omarchy's logo opens its menu.
- **Centre:** `EEEE HH:mm` (e.g. "Sunday 01:20"), centred on the screen, or at the right edge of the
  top cutout when one would hide it.
- **Right:** Bluetooth, Wi‑Fi, volume and battery as icons, plus the battery percentage as text,
  since there's no hover on a tablet. They update live from Android's state: battery and
  connectivity broadcasts, `AudioManager` for mute or volume, and the Bluetooth adapter's state.
  Bluetooth needs `BLUETOOTH_CONNECT`, granted by `install.sh` with `pm grant`.

### Theme

One palette object (the existing `ReyCastColors`, moved out of `SpinningBorder.kt`) holds the
Catppuccin Mocha values that every surface uses:

| Role | Catppuccin name | Value |
|---|---|---|
| Background / fill | base | `#1e1e2e` |
| Text | text | `#cdd6f4` |
| Dim text, hints | overlay0 | `#6c7086` |
| Divider, selected row | surface0 | `#313244` |
| Accent | blue | `#89b4fa` |
| Hint badge | yellow | `#f9e2af` |
| Gradient extras | mauve, lavender | `#cba6f7`, `#b4befe` |

Font: **JetBrainsMono Nerd Font**, Omarchy's font, bundled in `res/font` (OFL). One file gives both
the text and the bar's icons. Corners are square everywhere, as in Omarchy.

Per surface:

- **Launcher panel:** base fill, a 2 dp blue border, square corners, the font above. Query text in
  text colour and the hint text in overlay0. Divider in surface0. The selected row has a surface0
  background with its label in blue; other rows use text colour.
- **Hint badges:** yellow fill, base-coloured letters, no outline, 2 dp corners. Typed letters fade
  to overlay0 instead of translucent black.
- **Scroll mode:** the outline and label keep the spinning border, recoloured to blue, mauve and
  lavender only. The old `#7C3AED` purple, which isn't a Catppuccin colour, goes.
- **Notices:** the same spinning border colours, base fill, text colour, the font above. The
  animation and sound stay as they are.

## Constraints

- Android 16, Tab S8 Ultra, DeX on One UI 8. No root.
- Must still work when DeX is at its five-app cap. The overlays are unaffected, but whether the home
  activity counts toward the cap is unverified.

## Left to the builder

- The exact Nerd Font glyphs for each state (Wi‑Fi strength, Bluetooth connected or off, muted,
  battery level and charging), using the ones Omarchy's Waybar config uses where they exist.
- The ReyCast mark's glyph.
- How the bar's views are structured. Keep logic that can be plain Kotlin (choosing a glyph from a
  state, placing the clock beside a cutout) in `core/`, with unit tests, as the codebase already does.
- Removing `SpikeHomeActivity` and its manifest entry once the real home activity replaces it.
