# Icon reference

The spool joined by its thread to an anchor: what the mod shows for a moment after an anchor is placed and links.
These pictures are a reference for drawing the mod's icon. They are not screenshots: each is the 30 rectangles that
`SpoolHud` draws for that sign, filled in on a transparent background, in the default colors of the Glow style.

| File ending | Size | What it is |
| --- | --- | --- |
| `-native.png` | 20 × 14 | The pixel grid as drawn at a GUI scale of 1 |
| `-16x.png` | 320 × 224 | The same, enlarged without smoothing |
| `-32x.png` | 640 × 448 | The same, larger |
| `-512-square.png` | 512 × 512 | The 16x picture in the middle of a square |

`anchor-left` is the sign as it appears with the spool in the bottom right corner of the screen, `anchor-right` its
mirror image for the bottom left corner. `anchor-left-512-square` is also the placeholder icon of the mod,
`src/main/resources/assets/tethercrumbs/icon.png`.

| Part | Color | Shaded |
| --- | --- | --- |
| Outline | `#15171C` | |
| Thread | `#28D7FF` | `#1A8BA5` |
| Anchor band and tip | `#FFC02E` | `#B28620` |
| Pole | `#4A505C` | |
| Spool flanges | `#D6DAE2` | `#95989E`, `#808287` |
