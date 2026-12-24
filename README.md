# Flower Client

A simple client for Minecraft **1.21.11** (Fabric), drawn around a living flower made of text characters.

| Part | What it is | Folder |
|---|---|---|
| **Launcher** | Electron app: Microsoft sign-in, Java and Fabric setup, profiles, Modrinth, gallery, server hosting | `launcher/` |
| **Mod** | Fabric client mod: potion timers, CPS, time, ping and coordinates, a menu to move and color them, wardrobe | `mod/` |

[Download the latest installer](https://github.com/grahamhacky/Flower-Client/releases/latest). It isn't signed, so Windows SmartScreen warns the first time: More info, then Run anyway.

## Keys in game

| Key | Opens |
|---|---|
| Right Shift | Flower menu |
| K | Wardrobe |

## Building

Needs JDK 21, Gradle 9.2+ and Node 22.

```bash
cd mod && gradle build          # mod/build/libs/flowerclient-<version>+1.21.11.jar
cd ../launcher && npm install
npm start                       # finds the jar in ../mod/build/libs
npm run dist                    # installer; copy the jar to resources/mods/ first
```

## How it's checked

Pushing a `v4-*` branch runs `.github/workflows/mod-check.yml`. It builds the mod, starts a real 1.21.11 client, plays through the menus and the HUD with and without the performance mods, and runs the launcher's mod and modpack installers against Modrinth. Logs and screenshots go to the `ci-out` branch.

## Releasing

Set the version in `launcher/package.json` and `mod/gradle.properties`, update `.github/release-notes.md`, then run the **Build Flower Client** workflow on `main` with `publish` on.

## Adding a module

Add it to `mod/src/main/java/dev/flowerclient/hud/Modules.java`, then add the same id to `MODULES` in `launcher/src/mods.js` so the launcher can toggle it.

## The flower

`launcher/renderer/bloom.js` and `mod/src/main/java/dev/flowerclient/ui/Bloom.java` hold the same maths. Change them together.

## Nocturne

`launcher/resources/packs` holds the texture pack that comes with Flower, and `launcher/src/packs.js` puts it in place. For a new version, swap the zip and change `FILE` and `VERSION` there. It's built on zegarn's PvP pack (CC BY-NC 4.0), so Flower has to stay free while it includes it.

## Licenses

JetBrains Mono is under the SIL Open Font License 1.1 (`mod/src/main/resources/assets/flowerclient/font/jetbrains-mono-license.txt`).
