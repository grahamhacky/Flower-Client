#!/usr/bin/env bash
# Plays the mod's own test in a real Minecraft 1.21.11 world on a virtual display: once plain, once with Sodium.
set -u
cd "$(dirname "$0")/.."; OUT="$PWD/out"; mkdir -p "$OUT" run
export DISPLAY=:99; Xvfb :99 -screen 0 1280x720x24 >/dev/null 2>&1 & 
sleep 2; export DISPLAY=:99
play() {
  rm -rf run/saves run/screenshots run/config/nightshade.json; mkdir -p run/saves "$OUT/$1"; cp -r world run/saves/test
  printf 'guiScale:2\npauseOnLostFocus:false\nonboardAccessibility:false\ntutorialStep:none\nnarrator:0\nfullscreen:false\nrenderDistance:6\nsoundCategory_master:0.0\n' > run/options.txt
  NS_AUTOTEST=world timeout 900 gradle runClient --no-daemon --args="--quickPlaySingleplayer test" > "$OUT/$1/run.log" 2>&1
  cp run/screenshots/*.png "$OUT/$1/" 2>/dev/null
  tail -c 400000 "$OUT/$1/run.log" > t && mv t "$OUT/$1/run.log"
  grep -a "nightshade-test" "$OUT/$1/run.log"
  grep -aq "\[nightshade-test\] DONE fails=0" "$OUT/$1/run.log"
}
play plain; A=$?
mkdir -p run/mods
curl -fsSL "https://api.modrinth.com/v2/project/sodium/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%221.21.11%22%5D" | jq -r '.[0].files[0].url' | xargs curl -fsSL -o run/mods/sodium.jar
play sodium; B=$?
echo "plain=$A sodium=$B" | tee "$OUT/result.txt"
[ $A = 0 ] && [ $B = 0 ]
