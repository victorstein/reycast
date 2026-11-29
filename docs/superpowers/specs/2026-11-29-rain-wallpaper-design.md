# Rain over the desktop wallpaper

Short design, approved by the user after live sketches ("B · steady rain + splashes").

- **Layer:** a `RainView` over the whole desktop, between the system wallpaper and the dashboard
  cards.
- **Grid:** drops are drawn on an 8 px grid (370×231 cells on the 2960×1848 screen), the same pixel
  scale as the empty-day mug.
- **Drops:** about 220 per 370×231 grid, scaled by area. Each is 2 to 4 cells long, falls at about
  3.2 cells per frame (±30%), and slants 0.25 cells sideways per cell of fall. Colours are Catppuccin
  blue, lavender, sapphire and sky, each at 35 to 70% alpha.
- **Splashes:** each drop picks its landing row when it starts, in the lower 20% of the screen and
  biased toward the bottom edge (square root), so the rain reaches the bottom; the user found the first
  version, which landed most drops just past 60%, stopped too high. A splash is two lavender cells that
  spread and fade over 5 frames.
- **Cost:** 20 fps, only while the desktop is visible (`onVisibilityAggregated`). Measured on the
  device: median frame 7 ms, 90th percentile 16 ms.
- **Code:** the behaviour lives in `core/RainField` (unit tested: count, fall and slant, bounds,
  splash zone and lifetime). `RainView` only draws it.
- **Not included:** sound, a toggle, and weather-linked rain.
