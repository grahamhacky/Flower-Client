# Nightshade

A cheat client for your own worlds for Minecraft 1.21.11 (Fabric), with 49 modules.

**Open the menu: Right Ctrl.** Click a tile to switch it on. The sliders on a tile, or a right click, open its settings and key. Type to search and press Enter to switch the first result. Drag the top edge to move the window. Settings are saved in `config/nightshade.json`.

**X-Ray: X.** Choose which blocks show with "Choose blocks" in its settings. It works with Minecraft's own renderer, and has a hook for Sodium.

| Combat | Movement | Visual | Player | World |
|---|---|---|---|---|
| Kill Aura | Sprint | ESP | God Mode | Scaffold |
| Trigger Bot | Speed | X-Ray, Tracers | No Hunger | Fast Break |
| Auto Clicker | Fly | Block Finder | Auto Totem | Fast Place |
| Aim Assist | High Jump | Fullbright | Auto Tool | Block Reach |
| Reach | Low Gravity | Zoom (hold C) | Chest Stealer | Game Speed |
| No Cooldown | Step | Target Panel | | |
| Velocity | Spider | Module List | | |
| | No Fall | | | |

## Playing with friends
Kill Aura, Trigger Bot, Aim Assist, ESP and Tracers work on players as well as mobs. Each has switches for Players, Hostile mobs, Neutral mobs and Animals.

The Troll section has pranks for friends in your world: pick who at the top (or Everyone), then press a tile. They do no damage, lose no items, and undo when switched off.

## Only in worlds you host
Everything works in your own world, alone or opened to LAN. On any server you join, everything is locked: the mod checks that this computer is running the world and that the connection never leaves the game (`Client.check`).
They never target pets, villagers or mobs with a name tag.

## Build
Needs Java 21 and Gradle 9.2.1: `gradle build`, then take `build/libs/nightshade-1.4.0+1.21.11.jar`.
Or push this folder to a GitHub repo: the included workflow builds the jar, then plays a test in the real game (`src/main/java/dev/nightshade/dev/AutoTest.java`).
Put the jar in `.minecraft/mods` next to Fabric API.

Font: Figtree (SIL Open Font License). Icons: Lucide (ISC). Both licenses are included.
