#!/usr/bin/env bash
# Starts Minecraft 1.21.11 with Flower under a virtual display. The mod's CI-only autotest walks through
# the menus and the HUD, saving a screenshot of each into run/screenshots, then quits.
set -u
cd "$(dirname "$0")/../mod"
OUT="$PWD/../shots"; mkdir -p "$OUT" run
printf 'guiScale:2\npauseOnLostFocus:false\nonboardAccessibility:false\ntutorialStep:none\nnarrator:0\njoinedFirstServer:true\nskipMultiplayerWarning:true\nfullscreen:false\nrenderDistance:6\nsoundCategory_master:0.0\n' > run/options.txt
mkdir -p run/config/flowerclient
echo '{"look":32,"coords":{"enabled":true,"color":"#ffd27a","scale":1.0,"back":64,"mono":true,"key":0,"ax":0.0,"ay":0.0,"ox":4.0,"oy":21.0},"clock":{"enabled":false,"color":"#ffd27a","scale":1.0,"back":64,"mono":true,"key":0},"ping":{"enabled":true,"color":"#8fe09a","scale":1.0,"back":40,"mono":true,"key":0,"ax":0.5,"ay":1.0,"ox":0.0,"oy":-60.0},"cps":{"enabled":false,"color":"#ffd27a","scale":1.0,"back":64,"mono":true,"key":0}}' > run/config/flowerclient/modules.json
# somewhere to continue from: a world, and a server joined longer ago
[ -d "$PWD/../world" ] && mkdir -p run/saves && cp -r "$PWD/../world" run/saves/flowertest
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
  rm -rf run/mods && mv run-mods run/mods && rm -f run/mods/fabric-api*.jar run/mods/flowerclient*.jar  # Minecraft has made its own empty mods folder by now
  # like a new player: Nocturne on, written by the launcher before Minecraft has ever saved its own list of packs
  sed -i 's/^renderDistance:.*/renderDistance:5/; /^resourcePacks:/d; /^incompatibleResourcePacks:/d' run/options.txt
  node -e "const M=require('module'),l=M._load;M._load=function(r,...a){return r==='electron'?{app:{getPath:()=>'/tmp',getAppPath:()=>'$PWD/../launcher'},safeStorage:{}}:l.call(this,r,...a)};console.log('[flower-autotest] nocturne',require('$PWD/../launcher/src/packs').place(['$PWD/run'],''))"
  FLOWER_AUTOTEST=world timeout 600 gradle runClient --no-daemon --args="--quickPlaySingleplayer flowertest" > "$OUT/run3.log" 2>&1
  grep -a "flower-autotest" "$OUT/run3.log"
  for m in sodium skyboxify yet_another_config_lib_v3; do grep -aqE -- "- $m [0-9]" "$OUT/run3.log" && echo "[flower-autotest] PASS $m is loaded" || echo "[flower-autotest] FAIL $m is not loaded"; done | tee -a "$OUT/run3.log"
  mkdir -p "$OUT/perf"; mv run/screenshots/*.png "$OUT/perf/" 2>/dev/null
fi
cp run/screenshots/*.png "$OUT/" 2>/dev/null
for f in run1 run2 run3; do [ -f "$OUT/$f.log" ] && grep -an "Exception\|ERROR\|Caused by" "$OUT/$f.log" | grep -iv "realms\|narrator\|flite\|OpenAL\|SoundSystem\|ALSA" | cut -c1-400 | head -40 > "$OUT/$f-errors.txt"; done
ls -la "$OUT"
