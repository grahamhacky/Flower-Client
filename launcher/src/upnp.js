'use strict';
/*
 * Tiny, dependency-free UPnP (Internet Gateway Device) client.
 *
 * Lets the launcher ask the home router to forward a port automatically, so a
 * hosted server is reachable from the internet without the user touching their
 * router or installing anything. Works only when the router has UPnP enabled
 * (most consumer routers do) and the connection isn't behind carrier-grade NAT.
 *
 * Flow: SSDP M-SEARCH to find the gateway → fetch its device description →
 * locate the WAN connection service → SOAP AddPortMapping / GetExternalIPAddress.
 */
const dgram = require('dgram');
const http = require('http');
const os = require('os');
const { URL } = require('url');

const SSDP_ADDR = '239.255.255.250';
const SSDP_PORT = 1900;
const WAN_TYPES = ['urn:schemas-upnp-org:service:WANIPConnection:1', 'urn:schemas-upnp-org:service:WANIPConnection:2', 'urn:schemas-upnp-org:service:WANPPPConnection:1'];

/** Best local IPv4 to hand the router as the mapping's internal client. */
function localAddress(preferSubnetOf) {
  const addrs = [];
  for (const list of Object.values(os.networkInterfaces())) {
    for (const i of list || []) if (i.family === 'IPv4' && !i.internal) addrs.push(i.address);
  }
  if (preferSubnetOf) {
    const want = preferSubnetOf.split('.').slice(0, 3).join('.');
    const match = addrs.find((a) => a.split('.').slice(0, 3).join('.') === want);
    if (match) return match;
  }
  return addrs[0] || '127.0.0.1';
}

/** SSDP-discover the first Internet Gateway Device on the LAN. */
function discoverLocation(timeout = 3000) {
  return new Promise((resolve, reject) => {
    const sock = dgram.createSocket({ type: 'udp4', reuseAddr: true });
    let done = false;
    const finish = (err, loc) => {
      if (done) return;
      done = true;
      try { sock.close(); } catch { /* ignore */ }
      err ? reject(err) : resolve(loc);
    };
    const msg = Buffer.from(
      'M-SEARCH * HTTP/1.1\r\n' +
      `HOST: ${SSDP_ADDR}:${SSDP_PORT}\r\n` +
      'MAN: "ssdp:discover"\r\n' +
      'MX: 2\r\n' +
      'ST: urn:schemas-upnp-org:device:InternetGatewayDevice:1\r\n\r\n'
    );
    sock.on('error', (e) => finish(e));
    sock.on('message', (buf) => {
      const text = buf.toString();
      if (!/InternetGatewayDevice|WANIPConnection|WANPPPConnection/i.test(text)) return;
      const m = text.match(/^LOCATION:\s*(\S+)/im);
      if (m) finish(null, m[1].trim());
    });
    sock.bind(() => { try { sock.setBroadcast(true); } catch { /* ignore */ } sock.send(msg, SSDP_PORT, SSDP_ADDR); });
    setTimeout(() => finish(new Error('No UPnP gateway responded. Your router may have UPnP turned off.')), timeout);
  });
}

function httpGet(urlStr, timeout = 4000) {
  return new Promise((resolve, reject) => {
    const req = http.get(urlStr, { timeout }, (res) => {
      let body = '';
      res.setEncoding('utf8');
      res.on('data', (c) => (body += c));
      res.on('end', () => resolve(body));
    });
    req.on('timeout', () => req.destroy(new Error('Gateway description request timed out.')));
    req.on('error', reject);
  });
}

/** Parse the device description XML to find the WAN service controlURL + type. */
function parseServices(xml, locationUrl) {
  const base = new URL(locationUrl);
  const blocks = xml.split(/<service>/i).slice(1);
  for (const want of WAN_TYPES) {
    for (const b of blocks) {
      const type = (b.match(/<serviceType>([^<]+)<\/serviceType>/i) || [])[1];
      if (!type || type.trim() !== want) continue;
      const ctrl = (b.match(/<controlURL>([^<]+)<\/controlURL>/i) || [])[1];
      if (!ctrl) continue;
      const controlUrl = new URL(ctrl.trim(), base).toString();
      return { serviceType: want, controlUrl };
    }
  }
  return null;
}

