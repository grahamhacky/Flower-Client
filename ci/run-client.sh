#!/usr/bin/env bash
# Starts Minecraft 1.21.11 with Flower under a virtual display and takes screenshots of the menus and the HUD.
set -u
cd "$(dirname "$0")/../mod"
OUT="$PWD/../shots"; mkdir -p "$OUT" run
printf 'guiScale:2\nonboardAccessibility:false\ntutorialStep:none\nnarrator:0\njoinedFirstServer:true\nskipMultiplayerWarning:true\nfullscreen:false\nrenderDistance:6\nsoundCategory_master:0.0\n' > run/options.txt
export DISPLAY=:99
Xvfb :99 -screen 0 1280x720x24 >/dev/null 2>&1 &
sleep 2
# Minecraft's own screenshot key: the X root window reads back black for GL windows under Xvfb.
shot() {
  xdotool key F2; sleep 2
  local f; f=$(ls -t run/screenshots/*.png 2>/dev/null | head -1)
  [ -n "$f" ] && mv "$f" "$OUT/$1.png" && echo "shot $1" || echo "no shot $1"
}
focus() { WID=$(xdotool search --name "Minecraft" | head -1); [ -n "$WID" ] && xdotool windowactivate --sync "$WID" windowmove "$WID" 0 0 2>/dev/null; }
wait_log() { for i in $(seq 1 ${2:-240}); do grep -q "$1" "$3" 2>/dev/null && return 0; sleep 1; done; return 1; }

# ---- run 1: title screen, Flower menu, wardrobe
gradle runClient --no-daemon > "$OUT/run1.log" 2>&1 &
P=$!
wait_log "Sound engine started\|Created: .*minecraft:textures/atlas" 300 "$OUT/run1.log"
sleep 25; focus; sleep 2
shot 01-title
sleep 3; shot 02-title-b
xdotool key Shift_R; sleep 3; shot 03-menu
xdotool mousemove 520 330; sleep 1; shot 04-menu-hover
xdotool key Escape; sleep 2
xdotool key k; sleep 4; shot 05-wardrobe
xdotool key Escape; sleep 2
pkill -f 'net.fabricmc.devlaunchinjector\|KnotClient' ; sleep 3; kill $P 2>/dev/null; wait $P 2>/dev/null
grep -n "Exception\|ERROR\|Mixin" "$OUT/run1.log" | grep -iv "realms\|telemetry\|narrator" | head -40 > "$OUT/run1-errors.txt"

# ---- run 2: straight into a pre-generated world for the HUD and the pause menu
if [ -d "$PWD/../world" ]; then
  mkdir -p run/saves && cp -r "$PWD/../world" run/saves/flowertest
  gradle runClient --no-daemon --args="--quickPlaySingleplayer flowertest" > "$OUT/run2.log" 2>&1 &
  P=$!
  wait_log "Loaded [0-9]* advancements\|joined the game\|Preparing spawn area\|Time elapsed" 400 "$OUT/run2.log"
  sleep 40; focus; sleep 2
  shot 06-hud
  xdotool keydown w; sleep 2; xdotool mousedown 1; sleep 0.3; xdotool mouseup 1; sleep 0.2; xdotool mousedown 1; sleep 0.2; shot 07-hud-keys; xdotool mouseup 1; xdotool keyup w
  xdotool key Shift_R; sleep 3; shot 08-menu-ingame
  xdotool key Escape; sleep 2
  xdotool key Escape; sleep 3; shot 09-pause
  xdotool key Escape; sleep 2
  xdotool key F5; sleep 3; shot 10-third-person
  xdotool key k; sleep 4; shot 11-wardrobe-ingame
  xdotool key Escape; sleep 1
  pkill -f 'net.fabricmc.devlaunchinjector\|KnotClient'; sleep 3; kill $P 2>/dev/null; wait $P 2>/dev/null
  grep -n "Exception\|ERROR" "$OUT/run2.log" | grep -iv "realms\|telemetry\|narrator" | head -40 > "$OUT/run2-errors.txt"
fi
ls -la "$OUT"
