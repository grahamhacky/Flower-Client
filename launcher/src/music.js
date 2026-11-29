'use strict';
const http = require('http');
const crypto = require('crypto');
const { shell } = require('electron');
const mods = require('./mods');

const PORT = 7700;
const REDIRECT = `http://127.0.0.1:${PORT}/callback`;
const SCOPE = 'user-read-currently-playing user-read-playback-state';

const b64url = (buf) => buf.toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');

/** What the renderer is allowed to see — never the tokens/keys themselves. */
function publicStatus(gameDir) {
  const m = mods.getMusic(gameDir);
  return {
    source: m.source || '',
    showLyrics: m.showLyrics !== false,
    spotifyConnected: !!m.spotifyRefresh,
    lastfmUser: m.lastfmUser || '',
    redirectUri: REDIRECT,
  };
}

/** Spotify Authorization-Code-with-PKCE via a one-shot loopback server. */
async function connectSpotify(gameDir, clientId) {
  clientId = String(clientId || '').trim();
  if (!clientId) throw new Error('Enter your Spotify app Client ID first.');

  const verifier = b64url(crypto.randomBytes(48));
  const challenge = b64url(crypto.createHash('sha256').update(verifier).digest());
  const authUrl = 'https://accounts.spotify.com/authorize?' + new URLSearchParams({
    response_type: 'code', client_id: clientId, redirect_uri: REDIRECT,
    code_challenge_method: 'S256', code_challenge: challenge, scope: SCOPE,
  }).toString();

  const code = await new Promise((resolve, reject) => {
    const server = http.createServer((req, res) => {
      if (!req.url.startsWith('/callback')) { res.writeHead(404); res.end(); return; }
      const u = new URL(req.url, REDIRECT);
      const c = u.searchParams.get('code');
      const err = u.searchParams.get('error');
      res.writeHead(200, { 'Content-Type': 'text/html' });
      res.end(`<html><body style="font-family:system-ui;background:#0e0a12;color:#f0e8ee;text-align:center;padding-top:80px">
        <h2 style="color:#e85d8a">Flower Client</h2><p>${c ? 'Spotify connected — you can close this tab.' : 'Connection cancelled.'}</p></body></html>`);
      server.close();
      if (c) resolve(c); else reject(new Error(err || 'cancelled'));
    });
    server.on('error', (e) => reject(new Error(e.code === 'EADDRINUSE' ? 'Port 7700 is in use — close the other app and retry.' : e.message)));
    server.listen(PORT, '127.0.0.1', () => shell.openExternal(authUrl));
    setTimeout(() => { try { server.close(); } catch { /* ignore */ } reject(new Error('Timed out waiting for Spotify.')); }, 180000);
  });

  const r = await fetch('https://accounts.spotify.com/api/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'authorization_code', code, redirect_uri: REDIRECT, client_id: clientId, code_verifier: verifier }),
  });
  if (!r.ok) throw new Error(`Spotify token exchange failed (${r.status}). Check the Client ID and that ${REDIRECT} is a Redirect URI in your Spotify app.`);
  const d = await r.json();
  if (!d.refresh_token) throw new Error('Spotify did not return a refresh token.');
  mods.setMusic(gameDir, { source: 'spotify', spotifyClientId: clientId, spotifyRefresh: d.refresh_token });
  return publicStatus(gameDir);
}

/** Last.fm — universal bridge for anything that scrobbles (Apple Music, YouTube Music, etc.). */
async function connectLastfm(gameDir, user, key) {
  user = String(user || '').trim();
  key = String(key || '').trim();
  if (!user || !key) throw new Error('Enter your Last.fm username and API key.');
  const r = await fetch(`https://ws.audioscrobbler.com/2.0/?method=user.getinfo&user=${encodeURIComponent(user)}&api_key=${encodeURIComponent(key)}&format=json`);
  const d = await r.json().catch(() => ({}));
  if (d.error) throw new Error(`Last.fm: ${d.message || 'invalid username or API key'}.`);
  mods.setMusic(gameDir, { source: 'lastfm', lastfmUser: user, lastfmKey: key });
  return publicStatus(gameDir);
}

function setShowLyrics(gameDir, on) { mods.setMusic(gameDir, { showLyrics: !!on }); return publicStatus(gameDir); }

function disconnect(gameDir) {
  mods.setMusic(gameDir, { source: '', spotifyClientId: '', spotifyRefresh: '', lastfmUser: '', lastfmKey: '' });
  return publicStatus(gameDir);
}

module.exports = { publicStatus, connectSpotify, connectLastfm, setShowLyrics, disconnect };
