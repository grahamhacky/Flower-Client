'use strict';
/* What Windows can do for the game: the fast graphics card on laptops that have two, and first turn on the processor. */
const os = require('os');
const { execFile } = require('child_process');

const KEY = 'HKCU\\Software\\Microsoft\\DirectX\\UserGpuPreferences';
const reg = (...a) => new Promise((done) => execFile('reg', a, { windowsHide: true, timeout: 5000 }, (e, out) => done(e ? null : String(out))));

/**
 * The same switch as Windows Settings > Display > Graphics > High performance, for Flower's own Java only.
 * A choice someone already made there is left alone; turning the setting off takes away only what Flower wrote.
 */
async function gpu(javaBin, on, platform = process.platform, run = reg) {
  if (platform !== 'win32' || !javaBin) return 'not needed';
  const now = await run('query', KEY, '/v', javaBin), m = now && /GpuPreference=(\d)/.exec(now);
  if (on) {
    if (m) return m[1] === '2' ? 'already fast' : 'your choice kept';
    return (await run('add', KEY, '/v', javaBin, '/t', 'REG_SZ', '/d', 'GpuPreference=2;', '/f')) === null ? 'failed' : 'set';
  }
  if (m && m[1] === '2') { await run('delete', KEY, '/v', javaBin, '/f'); return 'removed'; }
  return 'nothing to undo';
}

/** One step above normal, so a browser or a download in the background can't take the game's turn. */
function priority(pid) {
  if (process.platform !== 'win32' || !pid) return false;
  try { os.setPriority(pid, os.constants.priority.PRIORITY_ABOVE_NORMAL); return true; } catch { return false; }
}

module.exports = { gpu, priority };
