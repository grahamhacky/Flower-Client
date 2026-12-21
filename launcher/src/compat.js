'use strict';
/*
 * Flower 3 only runs mods built for Minecraft 1.21.11. Before every launch this reads the
 * fabric.mod.json inside each jar in the instance's mods folder and moves any jar that isn't for
 * 1.21.11 (or isn't a Fabric mod at all) into mods/.not-for-1.21.11/, so it can't crash the game.
 * Nothing is deleted: putting a jar back is a drag and drop.
 */
const fs = require('fs');
const path = require('path');
const yauzl = require('yauzl');

const TARGET = '1.21.11';
const PARKED = '.not-for-1.21.11';

/** Fabric's own reader accepts raw line breaks in strings, comments and trailing commas; JSON.parse doesn't. */
function parseLoose(text) {
  try { return JSON.parse(text); } catch { /* try the relaxed form */ }
  let out = '', inStr = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (inStr) {
      if (c === '\\') { out += c + (text[++i] || ''); continue; }
      if (c === '"') inStr = false;
      out += c < ' ' ? '\\u' + c.charCodeAt(0).toString(16).padStart(4, '0') : c;
    } else if (c === '"') { inStr = true; out += c; }
    else if (c === '/' && text[i + 1] === '/') { while (i < text.length && text[i] !== '\n') i++; }
    else if (c === '/' && text[i + 1] === '*') { i = text.indexOf('*/', i + 2) + 1 || text.length; }
    else if (c === ',' && /^\s*[}\]]/.test(text.slice(i + 1, i + 200))) { /* trailing comma */ }
    else out += c;
  }
  try { return JSON.parse(out); } catch { return null; }
}

function readModJson(jar) {
  return new Promise((resolve) => {
    yauzl.open(jar, { lazyEntries: true, autoClose: true }, (err, zip) => {
      if (err) return resolve({ error: 'not a valid jar' });
      let done = false;
      const finish = (v) => { if (!done) { done = true; try { zip.close(); } catch { /* closed */ } resolve(v); } };
      zip.on('entry', (e) => {
        if (e.fileName !== 'fabric.mod.json') return zip.readEntry();
        zip.openReadStream(e, (err2, stream) => {
          if (err2) return finish({ error: 'unreadable' });
          const chunks = [];
          stream.on('data', (c) => chunks.push(c));
          stream.on('end', () => {
            // null json = it is a Fabric mod but the file can't be read here: leave that call to Fabric.
            finish({ json: parseLoose(Buffer.concat(chunks).toString('utf8').replace(/^\uFEFF/, '')) });
          });
          stream.on('error', () => finish({ error: 'unreadable' }));
        });
      });
      zip.on('end', () => finish({ error: 'not a Fabric mod' }));
      zip.on('error', () => finish({ error: 'not a valid jar' }));
      zip.readEntry();
    });
  });
}

/* ---- a small Fabric version-range check (enough for what mods actually write) ---- */
function parse(v) {
  const m = String(v).trim().match(/^(\d+)(?:\.(\d+|x|\*))?(?:\.(\d+|x|\*))?/i);
  if (!m) return null;
  return [m[1], m[2], m[3]].map((p) => (p === undefined ? null : /^[x*]$/i.test(p) ? '*' : Number(p)));
}
function cmp(a, b) {
  for (let i = 0; i < 3; i++) {
    const x = a[i] == null ? 0 : a[i], y = b[i] == null ? 0 : b[i];
    if (x !== y) return x < y ? -1 : 1;
  }
  return 0;
}
const T = parse(TARGET);

function matchOne(pred) {
  pred = pred.trim();
  if (!pred || pred === '*') return true;
  const m = pred.match(/^(>=|<=|>|<|=|~|\^)?\s*(.+)$/);
  const op = m[1] || '', ver = m[2];
  const v = parse(ver);
  if (!v) return false;
  if (v.includes('*')) { // 1.21.x style
    for (let i = 0; i < 3; i++) if (v[i] !== '*' && v[i] != null && v[i] !== T[i]) return false;
    return true;
  }
  const c = cmp(T, v);
  switch (op) {
    case '>=': return c >= 0;
    case '<=': return c <= 0;
    case '>': return c > 0;
    case '<': return c < 0;
    case '~': return c >= 0 && T[0] === v[0] && (v[1] == null || T[1] === v[1]);
    case '^': return c >= 0 && T[0] === v[0];
    default: return c === 0; // exact ("1.21" means 1.21.0, as in Fabric)
  }
}

/** A Fabric "minecraft" dependency: a string (space = AND) or an array of them (OR). */
function allows(dep) {
  if (dep == null) return true;
  const any = Array.isArray(dep) ? dep : [dep];
  return any.some((d) => String(d).trim().split(/\s+/).every(matchOne));
}

/**
 * Checks every user-added jar in `modsDir` (Flower-managed files are skipped) and parks the ones
 * that aren't for 1.21.11. Returns [{ file, reason }] for what was moved.
 */
async function enforce(modsDir, managedFiles = []) {
  const keep = new Set(managedFiles);
  let files = [];
  try { files = fs.readdirSync(modsDir).filter((f) => f.endsWith('.jar') && !keep.has(f)); } catch { return []; }
  const moved = [];
  for (const f of files) {
    const res = await readModJson(path.join(modsDir, f));
    let reason = null;
    if (res.error) reason = res.error;
    else if (res.json) {
      const dep = res.json.depends && res.json.depends.minecraft;
      if (!allows(dep)) reason = `made for Minecraft ${Array.isArray(dep) ? dep.join(' or ') : dep}`;
    }
    if (!reason) continue;
    const dest = path.join(modsDir, PARKED);
    fs.mkdirSync(dest, { recursive: true });
    try { fs.renameSync(path.join(modsDir, f), path.join(dest, f)); moved.push({ file: f, reason }); } catch { /* in use; leave it */ }
  }
  return moved;
}

module.exports = { parseLoose, enforce, allows, readModJson, TARGET, PARKED };
