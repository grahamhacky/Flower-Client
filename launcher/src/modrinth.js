'use strict';
/*
 * Modrinth: search mods, resource packs and shaders for the instance's game version, show a project's
 * details, and install (with required dependencies) into the instance's mods, resourcepacks or
 * shaderpacks folder. Everything installed here is tracked in mods/.flower-modrinth.json so the
 * launcher's own sync (Fabric API, performance mods, Flower) never touches it.
 */
const fs = require('fs');
const path = require('path');
const { getJson, download, sha1File } = require('./net');

const API = 'https://api.modrinth.com/v2';
const SORTS = new Set(['relevance', 'downloads', 'follows', 'newest', 'updated']);
/** What each project type needs: the folder it goes in and the loader its files are built for. */
const TYPES = {
  mod: { folder: 'mods', loaders: ['fabric'], facet: [['categories:fabric']] },
  resourcepack: { folder: 'resourcepacks', loaders: ['minecraft'], facet: [] },
  shader: { folder: 'shaderpacks', loaders: ['iris'], facet: [] },
  modpack: { folder: '', loaders: ['fabric'], facet: [['categories:fabric']] },
};
const IRIS = 'YL57xq9U';
/** Handled elsewhere in the launcher: base requirement + the Performance toggles + Flower itself. */
const MANAGED = new Set([
  'fabric-api', 'P7dR8mSH', 'sodium', 'AANobbMI', 'lithium', 'gvQqBUqZ', 'ferrite-core', 'uXXizFIs',
  'entityculling', 'NNAgCjsB', 'immediatelyfast', 'moreculling', 'badoptimizations', 'krypton', 'indium',
]);

function manifestPath(dir) { return path.join(dir, 'mods', '.flower-modrinth.json'); }
function readManifest(dir) { try { return JSON.parse(fs.readFileSync(manifestPath(dir), 'utf8')); } catch { return {}; } }
function writeManifest(dir, m) {
  fs.mkdirSync(path.dirname(manifestPath(dir)), { recursive: true });
  fs.writeFileSync(manifestPath(dir), JSON.stringify(m, null, 2));
}
const fileOf = (dir, e) => path.join(dir, e.folder || 'mods', e.filename);

/** Drop entries whose file the user deleted by hand. */
function installed(dir) {
  const m = readManifest(dir);
  let changed = false;
  for (const [id, e] of Object.entries(m)) if (!fs.existsSync(fileOf(dir, e))) { delete m[id]; changed = true; }
  if (changed) writeManifest(dir, m);
  return m;
}

const typeOf = (t) => (TYPES[t] ? t : 'mod');

async function search(dir, mcVersion, { query = '', sort = 'relevance', offset = 0, limit = 20, type = 'mod', category = '' } = {}) {
  type = typeOf(type);
  const facets = [[`project_type:${type}`], ...TYPES[type].facet, [`versions:${mcVersion}`]];
  if (category) facets.push([`categories:${category}`]);
  const index = SORTS.has(sort) ? sort : 'relevance';
  const url = `${API}/search?query=${encodeURIComponent(query)}&facets=${encodeURIComponent(JSON.stringify(facets))}&index=${index}&offset=${Math.max(0, offset | 0)}&limit=${Math.min(50, limit | 0 || 20)}`;
  const res = await getJson(url);
  const have = installed(dir);
  return {
    total: res.total_hits || 0,
    offset: res.offset || 0,
    hits: (res.hits || []).map((h) => ({
      id: h.project_id, slug: h.slug, type, title: h.title, author: h.author, description: h.description,
      icon: h.icon_url || null, banner: h.featured_gallery || (h.gallery && h.gallery[0]) || null, color: h.color || null,
      downloads: h.downloads || 0, follows: h.follows || 0, updated: h.date_modified,
      categories: (h.categories || []).filter((c) => !['fabric', 'forge', 'quilt', 'neoforge', 'minecraft', 'iris', 'optifine'].includes(c)).slice(0, 3),
      installed: !!have[h.project_id], managed: MANAGED.has(h.project_id) || MANAGED.has(h.slug),
    })),
  };
}

let catCache = null;
async function categories(type) {
  type = typeOf(type);
  if (!catCache) catCache = await getJson(`${API}/tag/category`);
  return catCache.filter((c) => c.project_type === type && c.header !== 'resolutions' && c.header !== 'performance impact').map((c) => c.name).sort();
}

async function versionsFor(projectId, mcVersion, type) {
  const q = `loaders=${encodeURIComponent(JSON.stringify(TYPES[typeOf(type)].loaders))}&game_versions=${encodeURIComponent(JSON.stringify([mcVersion]))}`;
  return getJson(`${API}/project/${encodeURIComponent(projectId)}/version?${q}`);
}

