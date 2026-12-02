'use strict';
/*
 * Launcher update state machine.
 *
 * electron-updater is kept at arm's length: every path (check, download, install) has a
 * timeout and exactly one terminal event, so a stalled or failed download can never leave
 * the banner stuck on "Downloading update…" forever. Errors are always surfaced to the
 * renderer, which turns them into a message plus a retry button.
 *
 * createUpdater() takes its dependencies by parameter so the state machine can be unit
 * tested without Electron or a network connection.
 */

const CHECK_TIMEOUT = 25_000;          // no answer from the update server
const STALL_TIMEOUT = 60_000;          // no download progress
const HARD_DOWNLOAD_TIMEOUT = 20 * 60_000;

/** Turns an electron-updater error into something a player can read. */
function friendly(message) {
  const raw = String((message && message.message) || message || '').trim();
  if (!raw) return 'Something went wrong while updating.';
  if (/ERR_INTERNET_DISCONNECTED|ENOTFOUND|EAI_AGAIN|ERR_NAME_NOT_RESOLVED|ERR_CONNECTION/i.test(raw)) {
    return 'No internet connection. Check your network and try again.';
  }
  if (/ERR_UPDATER_(CHANNEL|LATEST)_FILE_NOT_FOUND|404|Cannot find latest\.yml/i.test(raw)) {
    return 'The update files are missing from the release. Try again later or reinstall Flower from the website.';
  }
  if (/ERR_UPDATER_INVALID_SIGNATURE|checksum|sha512/i.test(raw)) {
    return 'The downloaded update was damaged. Try again.';
  }
  if (/EACCES|EPERM|permission/i.test(raw)) {
    return 'Windows blocked the update. Reopen Flower with the same permissions you installed it with.';
  }
  const firstLine = raw.split(/\r?\n/)[0].replace(/^\w*Error:\s*/i, '');
  return firstLine.length > 200 ? firstLine.slice(0, 197) + '…' : firstLine;
}

function createUpdater({
  send = () => {},
  isPackaged = false,
  updater = null,
  log = () => {},
  clock = setTimeout,
  cancel = clearTimeout,
} = {}) {
  const state = { status: 'idle', version: '', percent: 0, error: '' };
  let wired = false;
  let inflight = null;
  let timer = null;

  const snapshot = () => ({ ...state, supported: !!(updater && isPackaged) });
  const emit = (channel, payload) => {
    try { send(channel, payload); } catch (e) { log(e); }
  };
  const set = (status, patch) => {
    state.status = status;
    if (patch) Object.assign(state, patch);
    log(`update: ${status}${state.version ? ' ' + state.version : ''}`);
    emit('update:state', snapshot());
  };
  const disarm = () => { if (timer) { cancel(timer); timer = null; } };
  const arm = (ms, onTimeout) => { disarm(); timer = clock(onTimeout, ms); };

  function fail(message) {
    disarm();
    inflight = null;
    const text = friendly(message);
    set('error', { error: text, percent: 0 });
    emit('update:error', { message: text });
  }

  function wire() {
    if (wired || !updater) return;
    wired = true;
    updater.autoDownload = false;
    updater.autoInstallOnAppQuit = true;
    updater.allowPrerelease = false;

    updater.on('checking-for-update', () => {
      set('checking', { error: '' });
      emit('update:checking', {});
    });
    updater.on('update-available', (info) => {
      disarm();
      set('available', { version: String((info && info.version) || ''), percent: 0, error: '' });
      emit('update:available', { version: state.version });
    });
    updater.on('update-not-available', (info) => {
      disarm();
      set('idle', { percent: 0, error: '' });
      emit('update:none', { version: String((info && info.version) || '') });
    });
    updater.on('download-progress', (p) => {
      const percent = Math.max(0, Math.min(100, Math.round(Number(p && p.percent) || 0)));
      set('downloading', { percent });
      emit('update:progress', { percent });
      arm(STALL_TIMEOUT, () => fail('The update download stalled. Check your connection and try again.'));
    });
    updater.on('update-downloaded', (info) => {
      disarm();
      inflight = null;
      set('ready', { version: String((info && info.version) || state.version), percent: 100, error: '' });
      emit('update:ready', { version: state.version });
    });
    updater.on('error', (e) => {
      // Errors while idle (a background re-check, for example) shouldn't nag the player.
      if (state.status === 'available' || state.status === 'downloading') fail(e);
      else log('update error: ' + friendly(e));
    });
  }

  async function check() {
    if (!updater || !isPackaged) {
      set('unsupported', { error: '' });
      return snapshot();
    }
    wire();
    if (inflight || state.status === 'downloading' || state.status === 'ready') return snapshot();

    set('checking', { error: '' });
    emit('update:checking', {});
    arm(CHECK_TIMEOUT, () => fail('The update server did not answer. Check your connection and try again.'));
    try {
      await updater.checkForUpdates();
      disarm();
      // Events normally set the next state; if none arrived, settle on "idle".
      if (state.status === 'checking') {
        set('idle', { percent: 0 });
        emit('update:none', { version: state.version });
      }
    } catch (e) {
      fail(e);
    }
    return snapshot();
  }

  async function download() {
    if (!updater) throw new Error('Updates are not available in this build.');
    if (state.status === 'ready') return snapshot();
    if (inflight) return inflight;

    if (state.status !== 'available') {
      await check();
      if (state.status !== 'available') {
        if (state.status === 'error') throw new Error(state.error);
        throw new Error('Flower is up to date.');
      }
    }

    set('downloading', { percent: 0, error: '' });
    emit('update:progress', { percent: 0 });
    arm(STALL_TIMEOUT, () => fail('The update download stalled. Check your connection and try again.'));

    const job = (async () => {
      const hardStop = clock(() => fail('The update download took too long and was cancelled.'), HARD_DOWNLOAD_TIMEOUT);
      try {
        await updater.downloadUpdate();
        // The 'update-downloaded' event normally lands first; this is the belt-and-braces path.
        if (state.status === 'downloading') {
          disarm();
          set('ready', { percent: 100, error: '' });
          emit('update:ready', { version: state.version });
        }
      } catch (e) {
        fail(e);
        throw new Error(friendly(e));
      } finally {
        cancel(hardStop);
        disarm();
        inflight = null;
      }
      return snapshot();
    })();

    inflight = job;
    return job;
  }

  function install() {
    if (!updater) throw new Error('Updates are not available in this build.');
    if (state.status !== 'ready') throw new Error('Download the update first.');
    // Let the IPC reply reach the renderer before the app restarts.
    setImmediate(() => {
      try { updater.quitAndInstall(false, true); }
      catch (e) { fail(e); }
    });
    return true;
  }

  function init() {
    if (!updater || !isPackaged) {
      set('unsupported');
      return snapshot();
    }
    wire();
    check().catch((e) => log(e));
    return snapshot();
  }

  return { init, check, download, install, snapshot, state };
}

module.exports = { createUpdater, friendly };
