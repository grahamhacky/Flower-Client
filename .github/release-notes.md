## Flower 2.0.0

A rebuilt Flower: a new liquid glass look, and every Minecraft version now keeps its own mods, worlds and settings.

**Download:** run `Flower-Client-Setup-2.0.0.exe` below. Windows SmartScreen warns because the installer isn't signed: choose More info, then Run anyway. Flower 1.x updates itself to 2.0.

### Instances
- Each Minecraft version is its own instance with its own `mods`, `saves`, `config`, resource packs and screenshots, so switching versions can no longer mix mods up.
- Your worlds and settings move into the instance for the version you used last. The old shared mods folder is kept as `mods-before-2.0`, so nothing is deleted.
- Name instances, open any of their folders, or make a new one for any version from 1.16.5 to the newest release.

### Performance mods that keep up
- Every time you press Play, Flower asks Modrinth for the newest build of each performance mod for that exact version and swaps it in. Home and Mods show updates waiting and mods with no build yet.
- New Minecraft releases appear in the launcher without a launcher update.

### New look
- Liquid glass launcher with real refraction, three animated pixel scenes (Frozen Aurora, Sunset Lagoon, Cherry Dusk), a glass clarity slider and accent colors.
- In game on 26.x: a new glass title screen using the scene you picked, and the wardrobe uses it too.
- Wardrobe in the launcher shows your actual skin on a 3D model you can spin.
- Jump straight into a recent world from Home.

### Fixes
- Crashes now show the reason in plain words, a hint (for example the AirPods sound crash), the last lines of the log, and a saved report. 1.x hid crashes that happened after the game had started.
- Java 25 no longer gets the obsolete `-XX:+ZGenerational` flag on PCs with lots of memory.
- The cosmetics key moved from O to K, because O opens the friends list in Minecraft 26.3 and newer.
