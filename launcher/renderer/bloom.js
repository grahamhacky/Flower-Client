'use strict';
/*
 * The Flower flower: a living bloom made of text characters. Nothing here is a picture. For every character cell it
 * works out which petal is in front and how the light falls on it, so the petals can open, sway, breathe and ripple.
 * mod/src/main/java/dev/flowerclient/ui/Bloom.java is the same maths for the game: keep the two in step.
 */
const Bloom = (() => {
  const RAMP = ' .:-=+*xX#%@';
  // front to back: petals in the ring, length, half width as a share of the length, resting angle
  const RINGS = [[7, .2, .36, 0], [9, .38, .3, .2], [9, .6, .29, .55], [11, .82, .235, .1], [13, 1, .195, .3]];
  const N = RINGS.length, TAU = Math.PI * 2;
  const clamp = (v) => (v < 0 ? 0 : v > 1 ? 1 : v);
  const smooth = (v) => { v = clamp(v); return v * v * (3 - 2 * v); };
  const back = (t) => { t = clamp(t) - 1; return 1 + 2.1 * t * t * t + 1.1 * t * t; }; // opens a touch too far, then settles

  // the slow parts, worked out once: a petal's outline, its light along the length, its crease and its edge
  const T = 512, OUT = new Float32Array(T + 1), LIGHT = new Float32Array(T + 1), CREASE = new Float32Array(T + 1), EDGE = new Float32Array(T + 1);
  for (let i = 0; i <= T; i++) {
    const u = i / T;
    OUT[i] = u < .6 ? Math.pow(u / .6, .78) : Math.pow(Math.max(0, 1 - Math.pow((u - .6) / .4, 1.7)), .72);
    LIGHT[i] = .015 + .985 * Math.pow(u, 1.5); CREASE[i] = 1 - .34 * Math.exp(-u * u * 40); EDGE[i] = 1 - .92 * smooth((u - .66) / .34);
  }

  /**
   * Fills lum (0 to 1) and hue (0 base to 1 tip) for cols x rows cells. Cells are cw x ch; the flower's middle is at
   * (cx, cy) and it is R from middle to tip. t: seconds. open: 0 bud to 1 full. m: {x, y, k} the mouse and how lively it is.
   */
  function shade(lum, hue, cols, rows, cw, ch, cx, cy, R, t, open, m) {
    const len = new Float64Array(N), wid = new Float64Array(N), rot = new Float64Array(N), opened = new Float64Array(N);
    for (let q = 0; q < N; q++) {
      const o = open * 1.4 - (N - 1 - q) * .1, b = back(o * o * (3 - 2 * o) * (o < 1 ? 1 : 0) + (o >= 1 ? 1 : 0));
      opened[q] = smooth(o);
      len[q] = RINGS[q][1] * (.17 + .83 * b) * (1 + .028 * Math.sin(t * .8 - q * .7)) * R;
      wid[q] = RINGS[q][2] * (.62 + .38 * b);
      rot[q] = RINGS[q][3] + t * .045 * (q % 2 ? 1 : .55) + .05 * Math.sin(t * .55 + q * .9) - (1 - clamp(o)) * (1.5 + q * .12);
    }
    const reach = R * 1.13, k = m && m.k > .01 ? m.k : 0;
    for (let j = 0, i = 0; j < rows; j++) for (let c = 0; c < cols; c++, i++) {
      let x = (c + .5) * cw - cx, y = (j + .5) * ch - cy;
      x += R * .012 * Math.sin(t * 1.1 + y / R * 3.1); // a light breeze
      if (k) { // rings spreading from the mouse
        const mx = x - (m.x - cx), my = y - (m.y - cy), d = Math.sqrt(mx * mx + my * my) + .001, a = k * R * .05 * Math.sin(d / R * 19 - t * 8) * Math.exp(-d / R * 3) / d;
        x += mx * a; y += my * a;
      }
      const r = Math.sqrt(x * x + y * y);
      lum[i] = 0; hue[i] = 0;
      if (r > reach) continue;
      const th = Math.atan2(x, -y);
      for (let q = 0; q < N; q++) {
        const n = RINGS[q][0], step = TAU / n;
        const p = Math.round((th - rot[q]) / step), id = ((p % n) + n) % n;
        const away = th - rot[q] - p * step - .05 * Math.sin(t * .9 + id * 2.3 + q);
        const L = len[q] * (1 + .035 * Math.sin(t * 1.25 + id * 1.7 + q * 2.1));
        const u = r * Math.cos(away) / L;
        if (u <= 0 || u >= 1) continue;
        const v = r * Math.sin(away) / L;
        const w = wid[q] * OUT[(u * T) | 0];
        const e = Math.abs(v) / w;
        if (e >= 1) continue;
        // lit from the upper left, darker down the crease, darker still at the edges so petals stand apart
        const axis = th - away, side = Math.sin(axis + .8) * (v > 0 ? -1 : 1);
        let l = LIGHT[(u * T) | 0] * (1 + .2 * side) * CREASE[(e * T) | 0] * EDGE[(e * T) | 0];
        l *= .55 + .45 * opened[q];
        lum[i] = clamp(l * 1.12); hue[i] = u;
        break;
      }
    }
  }

  /** The colour of a petal from its base (0) to its tip (1), as 0 to 255 parts. */
  const STOPS = [[0, 96, 8, 54], [.36, 150, 18, 82], [.62, 236, 62, 124], [.84, 255, 143, 166], [1, 255, 236, 230]];
  function colour(u) {
    let a = STOPS[0], b = STOPS[1];
    for (let i = 1; i < STOPS.length; i++) if (u <= STOPS[i][0]) { a = STOPS[i - 1]; b = STOPS[i]; break; }
    const k = (u - a[0]) / (b[0] - a[0]);
    return [a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k, a[3] + (b[3] - a[3]) * k];
  }
  const glyph = (l) => Math.min(RAMP.length - 1, Math.floor(Math.pow(l, .7) * RAMP.length));
  return { RAMP, shade, colour, glyph, clamp, smooth };
})();
if (typeof module !== 'undefined') module.exports = Bloom;
