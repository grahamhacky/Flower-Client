#!/usr/bin/env bash
# One benchmark job: runs each setup in turn, several times over, on the same machine. Lines on stdin: name | options | mods | extra mods | java flags | JAVA_HOME
cd "$(dirname "$0")/../mod"; OUT="$PWD/../bench-out"; mkdir -p "$OUT"
export DISPLAY=:98 LIBGL_ALWAYS_SOFTWARE=1 FLOWER_W=${FLOWER_W:-480} FLOWER_H=${FLOWER_H:-270}
Xvfb :98 -screen 0 1280x720x24 >/dev/null 2>&1 & sleep 2
mapfile -t L
for r in $(seq ${ROUNDS:-2}); do for l in "${L[@]}"; do
  IFS='|' read -r name o m x j h <<< "$l"; [ -z "$name" ] && continue; name=$(echo $name)
  echo "== $name" | tee -a "$OUT/$JOB.txt"
  node ../ci/bench-setup.js $o $m $x 2>&1 | tee -a "$OUT/$JOB.txt"
  rm -rf run/saves; mkdir -p run/saves; cp -r ../world run/saves/flowertest
  rm -rf src; if [ "$name" = before ]; then git -C .. checkout -q ${BASE:-513ec04} -- mod/src mod/build.gradle; else git -C .. checkout -q "$GITHUB_SHA" -- mod/src mod/build.gradle; fi
  h=$(echo $h); [ "$h" = JAVA25 ] && h=$JAVA_HOME_25_X64; FLOWER_JVM=$(echo $j) FLOWER_AUTOTEST=bench JAVA_HOME=${h:-$JAVA_HOME} timeout 400 gradle runClient --no-daemon --args="--quickPlaySingleplayer flowertest" > "$OUT/$JOB-$name-$r.log" 2>&1
  grep -ahoE "\[bench\].*" "$OUT/$JOB-$name-$r.log" | tee -a "$OUT/$JOB.txt"
  cp run/screenshots/bench.png "$OUT/$JOB-$name.png" 2>/dev/null
done; done
