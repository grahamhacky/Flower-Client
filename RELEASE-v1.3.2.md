# Flower Client v1.3.2

Fixes the top-left lockup on the title screen and makes the bundled typefaces load reliably.

## What changed

- The typefaces now load from inside a real render pass (the first screen or HUD frame) instead
  of during client startup. The startup attempt could fail while the game was still bringing its
  render pipeline up, which is why v1.3.1 sometimes showed the whole interface in Minecraft's
  pixel font.
- The title screen only draws the serif "Flower / client" lockup when the display typeface is
  actually loaded. If it is not, it uses the designed bitmap wordmark instead of stretching 9px
  pixel glyphs to display size, so the corner reads as a logo either way.
- "client" now sits on the wordmark's baseline instead of floating below and to the right of it.

## Install

Download `Flower-Client-Setup-1.3.2.exe` below and run it. Existing installs update themselves
from the app.
