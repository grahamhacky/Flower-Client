# Flower Client v1.3.1

Fixes the crash on launch introduced in v1.3.0: Minecraft opens and stays open.

## What was wrong

The loading screen drew its wordmark with the bundled typefaces during the very first
splash. That screen renders while the game is still bringing up its render pipeline, so the
text layer resolved to a shader program that did not exist yet. The render thread threw a
NullPointerException one second after the window appeared and took the client down with it.

## What changed

- The loading screen never draws text during the splash again. It uses the bundled bitmap
  wordmark until the client has started and the startup overlay is gone.
- The typefaces are no longer loaded on first use. They load once the client has started,
  and loading ends with a hidden test draw that renders and flushes a real glyph run - the
  exact operation that can fail. If it fails, all four typefaces are dropped and the
  vanilla font is used instead, so the interface keeps working in Minecraft's own typeface.
- Every text draw on the loading screen is guarded; on failure it falls back to the bitmap
  wordmark and never throws again.
- The font licence file moved out of `assets/flowerclient/font/`, so the resource loader no
  longer reports it as an invalid font path.

## Install

Download `Flower-Client-Setup-1.3.1.exe` below, run it, then launch Flower Client. Installs
that can start v1.3.0 update themselves; if yours crashes before the update banner appears,
install this build manually once and updates resume from there.
