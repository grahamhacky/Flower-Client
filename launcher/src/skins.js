'use strict';
const fs = require('fs');

const MCS = 'https://api.minecraftservices.com';

/** Reads a PNG's dimensions from its IHDR so we can reject non-skin images early. */
function pngSize(buf) {
  if (buf.length < 24 || buf.readUInt32BE(0) !== 0x89504e47) return null;
  return { w: buf.readUInt32BE(16), h: buf.readUInt32BE(20) };
}

function activeSkin(profile) {
  const skins = profile.skins || [];
  const a = skins.find((s) => s.state === 'ACTIVE') || skins[0];
  return a ? { url: a.url, variant: String(a.variant || 'CLASSIC').toLowerCase() } : { url: null, variant: 'classic' };
}

/** Fetches a skin texture and returns it as a data: URL (renderer CSP allows data:, not remote images). */
async function toDataUrl(url) {
  if (!url) return null;
  try {
    const r = await fetch(url);
    if (!r.ok) return null;
    const buf = Buffer.from(await r.arrayBuffer());
    return 'data:image/png;base64,' + buf.toString('base64');
  } catch { return null; }
}

async function current(token) {
  const r = await fetch(`${MCS}/minecraft/profile`, { headers: { Authorization: `Bearer ${token}` } });
  if (!r.ok) throw new Error(`Could not load your Minecraft profile (HTTP ${r.status}).`);
  const d = await r.json();
  const skin = activeSkin(d);
  return { name: d.name, id: d.id, ...skin, texture: await toDataUrl(skin.url) };
}

async function apply(token, filePath, variant) {
  const buf = await fs.promises.readFile(filePath);
  const size = pngSize(buf);
  if (!size) throw new Error('That file is not a PNG image.');
  if (size.w !== 64 || (size.h !== 64 && size.h !== 32)) {
    throw new Error(`A skin must be a 64x64 PNG (or legacy 64x32). This one is ${size.w}x${size.h}.`);
  }
  const fd = new FormData();
  fd.append('variant', variant === 'slim' ? 'slim' : 'classic');
  fd.append('file', new Blob([buf], { type: 'image/png' }), 'skin.png');
  const r = await fetch(`${MCS}/minecraft/profile/skins`, {
    method: 'POST', headers: { Authorization: `Bearer ${token}` }, body: fd,
  });
  if (!r.ok) {
    let t = ''; try { t = (await r.text()).slice(0, 160); } catch { /* ignore */ }
    throw new Error(`Skin upload failed (HTTP ${r.status})${t ? ': ' + t : ''}`);
  }
  const d = await r.json();
  const skin = activeSkin(d);
  return { name: d.name, id: d.id, ...skin, texture: await toDataUrl(skin.url) };
}

async function reset(token) {
  const r = await fetch(`${MCS}/minecraft/profile/skins/active`, {
    method: 'DELETE', headers: { Authorization: `Bearer ${token}` },
  });
  if (!r.ok) throw new Error(`Could not reset your skin (HTTP ${r.status}).`);
  return current(token);
}

module.exports = { current, apply, reset };
