# Nightshade

A cheat client for your own worlds for Minecraft 1.21.11 (Fabric), with 68 modules.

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
Press "Open to friends" in the Troll section. It opens your world on port 25565 every time. Friends in your house join with this computer's address, and friends elsewhere join with your home IP once that port is forwarded to this computer on your router. They don't need the mod.

Kill Aura, Trigger Bot, Auto Clicker, Aim Assist, ESP, Tracers and the Target Panel only ever go for players, never mobs. "Picked in Troll only" limits them to the players picked at the top of the Troll section.

Pranks do no damage, lose no items, never change your world and undo when switched off.

## Only in worlds you host
Everything works in your own world, alone or opened to friends. On any server you join, everything is locked: the mod checks that this computer's game is running the world and that the connection never leaves it (`Client.check`).

## Build
Needs Java 21 and Gradle 9.2.1: `gradle build`, then take `build/libs/nightshade-1.5.0+1.21.11.jar`.
Or push this folder to a GitHub repo: the included workflow builds the jar, then plays a test in the real game (`src/main/java/dev/nightshade/dev/AutoTest.java`).
Put the jar in `.minecraft/mods` next to Fabric API.

Font: Figtree (SIL Open Font License). Icons: Lucide (ISC). Both licenses are included.
