# Nightshade for Bedrock

A cheat client for your own worlds, for Minecraft Bedrock 1.26.60 on Windows (x64), with 57 modules. It is a DLL mod for the LeviLamina loader.

**Open the menu: Right Ctrl or Insert.** Click a tile to switch it on. The sliders on a tile, or a right click, open its settings and key. Type to search and press Enter to switch the first result. Drag the top edge to move the window. **X** is X-Ray, and holding **C** zooms.

## Install
1. Install [LeviLauncher](https://github.com/LiteLDev/LeviLauncher) and, in it, Minecraft 1.26.60 with LeviLamina 26.60.14.
2. Put the `Nightshade` folder from the zip in that version's `mods` folder, so it holds `mods/Nightshade/Nightshade.dll` and `manifest.json`.
3. Start the game from LeviLauncher and open one of your own worlds. Turn on Cheats in the world's settings for the pranks that use commands.

## Only in worlds you host
World changes are made by the server inside your own game, which exists only while you host a world. On a server or world you join, everything is locked. Combat, ESP and Tracers only ever go for players, never mobs.

## Build
Push to the `nightshade-bedrock` branch: the workflow builds the DLL and puts it in `out/`. `tests/CoreTests.cpp` checks the menu and settings on any computer.

Icons: Lucide (ISC, see `licenses`). LeviLamina is LGPL-3.0.
