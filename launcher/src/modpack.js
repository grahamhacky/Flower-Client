'use strict';
/*
 * One-click modpacks. A Modrinth pack (.mrpack) is a zip with a list of files to download plus an
 * "overrides" folder. It installs into a profile of its own, so it can't disturb the others. Every
 * download is checked against the pack's checksum, and only the hosts Modrinth allows are used.
 */
const fs = require('fs');
const path = require('path');
const os = require('os');
const yauzl = require('yauzl');
const { getJson, download, sha1File } = require('./net');

const MC = '1.21.11';
const HOSTS = new Set(['cdn.modrinth.com', 'github.com', 'raw.githubusercontent.com', 'gitlab.com']);
const TYPE = { mods: 'mod', resourcepacks: 'resourcepack', shaderpacks: 'shader' };

/** Joins a path from a pack onto dir, refusing anything that would land outside it. */
function inside(dir, rel) {
  const r = String(rel).replace(/\\/g, '/');
  if (!r || r.startsWith('/') || /^[a-z]:/i.test(r) || r.includes('\0') || r.split('/').includes('..')) throw new Error(`This pack has an unsafe file path (${rel}), so it wasn't installed.`);
  return path.join(dir, r);
}

function openZip(file) { return new Promise((ok, no) => yauzl.open(file, { lazyEntries: true, autoClose: false }, (e, z) => (e ? no(new Error("That modpack file couldn't be opened.")) : ok(z)))); }
const stream = (zip, entry) => new Promise((ok, no) => zip.openReadStream(entry, (e, s) => (e ? no(e) : ok(s))));

async function entries(zip) {
  return new Promise((ok, no) => {
    const out = [];
    zip.on('entry', (e) => { out.push(e); zip.readEntry(); });
    zip.on('end', () => ok(out)); zip.on('error', no);
    zip.readEntry();
  });
}
async function text(zip, entry) { const s = await stream(zip, entry), c = []; for await (const b of s) c.push(b); return Buffer.concat(c).toString('utf8'); }

/** Reads and checks a pack before anything is written. */
function checkIndex(ix) {
  if (!ix || ix.formatVersion !== 1 || ix.game !== 'minecraft' || !Array.isArray(ix.files)) throw new Error("This isn't a Modrinth pack Flower can read.");
  const d = ix.dependencies || {};
  if (d.minecraft !== MC) throw new Error(`This pack is for Minecraft ${d.minecraft || 'another version'}. Flower only runs ${MC}.`);
  if (!d['fabric-loader']) throw new Error('This pack needs a different mod loader. Flower uses Fabric.');
  return ix.files.filter((f) => !(f.env && f.env.client === 'unsupported')).map((f) => {
    const url = (f.downloads || []).find((u) => { try { const x = new URL(u); return x.protocol === 'https:' && HOSTS.has(x.hostname); } catch { return false; } });
    if (!url || !f.hashes || !/^[0-9a-f]{40}$/i.test(f.hashes.sha1 || '')) throw new Error(`${path.basename(String(f.path))} has no download Flower can verify.`);
    return { path: f.path, url, sha1: f.hashes.sha1.toLowerCase(), size: f.fileSize || 0 };
  });
}

/** Unpacks an .mrpack into dir. Returns how many files it brought. */
async function unpack(file, dir, onProgress = () => {}) {
  const zip = await openZip(file);
  try {
    const all = await entries(zip);
    const ixe = all.find((e) => e.fileName === 'modrinth.index.json');
    if (!ixe) throw new Error("This isn't a Modrinth pack: its file list is missing.");
    const files = checkIndex(JSON.parse(await text(zip, ixe)));
    const jobs = files.map((f) => ({ ...f, dest: inside(dir, f.path) }));
    const over = all.filter((e) => /^(client-)?overrides\/./.test(e.fileName) && !e.fileName.endsWith('/')).map((e) => ({ e, dest: inside(dir, e.fileName.replace(/^(client-)?overrides\//, '')) }));
    if (over.reduce((n, o) => n + o.e.uncompressedSize, 0) > 2e9) throw new Error('This pack unpacks to more than 2 GB, so it was stopped.');

    let done = 0, next = 0;
    onProgress({ done, total: jobs.length });
    await Promise.all(Array.from({ length: Math.min(6, jobs.length) }, async () => {
      while (next < jobs.length) {
        const j = jobs[next++];
        if (!(fs.existsSync(j.dest) && (await sha1File(j.dest)) === j.sha1)) await download(j.url, j.dest, { sha1: j.sha1 });
        onProgress({ done: ++done, total: jobs.length });
      }
    }));
    // overrides first, client-overrides on top
    over.sort((a, b) => a.e.fileName.startsWith('client-') - b.e.fileName.startsWith('client-'));
    for (const o of over) {
      await fs.promises.mkdir(path.dirname(o.dest), { recursive: true });
      const s = await stream(zip, o.e);
      await require('stream/promises').pipeline(s, fs.createWriteStream(o.dest));
    }
    await register(dir, jobs);
    return jobs.length;
  } finally { zip.close(); }
}

/** Lists the pack's Modrinth files under "Added by you", so they can be updated or removed like any other. */
async function register(dir, jobs) {
  const got = jobs.map((j) => ({ j, m: j.url.match(/^https:\/\/cdn\.modrinth\.com\/data\/([A-Za-z0-9]{8})\/versions\/([A-Za-z0-9]{8})\//) })).filter((x) => x.m && TYPE[x.j.path.split('/')[0]]);
  if (!got.length) return;
  const info = {};
  try { for (const p of await getJson(`https://api.modrinth.com/v2/projects?ids=${encodeURIComponent(JSON.stringify(got.map((x) => x.m[1])))}`)) info[p.id] = p; } catch { /* names fall back to file names */ }
  const out = {};
  for (const { j, m } of got) {
    const folder = j.path.split('/')[0], p = info[m[1]] || {}, filename = path.basename(j.path);
    out[m[1]] = { title: p.title || filename.replace(/\.(jar|zip)$/, ''), slug: p.slug || '', icon: p.icon_url || null, type: TYPE[folder], folder, versionId: m[2], version: '', filename, dependency: false };
  }
  await fs.promises.mkdir(path.join(dir, 'mods'), { recursive: true });
  await fs.promises.writeFile(path.join(dir, 'mods', '.flower-modrinth.json'), JSON.stringify(out, null, 2));
}

/** Downloads the newest 1.21.11 Fabric build of a pack to a temp file. */
async function fetchPack(projectId, onProgress) {
  const q = `loaders=${encodeURIComponent('["fabric"]')}&game_versions=${encodeURIComponent(JSON.stringify([MC]))}`;
  const [p, vs] = await Promise.all([getJson(`https://api.modrinth.com/v2/project/${encodeURIComponent(projectId)}`), getJson(`https://api.modrinth.com/v2/project/${encodeURIComponent(projectId)}/version?${q}`)]);
  const v = vs.find((x) => x.version_type === 'release') || vs[0];
  if (!v) throw new Error(`${p.title} has no build for ${MC}.`);
  const f = v.files.find((x) => x.primary && /\.mrpack$/.test(x.filename)) || v.files.find((x) => /\.mrpack$/.test(x.filename));
  if (!f) throw new Error(`${p.title} has no pack file to install.`);
  const tmp = path.join(await fs.promises.mkdtemp(path.join(os.tmpdir(), 'flower-pack-')), 'pack.mrpack');
  await download(f.url, tmp, { sha1: f.hashes.sha1, onProgress });
  return { title: p.title, version: v.version_number, file: tmp };
}

module.exports = { fetchPack, unpack, checkIndex, inside };
