# Flower Client v1.3.0

A visual and performance pass: the in-game interface now looks like the launcher, the auto-updater
can no longer hang, and there are four new HUD modules and five more performance mods.

## In-game UI

- **Real typefaces.** The HUD and every menu now use Inter (UI text) and Instrument Serif (the
  wordmark and headings), loaded through Minecraft's own TrueType pipeline. No more pixel font.
  Both families are bundled under the SIL OFL and fall back to the vanilla font if they cannot load.
- **Launcher-matched design system.** Same palette as the website (`#0B090C` surfaces, petal pink
  `#F4A6C0`, rose `#E85D8A`, mint `#9FD8B4`), hairline borders, soft shadows, rounded glass cards
  and generous spacing.
- **Right Shift menu rebuilt.** Serif wordmark header, segmented All / HUD / Utility filter, calm
  rows with switches and an on/off counter, smooth scrolling, keyboard chips in the footer and a
  fade-in. One click per row toggles the module.
- **HUD editor.** Floating toolbar with the reset action inside it, rounded selection outlines, live
  size chip while dragging and a "Esc to save" pill.
- **Title screen and loading screen** follow the same type and spacing.

## New modules

`FPS Graph`, `Memory`, `Health` (health, absorption and hunger with slim bars) and `Server Info`
(server name, players online, latency). They can be toggled in the launcher like the others.

## Performance

- HUD panels draw 410 fill quads per frame where they used to draw 680; the menu panel drops from
  1,696 to 87.
- Rounded corners are pre-computed once instead of costing a square root per row per frame.
- Coordinates are read every 5 ticks instead of every frame, potion rows every 10 ticks instead of
  three times per frame, and text widths are measured once per string.
- The bloom's 3D projection now runs at 20 Hz instead of every frame; the cached runs are simply
  redrawn in between.

## Launcher

- **Auto-updater fixed.** Checks, downloads and installs all have timeouts and always end in a
  visible state: download progress in the banner, a readable error with a Retry button, or
  "Restart & install". A failed or stalled download can no longer spin forever. Settings also has
  an Updates row with the current version and a manual check.
- **Five more performance mods:** ImmediatelyFast, More Culling, BadOptimizations, Krypton and
  Indium, all on by default where it makes sense, and included in the FPS presets (which now set
  every toggle and disable VSync).
- Managed mods are checked and downloaded four at a time, so launching is quicker.
- Fixed the 1.21 entry in the version list claiming Flower HUD support that the jar does not have.
