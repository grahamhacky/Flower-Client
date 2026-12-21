'use strict';
/* Asks a Minecraft server for its player count and measures the ping, the same way the game's server list does. */
const net = require('net');
const dns = require('dns').promises;

const varint = (n) => { const b = []; n >>>= 0; do { let x = n & 127; n >>>= 7; if (n) x |= 128; b.push(x); } while (n); return Buffer.from(b); };
const packet = (...parts) => { const b = Buffer.concat(parts); return Buffer.concat([varint(b.length), b]); };
function readVar(b, o) { let n = 0, s = 0, x; do { if (o >= b.length) return null; x = b[o++]; n |= (x & 127) << s; s += 7; if (s > 35) throw new Error('bad reply'); } while (x & 128); return [n >>> 0, o]; }

function parse(address) {
  const m = String(address || '').trim().match(/^(\[[0-9a-f:]+\]|[^:\s/]+)(?::(\d{1,5}))?$/i);
  if (!m) return null;
  const port = m[2] ? Number(m[2]) : 0;
  return port > 65535 ? null : { host: m[1].replace(/^\[|\]$/g, ''), port };
}

async function ping(address, timeout = 5000) {
  const a = parse(address);
  if (!a) throw new Error("That address doesn't look right.");
  let { host, port } = a;
  if (!port) {
    port = 25565;
    if (!net.isIP(host)) { try { const [r] = await dns.resolveSrv('_minecraft._tcp.' + host); if (r) { host = r.name; port = r.port; } } catch { /* no SRV record */ } }
  }
  return new Promise((ok, no) => {
    const sock = net.connect({ host, port });
    let buf = Buffer.alloc(0), info = null, sent = 0;
    const end = (e, v) => { clearTimeout(timer); sock.destroy(); e ? no(e) : ok(v); };
    const timer = setTimeout(() => (info ? end(null, { ...info, ms: null }) : end(new Error('No answer'))), timeout);
    sock.on('error', () => end(new Error('Offline')));
    sock.on('close', () => { if (!info) end(new Error('No answer')); });
    sock.on('connect', () => {
      const h = Buffer.from(a.host), p = Buffer.alloc(2);
      p.writeUInt16BE(port);
      sock.write(Buffer.concat([packet(varint(0), varint(774), varint(h.length), h, p, varint(1)), packet(varint(0))]));
    });
    sock.on('data', (d) => {
      try {
        buf = Buffer.concat([buf, d]);
        if (buf.length > 1 << 20) throw new Error('bad reply');
        for (;;) {
          const l = readVar(buf, 0);
          if (!l || buf.length < l[1] + l[0]) return;
          const body = buf.subarray(l[1], l[1] + l[0]);
          buf = buf.subarray(l[1] + l[0]);
          const id = readVar(body, 0);
          if (id[0] === 0 && !info) {
            const n = readVar(body, id[1]);
            const j = JSON.parse(body.subarray(n[1], n[1] + n[0]).toString('utf8'));
            info = { online: (j.players && j.players.online) || 0, max: (j.players && j.players.max) || 0 };
            sent = performance.now();
            sock.write(packet(varint(1), Buffer.alloc(8)));
          } else if (id[0] === 1 && info) return end(null, { ...info, ms: Math.max(1, Math.round(performance.now() - sent)) });
        }
      } catch { end(new Error("Didn't answer like a Minecraft server")); }
    });
  });
}

module.exports = { ping, parse };
