# Frosted glass behind the launcher and notices

- **Why:** the user asked for blur behind the translucent launcher and notices. The Tab S8 Ultra on
  One UI 8 reports `Blur supported on device: false` (`adb shell wm disable-blur`), so Android's window
  blur (`FLAG_BLUR_BEHIND`, background blur) is unavailable.
- **How:** when the launcher or a notice opens, the accessibility service takes a screenshot
  (`takeScreenshot`, which needs `canTakeScreenshot` in the service config). On a background thread it
  copies the screenshot to software and halves it five times with bilinear filtering, a cheap blur.
  `FrostedBackdrop`, a drawable layered under each panel's background, draws that small image
  stretched back to screen size at the panel's on-screen position, fading in over 150 ms. The tint is
  70% Catppuccin base, so the frost shows through.
- **Launcher timing:** the screenshot is requested only after the launcher's first frame is drawn;
  requested earlier, it delayed that frame. Measured on the device, 10 openings each: median 33.5 ms
  with frost against 38 ms without, so no cost.
- **Limits:**
  - The frost is a snapshot: it doesn't follow things moving behind the panel.
  - Android allows about one screenshot a second. A second opening within that falls back to plain
    translucency.
  - The screenshot lives only in memory.
