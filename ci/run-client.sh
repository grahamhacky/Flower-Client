#!/usr/bin/env bash
# Starts Minecraft 1.21.11 with Flower under a virtual display. The mod's CI-only autotest walks through
# the menus and the HUD, saving a screenshot of each into run/screenshots, then quits.
set -u
cd "$(dirname "$0")/../mod"
OUT="$PWD/../shots"; mkdir -p "$OUT" run
printf 'guiScale:2\npauseOnLostFocus:false\nonboardAccessibility:false\ntutorialStep:none\nnarrator:0\njoinedFirstServer:true\nskipMultiplayerWarning:true\nfullscreen:false\nrenderDistance:6\nsoundCategory_master:0.0\n' > run/options.txt
mkdir -p run/config/flowerclient
echo '{"fps":{"enabled":true,"color":"#ff7aa8","scale":1.0,"back":72,"mono":true,"key":0,"ax":0.0,"ay":0.0,"ox":4.0,"oy":21.0},"ping":{"enabled":true,"color":"#8fe09a","scale":1.0,"back":40,"mono":true,"key":0,"ax":0.5,"ay":1.0,"ox":0.0,"oy":-60.0},"cps":{"enabled":false,"color":"#ff7aa8","scale":1.0,"back":72,"mono":true,"key":0}}' > run/config/flowerclient/modules.json
# somewhere to continue from: a world, and a server joined longer ago
[ -d "$PWD/../world" ] && mkdir -p run/saves && cp -r "$PWD/../world" run/saves/flowertest && convert src/main/resources/assets/flowerclient/textures/gui/scene.png -gravity center -crop 810x810+300+0 +repage -resize '64x64!' run/saves/flowertest/icon.png
echo '{"t":1000,"place":"play.example.net","kind":"server"}' > run/config/flowerclient/places.jsonl
export DISPLAY=:99
Xvfb :99 -screen 0 1280x720x24 >/dev/null 2>&1 &
sleep 2

FLOWER_AUTOTEST=title timeout 600 gradle runClient --no-daemon > "$OUT/run1.log" 2>&1
grep -a "flower-autotest" "$OUT/run1.log"

if [ -d "$PWD/../world" ]; then
  rm -rf run/saves; mkdir -p run/saves && cp -r "$PWD/../world" run/saves/flowertest
  FLOWER_AUTOTEST=world timeout 600 gradle runClient --no-daemon --args="--quickPlaySingleplayer flowertest" > "$OUT/run2.log" 2>&1
  grep -a "flower-autotest" "$OUT/run2.log"
fi
# again with the performance mods the launcher installs, straight from Modrinth
if [ -d run-mods ] && [ -d run/saves/flowertest ]; then
  mkdir -p perf && mv run/screenshots/*.png "$OUT/" 2>/dev/null
  mv run-mods run/mods && rm -f run/mods/fabric-api*.jar
  FLOWER_AUTOTEST=world timeout 600 gradle runClient --no-daemon --args="--quickPlaySingleplayer flowertest" > "$OUT/run3.log" 2>&1
  grep -a "flower-autotest" "$OUT/run3.log"
  mkdir -p "$OUT/perf"; mv run/screenshots/*.png "$OUT/perf/" 2>/dev/null
fi
cp run/screenshots/*.png "$OUT/" 2>/dev/null
for f in run1 run2 run3; do [ -f "$OUT/$f.log" ] && grep -an "Exception\|ERROR\|Caused by" "$OUT/$f.log" | grep -iv "realms\|narrator\|flite\|OpenAL\|SoundSystem\|ALSA" | cut -c1-400 | head -40 > "$OUT/$f-errors.txt"; done
ls -la "$OUT"