function soap(controlUrl, serviceType, action, args) {
  const u = new URL(controlUrl);
  const body =
    '<?xml version="1.0"?>\n' +
    '<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">' +
    '<s:Body>' +
    `<u:${action} xmlns:u="${serviceType}">` +
    args.map(([k, v]) => `<${k}>${v}</${k}>`).join('') +
    `</u:${action}></s:Body></s:Envelope>`;
  const payload = Buffer.from(body, 'utf8');
  return new Promise((resolve, reject) => {
    const req = http.request({
      host: u.hostname, port: u.port || 80, path: u.pathname + u.search, method: 'POST',
      timeout: 5000,
      headers: {
        'Content-Type': 'text/xml; charset="utf-8"',
        'Content-Length': payload.length,
        SOAPAction: `"${serviceType}#${action}"`,
        Connection: 'close',
      },
    }, (res) => {
      let data = '';
      res.setEncoding('utf8');
      res.on('data', (c) => (data += c));
      res.on('end', () => {
        if (res.statusCode >= 200 && res.statusCode < 300) return resolve(data);
        const err = (data.match(/<errorCode>([^<]+)<\/errorCode>/i) || [])[1];
        reject(new Error(`Router rejected ${action}${err ? ` (error ${err})` : ` (HTTP ${res.statusCode})`}.`));
      });
    });
    req.on('timeout', () => req.destroy(new Error(`${action} timed out.`)));
    req.on('error', reject);
    req.end(payload);
  });
}

async function gateway() {
  const location = await discoverLocation();
  const xml = await httpGet(location);
  const svc = parseServices(xml, location);
  if (!svc) throw new Error('Router advertised UPnP but exposed no WAN connection service.');
  return { ...svc, location };
}

/** Open `port` (TCP) on the router, pointing at this machine. Returns the external IP. */
async function openPort({ port, description = 'Flower Client', ttl = 0 }) {
  const gw = await gateway();
  const host = new URL(gw.location).hostname;
  const internal = localAddress(host);
  // Some routers reject a renewal that clashes with an existing entry; clear first.
  try { await soap(gw.controlUrl, gw.serviceType, 'DeletePortMapping', [['NewRemoteHost', ''], ['NewExternalPort', port], ['NewProtocol', 'TCP']]); } catch { /* fine if none */ }
  await soap(gw.controlUrl, gw.serviceType, 'AddPortMapping', [
    ['NewRemoteHost', ''], ['NewExternalPort', port], ['NewProtocol', 'TCP'],
    ['NewInternalPort', port], ['NewInternalClient', internal], ['NewEnabled', 1],
    ['NewPortMappingDescription', description], ['NewLeaseDuration', ttl],
  ]);
  let externalIp = '';
  try {
    const res = await soap(gw.controlUrl, gw.serviceType, 'GetExternalIPAddress', []);
    externalIp = (res.match(/<NewExternalIPAddress>([^<]*)<\/NewExternalIPAddress>/i) || [])[1] || '';
  } catch { /* mapping still succeeded */ }
  return { externalIp, internal, gateway: gw };
}

/** Remove a mapping we created (best-effort). */
async function closePort(port, gw) {
  const g = gw || await gateway();
  await soap(g.controlUrl, g.serviceType, 'DeletePortMapping', [['NewRemoteHost', ''], ['NewExternalPort', port], ['NewProtocol', 'TCP']]);
}

/** RFC1918 / CGNAT ranges — a "public" IP in these can't actually be reached from the internet. */
function isPrivateIp(ip) {
  if (!ip) return true;
  const p = ip.split('.').map(Number);
  if (p.length !== 4 || p.some((n) => Number.isNaN(n))) return true;
  return (
    p[0] === 10 ||
    (p[0] === 172 && p[1] >= 16 && p[1] <= 31) ||
    (p[0] === 192 && p[1] === 168) ||
    (p[0] === 100 && p[1] >= 64 && p[1] <= 127) || // CGNAT 100.64.0.0/10
    p[0] === 127
  );
}

module.exports = { openPort, closePort, isPrivateIp, localAddress };
