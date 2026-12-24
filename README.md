# Nightshade

A singleplayer cheat client for Minecraft 1.21.11 (Fabric), with 33 modules.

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

## Singleplayer only
Modules run only in a world on your own computer that isn't opened to LAN. Reach, flight, god mode and the like are changes made by that world's own server, so there is nothing for them to act on elsewhere.
Combat modules never target pets, villagers or mobs with a name tag.

## Build
Needs Java 21 and Gradle 9.2.1: `gradle build`, then take `build/libs/nightshade-1.3.0+1.21.11.jar`.
Or push this folder to a GitHub repo: the included workflow builds the jar, then plays a test in the real game (`src/main/java/dev/nightshade/dev/AutoTest.java`).
Put the jar in `.minecraft/mods` next to Fabric API.

Font: Figtree (SIL Open Font License). Icons: Lucide (ISC). Both licenses are included.
