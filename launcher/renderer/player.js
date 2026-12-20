/* Tiny software renderer for a Minecraft-proportioned player (pixel faces, real 3D boxes),
   used for the wardrobe previews. drawPlayer(canvas, {yaw, pitch, cape, halo}) */
(function () {
  const SKIN = '#e0ab84', HAIR = '#5e3f2c', HOOD = '#5a4a70', HOOD2 = '#4b3d5e', TRIM = '#e8577e',
    PANTS = '#3f4d78', SHOE = '#34323d', EYE = '#f4f0ea', PUPIL = '#2a2633';
  const h = (x, y) => { const s = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453; return s - Math.floor(s); };
  function shade(hex, k) {
    const n = parseInt(hex.slice(1), 16);
    const f = (c) => Math.max(0, Math.min(255, Math.round(c * k)));
    return `rgb(${f(n >> 16 & 255)},${f(n >> 8 & 255)},${f(n & 255)})`;
  }
  const jit = (c, u, v) => shade(c, 0.93 + h(u * 3.1, v * 1.7) * 0.14);

  const CAPES = {
    bloom(u, v) {
      if (v < 1) return '#a83d64';
      const dx = u - 4.5, dy = (v - 7) * 1.1, r = Math.hypot(dx, dy), a = Math.atan2(dy, dx);
      if (r < 1) return '#ffe3a1';
      if (r < 2.1 + 1.5 * Math.abs(Math.cos(3 * a))) return r > 2.6 ? '#ffc4d5' : '#f08eab';
      if (v >= 14) return (u + v) % 2 ? '#a83d64' : '#7e2d4c';
      return v < 8 ? '#80304e' : '#6b2741';
    },
    ember(u, v) { const f = h(u, Math.floor(v / 2)) * 0.6 + v / 16; return f > 1.05 ? '#ffe08a' : f > 0.85 ? '#ffb35c' : f > 0.65 ? '#ff7a3d' : f > 0.45 ? '#c93a26' : '#3a1410'; },
    void(u, v) { const s = h(u, v); return s > 0.9 ? '#e6dcff' : v < 6 ? '#2d1d5a' : '#1a1035'; },
    frost(u, v) { return (u + v) % 4 === 0 || (u - v + 32) % 4 === 0 ? '#e9fbff' : v < 5 ? '#7fdaf0' : v < 11 ? '#4fb6d4' : '#2f8fb0'; },
    petal(u, v) { return h(u, v) > 0.85 ? '#ffe1ea' : v < 8 ? '#c4466f' : '#a83d64'; },
  };

  // texture functions per part: (face, u, v, w, hgt) -> colour
  const T = {
    head(f, u, v) {
      if (f === 'top' || f === 'back') return jit(HAIR, u, v);
      if (f === 'bottom') return SKIN;
      if (f === 'left' || f === 'right') return v < 3 || (v < 5 && u > 4) ? jit(HAIR, u, v) : jit(SKIN, u, v);
      if (v < 2 || (v < 3 && (u < 1 || u > 6))) return jit(HAIR, u, v);
      if (v === 4 && (u === 1 || u === 5)) return EYE;
      if (v === 4 && (u === 2 || u === 6)) return PUPIL;
      if (v === 6 && (u === 3 || u === 4)) return '#a8624f';
      return jit(SKIN, u, v);
    },
    body(f, u, v) {
      if (v < 1) return TRIM;
      if (f === 'front') { if (u === 3 || u === 4) return v > 1 ? '#cfc6d4' : HOOD; if (v >= 8 && v <= 9 && u > 0 && u < 7) return HOOD2; }
      return jit(HOOD, u, v);
    },
    arm(f, u, v) { return f === 'bottom' || v >= 10 ? jit(SKIN, u, v) : v === 9 ? TRIM : jit(HOOD, u, v); },
    leg(f, u, v) { return f === 'bottom' || v >= 10 ? SHOE : jit(PANTS, u, v); },
  };

  function rotY(p, a) { const c = Math.cos(a), s = Math.sin(a); return [p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c]; }
  function rotX(p, a) { const c = Math.cos(a), s = Math.sin(a); return [p[0], p[1] * c - p[2] * s, p[1] * s + p[2] * c]; }

  window.drawPlayer = function (canvas, opt = {}) {
    const yaw = opt.yaw ?? -0.6, pitch = opt.pitch ?? 0.22, cape = opt.cape === undefined ? 'bloom' : opt.cape;
    const g = canvas.getContext('2d');
    const W = canvas.width, H = canvas.height;
    g.clearRect(0, 0, W, H);
    const S = H / 46;
    const cx = W / 2, cy = H * 0.9;
    // boxes: [x0,y0,z0, w,h,d, part, uvW,uvH,uvD, rotX about top]
    const aw = opt.slim ? 3 : 4;
    const boxes = [
      [-4, -32, -4, 8, 8, 8, 'head', 0, 'head'],
      [-4, -24, -2, 8, 12, 4, 'body', 0, 'body'],
      [-4 - aw, -24, -2, aw, 12, 4, 'arm', opt.armL ?? 0.12, 'rarm'],
      [4, -24, -2, aw, 12, 4, 'arm', opt.armR ?? -0.12, 'larm'],
      [-4, -12, -2, 4, 12, 4, 'leg', -0.08, 'rleg'],
      [0, -12, -2, 4, 12, 4, 'leg', 0.08, 'lleg'],
    ];
    const skin = opt.skin; // ImageData of a 64x64 (or 64x32) Minecraft skin
    const legacy = skin && skin.height === 32;
    const UV = { head: [0, 0, 32, 0], body: [16, 16, 16, 32], rarm: [40, 16, 40, 32], larm: legacy ? [40, 16, 40, 32] : [32, 48, 48, 48], rleg: [0, 16, 0, 32], lleg: legacy ? [0, 16, 0, 32] : [16, 48, 0, 48] };
    const px = (x, y) => {
      if (!skin || x < 0 || y < 0 || x >= skin.width || y >= skin.height) return null;
      const i = (y * skin.width + x) * 4, d = skin.data;
      return d[i + 3] > 127 ? `rgb(${d[i]},${d[i + 1]},${d[i + 2]})` : null;
    };
    // Minecraft box UV layout: [right][front][left][back] on the side row, [top][bottom] above it.
    const faceUV = (key, f, uu, vv, w, hgt, d, layer) => {
      const [bx, by, ox, oy] = UV[key];
      const x = layer ? ox : bx, y = layer ? oy : by;
      switch (f) {
        case 'front': return [x + d + uu, y + d + vv];
        case 'back': return [x + 2 * d + w + uu, y + d + vv];
        case 'left': return [x + uu, y + d + vv];
        case 'right': return [x + d + w + uu, y + d + vv];
        case 'top': return [x + d + uu, y + vv];
        default: return [x + d + w + uu, y + vv];
      }
    };
    if (cape) boxes.push([-5, -24, -3.4, 10, 16, 1, 'cape', opt.capeSwing ?? -0.2]);
    const L = [-0.45, -0.75, -0.5]; const ll = Math.hypot(...L); L[0] /= ll; L[1] /= ll; L[2] /= ll;
    const quads = [];
    for (const [x0, y0, z0, w, hgt, d, part, swing = 0, key] of boxes) {
      const faces = {
        front: { o: [x0, y0, z0 + d], u: [1, 0, 0], v: [0, 1, 0], n: [0, 0, 1], uw: w, vh: hgt },
        back: { o: [x0 + w, y0, z0], u: [-1, 0, 0], v: [0, 1, 0], n: [0, 0, -1], uw: w, vh: hgt },
        right: { o: [x0 + w, y0, z0 + d], u: [0, 0, -1], v: [0, 1, 0], n: [1, 0, 0], uw: d, vh: hgt },
        left: { o: [x0, y0, z0], u: [0, 0, 1], v: [0, 1, 0], n: [-1, 0, 0], uw: d, vh: hgt },
        top: { o: [x0, y0, z0], u: [1, 0, 0], v: [0, 0, 1], n: [0, -1, 0], uw: w, vh: d },
        bottom: { o: [x0, y0 + hgt, z0 + d], u: [1, 0, 0], v: [0, 0, -1], n: [0, 1, 0], uw: w, vh: d },
      };
      const pivot = [x0 + w / 2, y0, z0 + d / 2];
      const xf = (p) => {
        let q = [p[0] - pivot[0], p[1] - pivot[1], p[2] - pivot[2]];
        q = rotX(q, swing);
        q = [q[0] + pivot[0], q[1] + pivot[1], q[2] + pivot[2]];
        q = rotY(q, yaw); q = rotX(q, -pitch);
        return q;
      };
      const xn = (nv) => rotX(rotY(rotX(nv, swing), yaw), -pitch);
      for (const [fname, F] of Object.entries(faces)) {
        const nn = xn(F.n);
        if (nn[2] <= 0.001) continue; // back-face cull (camera looks down -z... towards +z viewer)
        const light = 0.62 + 0.38 * Math.max(0, -(nn[0] * L[0] + nn[1] * L[1] + nn[2] * L[2]));
        const step = part === 'cape' ? 1 : 1;
        for (let vv = 0; vv < F.vh; vv += step) for (let uu = 0; uu < F.uw; uu += step) {
          const P = (a, b) => xf([F.o[0] + F.u[0] * a + F.v[0] * b, F.o[1] + F.u[1] * a + F.v[1] * b, F.o[2] + F.u[2] * a + F.v[2] * b]);
          const pts = [P(uu, vv), P(uu + 1, vv), P(uu + 1, vv + 1), P(uu, vv + 1)];
          let col;
          if (part === 'cape') col = fname === 'back' ? CAPES[cape](F.uw - 1 - uu, vv) : fname === 'front' ? '#2a2030' : '#3a2a3a';
          else if (skin && key) {
            const a = Math.floor(uu), b = Math.floor(vv);
            const over = !legacy || key === 'head' ? px(...faceUV(key, fname, a, b, w, hgt, d, true)) : null;
            col = over || px(...faceUV(key, fname, a, b, w, hgt, d, false)) || '#808080';
          } else col = T[part](fname, Math.floor(uu), Math.floor(vv));
          const z = (pts[0][2] + pts[2][2]) / 2;
          quads.push({ pts, col, light, z });
        }
      }
    }
    quads.sort((a, b) => a.z - b.z);
    for (const q of quads) {
      g.beginPath();
      q.pts.forEach((p, i) => { const X = cx + p[0] * S, Y = cy + p[1] * S; i ? g.lineTo(X, Y) : g.moveTo(X, Y); });
      g.closePath();
      const c = q.col.startsWith('#') ? shade(q.col, q.light) : q.col.replace(/rgb\((\d+),(\d+),(\d+)\)/, (m, r, gg, b) => `rgb(${r * q.light | 0},${gg * q.light | 0},${b * q.light | 0})`);
      g.fillStyle = c; g.strokeStyle = c; g.lineWidth = 0.6;
      g.fill(); g.stroke();
    }
    if (opt.halo) {
      const ring = [];
      for (let i = 0; i <= 48; i++) { const a = i / 48 * Math.PI * 2; ring.push(rotX(rotY([Math.cos(a) * 5.2, -36.5 + (opt.haloBob || 0), Math.sin(a) * 5.2], yaw), -pitch)); }
      g.lineWidth = S * 0.9; g.strokeStyle = '#ffd36b'; g.shadowColor = '#ffcf5a'; g.shadowBlur = S * 2.5;
      g.beginPath(); ring.forEach((p, i) => { const X = cx + p[0] * S, Y = cy + p[1] * S; i ? g.lineTo(X, Y) : g.moveTo(X, Y); }); g.stroke();
      g.shadowBlur = 0;
    }
  };
})();
