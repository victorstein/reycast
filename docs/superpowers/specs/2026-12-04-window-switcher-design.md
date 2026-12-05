# ReyCast window switcher — design

Date: 2026-12-04. Status: approved by the user; review questions settled as builder calls.

## Why

Cmd+Tab on the Tab S8 Ultra is Android 16's hold-to-cycle `RECENT_APPS_SWITCHER`, drawn by Samsung's
launcher (`com.sec.android.app.launcher`). It has stopped drawing twice (2026-11-29, 2026-12-04): the key
gesture reaches the launcher (`OverviewShown … supportTaskSwitcher: true`), but the switcher never shows
(`isShowingTaskSwitcher = false`; WM Shell logs `RecentsTransitionHandler.startAnimation: no controller
found`). Not fixed by a Key Mapper restore or pause, ReyCast or One UI Home as HOME, DeX off, a reboot or
a launcher restart. The user expects it to keep happening and wants ReyCast to own Cmd+Tab, so app
switching no longer depends on Samsung's launcher.

## Goal

A Mac-style app switcher in ReyCast: hold Cmd, tap Tab to step through recently used apps, release Cmd to
switch to the highlighted one.

Success: Cmd+Tab works every time, opens about as fast as the Cmd+Space panel (≤ ~100 ms to first frame),
and a quick Cmd+Tab tap flips to the previous app.

## Behaviour (decided by the user: Mac-style)

```
┌──────────────────────────────────────────────────────┐
│   ┌────┐   ┌────┐   ┌────┐   ┌────┐   ┌────┐         │
│   │ >_ │   │ ◉  │   │ ⚙  │   │ ⌨  │   │ ▶  │         │
│   └────┘   └────┘   └────┘   └────┘   └────┘         │
│   Termux  [Chrome]  Settings KeyMapper YouTube       │
└──────────────────────────────────────────────────────┘
          see-through bar, centred on the screen
```

- Cmd+Tab opens the bar with the most recent app **other than the one focused now** selected. In an app,
  that is the second entry; on the desktop / HOME (which are not in the list) it is the first entry, so a
  quick tap from the desktop returns to the app you just left. (Builder's call, settled in review: track
  the currently focused package separately from the MRU order.)
- Desks: one list across all DeX desks (the user works on one desk). Picking an app on another desk does
  whatever Android does with its launcher intent; check on the device and note it, but don't add desk
  handling. (Builder's call, settled in review.)
- While Cmd is held: Tab → next, Shift+Tab → previous (both wrap), Esc → close without switching.
- Releasing Cmd switches to the selected app and closes the bar.
- A quick Cmd+Tab tap (Cmd released before the bar is up) still switches to the previous app.
- One entry per app (package), not per window: two Chrome windows are one "Chrome".
- Apps you closed stay in the list; picking one reopens it (as on the Mac).
- See-through Catppuccin fill with the notice banner's thin gradient border. No frost: the screenshot it needs either caught the bar itself (looked opaque) or, taken earlier, made the bar flicker (user dropped it, 2026-12-04).

## Non-goals / anti-goals

- Not per-window entries, window thumbnails or previews.
- No typing to filter (the user picked Mac-style over a searchable list).
- No usage-stats permission or shell/Key Mapper bridge for the task list.
- Anti-goal: anything that makes Cmd+Tab slower or less reliable than Samsung's switcher was when it worked
  (e.g. waiting on a shell command per press). Anti-goal: keys leaking into the app underneath while the
  bar is open (a Tab reaching Termux).

## Approaches (for where the app list comes from)

1. **ReyCast tracks it from accessibility window events — chosen by the user.** No new permission, in step
   with real focus changes. Cost: history is only what ReyCast saw.
2. Android usage stats: survives reboots but needs an adb grant, and focus changes between DeX windows may
   not be recorded, so the order could be wrong.
3. Real task list via Key Mapper shell (`dumpsys activity recents`): per-window and exact, but a shell
   round-trip (~200 ms+) per press and depends on Key Mapper's bridge. Rejected on speed and fragility.

## Design

**Trigger (Key Mapper, `~/Documents/gen_evdev.py`).** New evdev maps, same pattern as Cmd+Space
(`broadcast(action, description)`): Cmd (both Metas) + Tab → broadcast `dev.victorstein.reycast.SWITCH`;
Cmd + Shift + Tab → `dev.victorstein.reycast.SWITCH_BACK`. Key Mapper consumes Tab, so Android's
`RECENT_APPS_SWITCHER` never fires; Cmd stays DO_NOT_CONSUME so its press/release still reaches Android
(as ALT_LEFT/ALT_RIGHT after the system Meta→Alt remap). The user imports the regenerated JSON
(Restore → Replace).

**Receiver.** `ToggleReceiver` routes SWITCH / SWITCH_BACK to `ReyCastOverlay`. First SWITCH opens a
`SwitcherSession` (selection per the rule in Behaviour); further SWITCH / SWITCH_BACK while it is open move the selection.
Opening it closes any other session (launcher, hints, scroll), like the existing toggles.

**Recent-app history (`core/` + service).** The accessibility service also subscribes to window events
(`typeWindowsChanged|typeWindowStateChanged`). When the focused/active application window changes, it
moves that package to the front of an MRU list. Excluded: ReyCast itself, SystemUI, and any HOME app
(ReyCast's desktop, One UI Home). Kept to apps with a launcher activity (they must be re-launchable).
Persisted to a small file (same pattern as `UsageStore`) so a reboot keeps the order; on connect, any
on-screen app windows missing from the list are added. Ordering logic is pure Kotlin in `core/` with unit
tests.

**Detecting Cmd release.** Builder's call, with these constraints: release must be caught even when Cmd is
let go before the bar has drawn or taken focus (quick tap), and Tab / Esc must never reach the app
underneath. Suggested: add `flagRequestFilterKeyEvents` and watch ALT_LEFT/ALT_RIGHT up (and Esc) in
`onKeyEvent` while a switcher session is open — this sees keys regardless of window focus and lets the bar
be non-focusable, so the app underneath keeps focus and DeX doesn't flicker focus. If at SWITCH time no Alt
is held (released already), switch immediately to that same pick without showing the bar.
Check on the device that events from Key Mapper's uinput clone reach the filter, and that the filter does
not delay typing (only intercept while a session is open; return false otherwise).

**Switching.** Same as the launcher's `launch()`: start the package's launcher intent with
`FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_RESET_TASK_IF_NEEDED`, which brings an existing task (including a
minimized DeX window) to the front, or starts the app if closed.

**Panel.** `TYPE_ACCESSIBILITY_OVERLAY` like the other sessions; centred horizontal row of app icons with
labels; a highlight slides to the selected tile and its icon grows; the bar fades and scales in and out. Icons from
`AppCatalog.loadIcon` and the shared icon cache. Many apps: show up to ~10, scrolling the row to keep the
selection visible.

## Constraints

- Tab S8 Ultra, One UI 8 / Android 16, DeX; no root. Keyboard: BT Corne (ZMK), Key Mapper evdev triggers.
- Injected `input keycombination` Alt+Tab does not reproduce real key behaviour; device tests need the user
  pressing real keys (or Key Mapper-free testing via broadcasts + a test hook).
- Don't use `uiautomator dump` while testing (suspends accessibility services); use screencap.
- Code style: self-documenting names, comments only for a non-obvious why.

## Left to the builder

Exact layout sizes and colours within the existing theme; how the MRU file is stored; whether to animate
the bar in; how many icons fit before scrolling.
