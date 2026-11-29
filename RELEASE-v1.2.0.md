# Flower Client — v1.2.0 Discord announcement & patch notes

---

## Discord update message (copy–paste)

> # Flower Client v1.2.0 — Performance, Personalization & Music
>
> The biggest update yet. Tune your FPS in one click, make the game yours, and see your music right in game.
>
> **Performance**
> • **One-click FPS presets** — Potato, Balanced, Quality. Each sets your video options and performance mods for you.
> • **Benchmark my PC** — checks your CPU, GPU and RAM and recommends the right preset.
> • **Auto-tuned memory and Java flags** — Flower picks a sensible heap and GC flags from your system (toggle off to set them yourself).
>
> **Make it yours**
> • **Skin manager** — preview your current Java skin and change it right from the launcher.
> • **Tiny Tools** — shrink the item in your hand for a cleaner first-person view.
> • **Custom Sky** — tint the sky with a slow drifting aurora.
> • **Starfield** — drifting, twinkling stars across your screen.
>
> **Music (new)**
> • A **now-playing bar and synced lyrics** in game, toggled from the pause menu.
> • Connect **Spotify** for exact lyric sync, or **Last.fm** to bridge Apple Music, YouTube Music and anything else you scrobble. Lyrics come from LRCLIB.
>
> **Download:** run the latest Setup .exe below. The launcher auto-updates from here.
> Found a bug or have a request? Open a ticket.

---

## Patch notes — v1.2.0

**Performance**
- FPS presets (Potato / Balanced / Quality): each applies curated Minecraft video options (merged into options.txt, keybinds preserved) plus the matching performance-mod set.
- Benchmark my PC: detects CPU / GPU / RAM, runs a short CPU benchmark, and recommends a preset with one-click apply.
- Auto-tune memory and JVM: picks a heap size from system RAM and tiered Aikar G1 (or generational ZGC on large-RAM machines); editing RAM or flags by hand switches to manual.

**Personalization**
- Skin manager: preview the current Java skin, choose Classic or Slim, apply a 64x64 PNG, or reset to default — through the Minecraft services API.
- Tiny Tools: scales the first-person held item.
- Custom Sky: blends the client sky colour toward a slow drifting aurora (client-side only).
- Starfield: subtle drifting, twinkling stars drawn over the HUD.

**Music**
- In-game now-playing bar (equalizer, title/artist, progress) and synced lyrics (current and next line), toggled from the pause menu or the mods list.
- Sources: Spotify (OAuth, exact playback position) or Last.fm (universal — Apple Music, YouTube Music, anything that scrobbles). Synced lyrics from LRCLIB.
- Runs on a background thread, isolated so it can never affect game stability.

**Earlier in the 1.x line**
- Minecraft version selector (1.16.5 – 1.21.4) with per-version Fabric and performance mods.
