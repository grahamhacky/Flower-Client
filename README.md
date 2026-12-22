# Flower Client

A PvP client for Minecraft **1.21.11** (Fabric). Frosted glass over an original Christmas scene.

| Part | What it is | Folder |
|---|---|---|
| **Launcher** | Electron app: Microsoft sign-in, Java and Fabric setup, profiles, Modrinth, gallery, server hosting | `launcher/` |
| **Mod** | Fabric client mod: PvP and HUD modules, menu, HUD editor, wardrobe | `mod/` |

[Download the latest installer](https://github.com/grahamhacky/Flower-Client/releases/latest). It isn't signed, so Windows SmartScreen warns the first time: More info, then Run anyway.

## Keys in game

| Key | Opens |
|---|---|
| Right Shift | Flower menu |
| K | Wardrobe |
| C (hold) | Zoom |

## Building

Needs JDK 21, Gradle 9.2+ and Node 22.

```bash
cd mod && gradle build          # mod/build/libs/flowerclient-<version>+1.21.11.jar
cd ../launcher && npm install
npm start                       # finds the jar in ../mod/build/libs
npm run dist                    # installer; copy the jar to resources/mods/ first
```

## How it's checked

Pushing a `v3-*` branch runs `.github/workflows/mod-check.yml`. It builds the mod, starts a real 1.21.11 client, plays through the modules with and without the performance mods, and runs the launcher's mod and modpack installers against Modrinth. Logs and screenshots go to the `ci-out` branch.

## Releasing

Set the version in `launcher/package.json` and `mod/gradle.properties`, update `.github/release-notes.md`, then run the **Build Flower Client** workflow on `main` with `publish` on.

## Adding a module

Add it to `mod/src/main/java/dev/flowerclient/hud/Modules.java`, then add the same id to `MODULES` in `launcher/src/mods.js` so the launcher can toggle it.

## Licenses

Commit Mono is under the SIL Open Font License 1.1 (`mod/src/main/resources/assets/flowerclient/font/commit-mono-license.txt`).
