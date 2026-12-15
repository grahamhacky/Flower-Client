'use strict';
/*
 * Bundled `bore` tunnel (https://github.com/ekzhang/bore).
 *
 * Gives a hosted server a public address with zero setup — no account, no router
 * config — by opening an outbound connection to the public bore.pub relay, which
 * works even behind carrier-grade NAT. The small Rust binary is downloaded once
 * on first use and cached; then `bore local <port> --to bore.pub` is run and its
 * assigned `bore.pub:<port>` address is parsed from the output.
 */
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, execFile } = require('child_process');
const { app } = require('electron');
const net = require('./net');

const RELAY = 'bore.pub';
const PINNED = 'v0.5.1';                 // fallback if the GitHub API can't be reached
const REPO = 'ekzhang/bore';

let proc = null;

/** Rust target triple + archive extension for the current platform. */
function target() {
  const a = process.arch === 'arm64' ? 'aarch64' : 'x86_64';
  if (process.platform === 'win32') return { triple: `${a}-pc-windows-msvc`, ext: 'zip', bin: 'bore.exe' };
  if (process.platform === 'darwin') return { triple: `${a}-apple-darwin`, ext: 'tar.gz', bin: 'bore' };
  return { triple: `${a}-unknown-linux-musl`, ext: 'tar.gz', bin: 'bore' };
}

function binDir() { return path.join(app.getPath('userData'), 'bin'); }
function binPath() { return path.join(binDir(), target().bin); }

/** Resolve the best download URL for the bore binary (latest release, pinned fallback). */
async function downloadUrl() {
  const t = target();
  const suffix = `-${t.triple}.${t.ext}`;
  try {
    const rel = await net.getJson(`https://api.github.com/repos/${REPO}/releases/latest`);
    const asset = (rel.assets || []).find((x) => x.name.endsWith(suffix));
    if (asset) return { url: asset.browser_download_url, name: asset.name };
    if (rel.tag_name) return { url: `https://github.com/${REPO}/releases/download/${rel.tag_name}/bore-${rel.tag_name}${suffix}`, name: `bore-${rel.tag_name}${suffix}` };
  } catch { /* offline or rate-limited — fall back to the pinned version */ }
  return { url: `https://github.com/${REPO}/releases/download/${PINNED}/bore-${PINNED}${suffix}`, name: `bore-${PINNED}${suffix}` };
}

function extract(archive, dest) {
  // Windows 10+, macOS and Linux all ship bsdtar, which unpacks .zip and .tar.gz alike.
  return new Promise((resolve, reject) => {
    execFile('tar', ['-xf', archive, '-C', dest], (err) => (err ? reject(new Error('Could not unpack the tunnel download. ' + err.message)) : resolve()));
  });
}

async function findBinary(root) {
  const want = target().bin;
  const walk = async (d) => {
    for (const e of await fs.promises.readdir(d, { withFileTypes: true })) {
      const p = path.join(d, e.name);
      if (e.isFile() && (e.name === want || e.name === 'bore' || e.name === 'bore.exe')) return p;
      if (e.isDirectory()) { const hit = await walk(p); if (hit) return hit; }
    }
    return null;
  };
  return walk(root);
}

/** Ensure the bore binary is present; download + unpack it on first use. Returns its path. */
async function ensureBinary(emit) {
  const final = binPath();
  if (fs.existsSync(final)) return final;
  await fs.promises.mkdir(binDir(), { recursive: true });
  const tmp = await fs.promises.mkdtemp(path.join(os.tmpdir(), 'flower-bore-'));
  try {
    const { url, name } = await downloadUrl();
    if (emit) emit('log', '[flower] Downloading tunnel helper (first time only)…');
    const archive = path.join(tmp, name);
    await net.download(url, archive, { onProgress: (p) => emit && emit('progress', p) });
    await extract(archive, tmp);
    const found = await findBinary(tmp);
    if (!found) throw new Error('Tunnel download did not contain the expected binary.');
    await fs.promises.copyFile(found, final);
    if (process.platform !== 'win32') await fs.promises.chmod(final, 0o755);
    return final;
  } finally {
    fs.promises.rm(tmp, { recursive: true, force: true }).catch(() => {});
  }
}

/**
 * Start a tunnel for `port`. Resolves with the public address once bore reports it,
 * rejects if bore exits or no address appears in time. Keeps running until stop().
 */
async function start(port, emit) {
  await stop();
  const bin = await ensureBinary(emit);
  if (emit) emit('log', '[flower] Opening a public tunnel via bore.pub…');
  return new Promise((resolve, reject) => {
    proc = spawn(bin, ['local', String(port), '--to', RELAY], { windowsHide: true });
    let settled = false;
    const timer = setTimeout(() => { if (!settled) { settled = true; stop(); reject(new Error('Tunnel did not come up in time.')); } }, 25000);

    const scan = (buf) => {
      const text = String(buf);
      if (emit) text.split(/\r?\n/).forEach((l) => l.trim() && emit('log', '[tunnel] ' + l.trim()));
      if (settled) return;
      let m = text.match(/listening at\s+(\S+?:\d+)/i);
      if (!m) { const r = text.match(/remote_port[=:\s]+(\d+)/i); if (r) m = [null, `${RELAY}:${r[1]}`]; }
      if (m) { settled = true; clearTimeout(timer); resolve(m[1]); }
    };
    proc.stdout.on('data', scan);
    proc.stderr.on('data', scan);
    proc.on('error', (e) => { if (!settled) { settled = true; clearTimeout(timer); reject(e); } });
    proc.on('close', (code) => {
      proc = null;
      if (!settled) { settled = true; clearTimeout(timer); reject(new Error(`Tunnel exited${code ? ` (code ${code})` : ''}.`)); }
    });
  });
}

function stop() {
  if (!proc) return Promise.resolve();
  const p = proc; proc = null;
  return new Promise((resolve) => {
    p.once('close', resolve);
    try { p.kill(); } catch { resolve(); }
    setTimeout(() => { try { p.kill('SIGKILL'); } catch { /* ignore */ } resolve(); }, 3000);
  });
}

function isRunning() { return !!proc; }

module.exports = { start, stop, isRunning, ensureBinary };
