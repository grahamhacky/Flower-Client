/* CI: lays out mod/run for one benchmark setup. node ci/bench-setup.js <old|new> <old|new|none|new-xxx> [extra slugs] */
const Module = require('module'), path = require('path'), fs = require('fs'), os = require('os'), cp = require('child_process');
const load = Module._load, root = path.join(__dirname, '..');
Module._load = function (r, ...a) { return r === 'electron' ? { app: { getPath: () => os.tmpdir(), getAppPath: () => path.join(root, 'launcher') }, safeStorage: {} } : load.call(this, r, ...a); };
const [, , opt, modset, ...extra] = process.argv, run = path.join(root, 'mod', 'run');
const now = require(path.join(root, 'launcher/src/presets')), mods = require(path.join(root, 'launcher/src/mods'));
const { getJson, download } = require(path.join(root, 'launcher/src/net'));
(async () => {
  const f = path.join(os.tmpdir(), 'old-presets.js'); fs.writeFileSync(f, cp.execSync('git show e64ac00:launcher/src/presets.js', { cwd: root }));
  const old = require(f);
  fs.mkdirSync(run, { recursive: true });
  fs.rmSync(path.join(run, 'mods'), { recursive: true, force: true }); fs.rmSync(path.join(run, 'config'), { recursive: true, force: true });
  // an existing player's settings file, as the game itself saves it
  fs.writeFileSync(path.join(run, 'options.txt'), 'version:4671\nao:true\ncutoutLeaves:true\nimprovedTransparency:false\ngraphicsPreset:"fancy"\nrenderClouds:"true"\ncloudRange:128\nweatherRadius:10\nchunkSectionFadeInTime:0.75\ntextureFiltering:1\nvignette:true\nenableVsync:true\nmaxFps:120\nguiScale:2\npauseOnLostFocus:false\nonboardAccessibility:false\ntutorialStep:none\nnarrator:0\njoinedFirstServer:true\nskipMultiplayerWarning:true\nfullscreen:false\n');
  if (opt === 'oldcustom') fs.writeFileSync(path.join(run, 'options.txt'), fs.readFileSync(path.join(run, 'options.txt'), 'utf8').replace('"fancy"', '"custom"'));
  if (opt.endsWith('fresh')) fs.rmSync(path.join(run, 'options.txt'));
  (opt.startsWith('old') ? old : now).writeOptions(run, (opt.startsWith('old') ? old : now).PRESETS.potato.options);
  fs.appendFileSync(path.join(run, 'options.txt'), 'soundCategory_master:0.0\nonboardAccessibility:false\ntutorialStep:none\nguiScale:2\n');
  const perf = modset === 'none' ? {} : modset.startsWith('old') ? old.PRESETS.potato.perf : { ...now.PRESETS.potato.perf };
  if (modset.includes('-')) for (const x of modset.split('+')[0].split('-no-').slice(1)) perf[x] = false;
  const w = await mods.syncMods(run, '1.21.11', perf, () => {});
  for (const s of extra) { const v = (await getJson(`https://api.modrinth.com/v2/project/${s}/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%221.21.11%22%5D`))[0]; await download(v.files[0].url, path.join(run, 'mods', v.files[0].filename), {}); }
  for (const j of fs.readdirSync(path.join(run, 'mods'))) if (/^(fabric-api|flowerclient)/.test(j)) fs.rmSync(path.join(run, 'mods', j));
  console.log('[bench] mods', fs.readdirSync(path.join(run, 'mods')).filter((x) => x.endsWith('.jar')).join(' '), w.filter((x) => !/^Flower isn't/.test(x)).join(' '));
})().catch((e) => { console.error(e); process.exit(1); });