/** Everything the details sheet shows. */
async function project(dir, mcVersion, id) {
  const p = await getJson(`${API}/project/${encodeURIComponent(id)}`);
  const type = typeOf(p.project_type);
  let vs = [];
  try { vs = await versionsFor(p.id, mcVersion, type); } catch { vs = []; }
  const have = installed(dir)[p.id];
  return {
    id: p.id, slug: p.slug, type, title: p.title, description: p.description, body: String(p.body || '').slice(0, 20000),
    icon: p.icon_url || null, color: p.color || null,
    gallery: (p.gallery || []).sort((a, b) => (b.featured - a.featured) || (a.ordering - b.ordering)).slice(0, 8).map((g) => ({ url: g.url, title: g.title || '' })),
    downloads: p.downloads || 0, follows: p.followers || 0, updated: p.updated, license: p.license && (p.license.name || p.license.id),
    categories: p.categories || [], clientSide: p.client_side,
    links: { source: p.source_url || null, issues: p.issues_url || null, wiki: p.wiki_url || null, discord: p.discord_url || null, page: `https://modrinth.com/${type}/${p.slug}` },
    versions: vs.slice(0, 12).map((v) => ({ id: v.id, name: v.name, number: v.version_number, kind: v.version_type, date: v.date_published, downloads: v.downloads })),
    installed: have ? { versionId: have.versionId, version: have.version } : null,
    managed: MANAGED.has(p.id) || MANAGED.has(p.slug),
  };
}

/**
 * Installs a project (a chosen version, or the newest release for this game version) and, for mods,
 * its required dependencies. Shaders bring Iris along, since nothing loads them without it.
 * Returns the titles installed in this call.
 */
async function install(dir, mcVersion, projectId, onProgress = () => {}, opts = {}) {
  const manifest = installed(dir);
  const done = [];
  const seen = new Set();

  async function one(id, isDependency, versionId) {
    if (seen.has(id) || MANAGED.has(id)) return;
    seen.add(id);
    const project = await getJson(`${API}/project/${encodeURIComponent(id)}`);
    if (MANAGED.has(project.slug)) return;
    const type = typeOf(project.project_type);
    if (type === 'modpack') throw new Error('Modpacks install into their own profile.');
    if (type === 'mod' && project.client_side === 'unsupported') {
      if (isDependency) return;
      throw new Error(`${project.title} only runs on servers, so it does nothing in your game.`);
    }
    const prev = manifest[project.id];
    let v;
    if (versionId) v = await getJson(`${API}/version/${encodeURIComponent(versionId)}`);
    else {
      const vs = await versionsFor(project.id, mcVersion, type);
      v = vs.find((x) => x.version_type === 'release') || vs.find((x) => x.version_type === 'beta') || vs[0];
    }
    if (!v) throw new Error(`${project.title} has no build for Minecraft ${mcVersion} yet.`);
    if (prev && prev.versionId === v.id && fs.existsSync(fileOf(dir, prev))) return;

    if (type === 'mod') {
      for (const dep of v.dependencies || []) {
        if (dep.dependency_type !== 'required') continue;
        let depId = dep.project_id;
        if (!depId && dep.version_id) depId = (await getJson(`${API}/version/${dep.version_id}`)).project_id;
        if (depId) await one(depId, true);
      }
    }
    if (type === 'shader' && !manifest[IRIS]) await one(IRIS, true);

    const f = v.files.find((x) => x.primary) || v.files[0];
    const folder = TYPES[type].folder;
    const dest = path.join(dir, folder, f.filename);
    if (!(fs.existsSync(dest) && (await sha1File(dest)) === f.hashes.sha1)) {
      onProgress({ id: project.id, title: project.title, pct: 0 });
      await download(f.url, dest, { sha1: f.hashes.sha1, onProgress: (p) => onProgress({ id: project.id, title: project.title, pct: p }) });
    }
    if (prev && prev.filename !== f.filename) await fs.promises.rm(fileOf(dir, prev), { force: true });
    manifest[project.id] = {
      title: project.title, slug: project.slug, icon: project.icon_url || null, type, folder,
      versionId: v.id, version: v.version_number, filename: f.filename, dependency: !!isDependency,
    };
    writeManifest(dir, manifest);
    done.push(project.title);
  }

  await one(projectId, false, opts.versionId);
  return done;
}

async function uninstall(dir, projectId) {
  const m = installed(dir);
  const e = m[projectId];
  if (!e) return false;
  await fs.promises.rm(fileOf(dir, e), { force: true });
  delete m[projectId];
  writeManifest(dir, m);
  return true;
}

module.exports = { search, install, uninstall, installed, project, categories, TYPES };
