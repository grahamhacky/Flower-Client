# Flower Client v1.3.3

Fixes the title-screen logo: it is centred over the menu and can no longer be clipped by the
top of the window.

## What changed

- The wordmark was positioned with a fixed offset above the menu. At high GUI scale the logical
  screen is short, so that offset pushed it off the top edge and the letters were cut in half.
  The header now measures the space that actually exists above the menu, shrinks the wordmark to
  fit it, and centres the "Flower / client" lockup over the menu column.
- "client" stays on the wordmark's baseline, so the lockup reads as one unit at any size.
- The bitmap wordmark fallback is centred the same way.

## Install

Download `Flower-Client-Setup-1.3.3.exe` below and run it. Existing installs update themselves
from the app.
