package dev.flowerclient.title;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Flower 2.0 menu backgrounds, the same three scenes as the launcher: Frozen Aurora, Sunset Lagoon
 * and Cherry Dusk. Rendered into a small ARGB buffer ten times a second, then drawn as runs of
 * same-coloured blocks, so it reads as Minecraft pixel art at any GUI scale.
 */
public final class PixelBg {
    private int W, H;
    private int[] buf = new int[0];
    private int[] tmp = new int[0];
    private long lastDraw = -1_000_000;
    private String theme = "aurora";
    private boolean animated = true;
    // run-length cache of the last frame: [x, y, w, colour] per run
    private int[] runs = new int[0];
    private int runCount;

    public void configure(String theme, boolean animated) {
        if (theme != null && !theme.equals(this.theme)) { this.theme = theme; lastDraw = -1_000_000; }
        this.animated = animated;
    }

    /** Draws the scene to fill the screen. Block size is chosen so the art is about 320 blocks wide. */
    public void draw(GuiGraphicsExtractor g, int width, int height, long nowMs) {
        int block = Math.max(1, Math.round(width / 320f));
        int w = (width + block - 1) / block, h = (height + block - 1) / block;
        if (w != W || h != H) { W = w; H = h; buf = new int[W * H]; tmp = new int[W * H]; lastDraw = -1_000_000; }
        if (lastDraw < 0 || (animated && nowMs - lastDraw >= 100)) {
            render(animated ? nowMs : 4000);
            lastDraw = nowMs;
            buildRuns();
        }
        for (int i = 0; i < runCount; i++) {
            int x = runs[i * 4], y = runs[i * 4 + 1], rw = runs[i * 4 + 2], c = runs[i * 4 + 3];
            g.fill(x * block, y * block, (x + rw) * block, (y + 1) * block, c);
        }
    }

    private void buildRuns() {
        int need = W * H * 4;
        if (runs.length < need) runs = new int[need];
        runCount = 0;
        for (int y = 0; y < H; y++) {
            int x = 0;
            while (x < W) {
                int c = quant(buf[y * W + x]), x2 = x + 1;
                while (x2 < W && quant(buf[y * W + x2]) == c) x2++;
                runs[runCount * 4] = x; runs[runCount * 4 + 1] = y; runs[runCount * 4 + 2] = x2 - x; runs[runCount * 4 + 3] = c;
                runCount++;
                x = x2;
            }
        }
    }
    /** 5 bits per channel: invisible on pixel art, and it merges near-identical neighbours into one run. */
    private static int quant(int c) { return 0xFF000000 | (c & 0xF8F8F8); }

    // ------------------------------------------------------------------ noise + colour helpers
    private static double hash(double x, double y) { double s = Math.sin(x * 127.1 + y * 311.7) * 43758.5453; return s - Math.floor(s); }
    private static double n1(double x, double seed) { double i = Math.floor(x), f = x - i, u = f * f * (3 - 2 * f); return hash(i, seed) * (1 - u) + hash(i + 1, seed) * u; }
    private static double fbm(double x, double seed) { return n1(x, seed) * 0.6 + n1(x * 2.1, seed + 7) * 0.28 + n1(x * 4.3, seed + 13) * 0.12; }
    private static int rgb(int r, int g, int b) { return 0xFF000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b); }
    private static int clamp(int v) { return v < 0 ? 0 : Math.min(255, v); }
    private static int mix(int a, int b, double t) {
        return rgb((int) Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t),
            (int) Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t),
            (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * t));
    }
    private static int grad(double[] pos, int[] col, double t) {
        for (int i = 1; i < pos.length; i++) if (t <= pos[i]) return mix(col[i - 1], col[i], (t - pos[i - 1]) / (pos[i] - pos[i - 1]));
        return col[col.length - 1];
    }
    private void set(int x, int y, int c) { if (x >= 0 && y >= 0 && x < W && y < H) buf[y * W + x] = c; }
    private void rect(int x, int y, int w, int h, int c) {
        for (int yy = Math.max(0, y); yy < Math.min(H, y + h); yy++) for (int xx = Math.max(0, x); xx < Math.min(W, x + w); xx++) buf[yy * W + xx] = c;
    }
    /** Alpha-blends colour c over the pixel. */
    private void blend(int x, int y, int c, double a) {
        if (x < 0 || y < 0 || x >= W || y >= H || a <= 0) return;
        buf[y * W + x] = mix(buf[y * W + x], c, Math.min(1, a));
    }
    /** Adds light (for the aurora). */
    private void add(int x, int y, int c, double a) {
        if (x < 0 || y < 0 || x >= W || y >= H || a <= 0) return;
        int p = buf[y * W + x];
        buf[y * W + x] = rgb(((p >> 16) & 255) + (int) (((c >> 16) & 255) * a), ((p >> 8) & 255) + (int) (((c >> 8) & 255) * a), (p & 255) + (int) ((c & 255) * a));
    }
    private void sky(double[] pos, int[] col, int horizon) {
        for (int y = 0; y < Math.min(H, horizon); y++) { int c = grad(pos, col, (double) y / horizon); for (int x = 0; x < W; x++) buf[y * W + x] = c; }
    }
    private void stars(double t, int lim, double alpha) {
        for (int i = 0; i < 90; i++) {
            int x = (int) (hash(i, 1) * W), y = (int) (hash(i, 2) * lim);
            double tw = 0.5 + 0.5 * Math.sin(t * 0.0016 * (0.6 + hash(i, 3)) + i);
            blend(x, y, 0xFFFFFFFF, (0.25 + tw * 0.75) * alpha * (hash(i, 4) > 0.8 ? 1 : 0.55));
        }
    }
    private int[] peaks(int base, double amp, double scale, double seed, int light, int dark, int snowL, int snowD, double snowline, double off) {
        int n = W / 2 + 3;
        int[] hs = new int[n];
        for (int i = 0; i < n; i++) {
            int x = i * 2;
            double r = 1 - Math.abs(fbm((x + off) / scale, seed) * 2 - 1);
            hs[i] = (int) Math.round((Math.pow(r, 1.6) * amp + fbm((x + off) / 9, seed + 5) * amp * 0.12) / 2) * 2;
        }
        int[] tops = new int[n];
        for (int i = 0; i < n - 1; i++) {
            int x = i * 2, top = base - hs[i];
            tops[i] = top;
            boolean shadow = hs[Math.min(n - 1, i + 3)] < hs[Math.max(0, i - 3)] - 1;
            rect(x, top, 2, H - top, shadow ? dark : light);
            if (top < snowline) rect(x, top, 2, (int) Math.min(snowline - top + Math.round(hash(x, seed) * 4), H), shadow ? snowD : snowL);
        }
        return tops;
    }
    private void spruce(int x, int y, int s, int c1, int c2) {
        rect(x, y - 2, 1, 3, c2);
        for (int i = 0; i < s; i++) {
            int w = 1 + (int) Math.floor((i % 4) * 0.9) + i / 4;
            rect(x - w, y - 3 - i, w * 2 + 1, 1, i % 2 == 1 ? c1 : c2);
            if (i % 4 == 0) rect(x - w, y - 3 - i, w, 1, 0xFFEBF5FF);
        }
    }

    // ------------------------------------------------------------------ scenes
    private void render(double t) {
        switch (theme) {
            case "lagoon" -> lagoon(t);
            case "bloom" -> bloom(t);
            default -> aurora(t);
        }
    }

    private void aurora(double t) {
        int hz = (int) Math.round(H * 0.64);
        sky(new double[]{0, 0.45, 0.8, 1}, new int[]{0xFF060A1F, 0xFF0B1A3A, 0xFF123D5A, 0xFF1F6B78}, hz);
        stars(t, (int) (hz * 0.8), 1);
        for (int band = 0; band < 3; band++) {
            double sp = 0.00006 + band * 0.00003;
            int top = band == 1 ? 0xFFBE5AFF : 0xFF3CFFAA, bot = band == 1 ? 0xFFFF78C8 : 0xFF46BEFF;
            for (int x = 0; x < W; x++) {
                double k = (double) x / W;
                int y0 = (int) Math.round(H * (0.16 + band * 0.07) + Math.sin(k * 5 + t * sp * 10 + band * 2) * H * 0.06 + Math.sin(k * 13 - t * sp * 16) * H * 0.02);
                double inten = Math.max(0, n1(x / 22.0 + t * sp * 30 + band * 9, 40 + band) - 0.25) * 1.4;
                if (inten <= 0.02) continue;
                int len = (int) Math.round(H * (0.12 + 0.1 * n1(x / 9.0 + band, 77)));
                for (int i = 0; i < len; i++) {
                    double f = (double) i / len, a = inten * (f < 0.15 ? f / 0.15 : Math.pow(1 - f, 1.6)) * 0.42;
                    add(x, y0 + i, mix(top, bot, f), a);
                }
            }
        }
        int mx = (int) Math.round(W * 0.78), my = (int) Math.round(H * 0.14);
        for (int dy = -14; dy <= 14; dy++) for (int dx = -14; dx <= 14; dx++) {
            double d = Math.hypot(dx, dy);
            if (d < 5.5) set(mx + dx, my + dy, (dx == 2 && dy == -1) || (dx == -2 && dy == 2) ? 0xFFCDDAF0 : 0xFFF2F6FF);
            else if (d < 14) blend(mx + dx, my + dy, 0xFFC8E1FF, 0.16 * Math.pow(1 - (d - 5.5) / 8.5, 2));
        }
        double drift = t * 0.002;
        peaks(hz, H * 0.34, 70, 3, 0xFF3B5A86, 0xFF22385C, 0xFFEAF3FF, 0xFF9FB5D8, hz - H * 0.25, drift * 0.3);
        peaks(hz + 2, H * 0.2, 44, 9, 0xFF1F3655, 0xFF142640, 0xFFD4E4FA, 0xFF8AA2C6, hz - H * 0.15, drift * 0.6);
        // frozen lake reflection
        int ly = hz + 2;
        System.arraycopy(buf, 0, tmp, 0, Math.min(buf.length, W * Math.min(H, hz)));
        for (int y = ly; y < H; y++) {
            int wob = (int) Math.round(Math.sin(y * 0.7 + t * 0.002) * 0.7);
            int sy = Math.max(0, Math.min(hz - 1, 2 * ly - y - 4));
            double k = 0.5 - (double) (y - ly) / (H - ly) * 0.18;
            for (int x = 0; x < W; x++) {
                int p = tmp[sy * W + Math.min(W - 1, Math.max(0, x + wob))];
                buf[y * W + x] = rgb((int) (((p >> 16) & 255) * k) + 10, (int) (((p >> 8) & 255) * k) + 22, (int) ((p & 255) * k) + 38);
            }
        }
        for (int i = 0; i < 22; i++) {
            int x = (int) ((hash(i, 9) * W + t * 0.003 * (1 + hash(i, 8))) % W), y = (int) (ly + 3 + hash(i, 7) * (H - ly - 6));
            for (int j = 0; j < 4 + (int) (hash(i, 6) * 10); j++) blend(x + j, y, 0xFFC8E6FF, 0.16);
        }
        int[] shore = new int[W / 2 + 1];
        for (int x = 0; x < W; x += 2) {
            int top = (int) Math.round((H - 3 - fbm(x / 26.0, 21) * H * 0.12) / 2) * 2;
            shore[x / 2] = top;
            rect(x, top, 2, 3, 0xFFE8F1FF); rect(x, top + 3, 2, 2, 0xFFB4C6E2); rect(x, top + 5, 2, H, 0xFF7D93B8);
        }
        for (int i = 0; i < 16; i++) {
            int x = (int) (hash(i, 31) * W), top = shore[Math.min(shore.length - 1, x / 2)];
            if (top < H - 4) spruce(x, top + 1, 9 + (int) (hash(i, 32) * 12), 0xFF1D4258, 0xFF12293C);
        }
        for (int i = 0; i < 70; i++) {
            double x = (hash(i, 51) * W - t * 0.006 * (0.5 + hash(i, 52)) + Math.sin(t * 0.001 + i) * 3) % W;
            double y = (hash(i, 53) * H + t * 0.012 * (0.6 + hash(i, 54))) % H;
            blend((int) ((x + W) % W), (int) y, 0xFFFFFFFF, 0.8);
        }
    }

    private void lagoon(double t) {
        int hz = (int) Math.round(H * 0.6);
        sky(new double[]{0, 0.4, 0.7, 0.9, 1}, new int[]{0xFF2C3F86, 0xFF7A5FB0, 0xFFF2889A, 0xFFFFB27A, 0xFFFFD59A}, hz);
        stars(t, (int) (hz * 0.3), 0.5);
        int sx = (int) Math.round(W * 0.62), sy = (int) Math.round(hz - H * 0.09);
        for (int y = -22; y < 22; y++) for (int x = -22; x < 22; x++) blend(sx + x, sy + y, 0xFFFFD696, 0.18);
        for (int y = -15; y < 15; y++) for (int x = -15; x < 15; x++) blend(sx + x, sy + y, 0xFFFFDCA0, 0.28);
        rect(sx - 9, sy - 9, 18, 18, 0xFFFFF1C4);
        for (int i = 0; i < 7; i++) {
            int w = 18 + (int) (hash(i, 61) * 30);
            int x = (int) (((hash(i, 62) * W * 1.4 + t * 0.004 * (0.4 + hash(i, 63))) % (W + 60)) - 40), y = (int) (10 + hash(i, 64) * hz * 0.5);
            for (int yy = 0; yy < 4; yy++) for (int xx = 0; xx < w; xx++) blend(x + xx, y + yy, 0xFFFFD6DE, 0.55);
            for (int yy = -3; yy < 0; yy++) for (int xx = 4; xx < w - 6; xx++) blend(x + xx, y + yy, 0xFFFFD6DE, 0.55);
            for (int yy = 4; yy < 6; yy++) for (int xx = 2; xx < w - 2; xx++) blend(x + xx, y + yy, 0xFFA06EAA, 0.35);
        }
        for (int x = 0; x < W; x += 2) { int h = (int) Math.round((fbm(x / 26.0, 5) * H * 0.08) / 2) * 2; rect(x, hz - h, 2, h, 0xFF7B5C9C); }
        for (int y = hz; y < H; y++) { int c = grad(new double[]{0, 0.25, 1}, new int[]{0xFFE98FA0, 0xFF5B8FC0, 0xFF1C4C7A}, (double) (y - hz) / (H - hz)); for (int x = 0; x < W; x++) buf[y * W + x] = c; }
        for (int i = 0; i < 60; i++) {
            int y = hz + 1 + (int) (hash(i, 71) * (H - hz) * 0.7);
            double spr = 3 + (y - hz) * 0.35;
            int x = sx + (int) ((hash(i, 72) - 0.5) * spr * 2 + Math.sin(t * 0.004 + i) * 2);
            for (int j = 0; j < 2 + i % 3; j++) blend(x + j, y, 0xFFFFECBE, 0.4 + 0.5 * (0.5 + 0.5 * Math.sin(t * 0.006 + i * 3)));
        }
        int ix = (int) Math.round(W * 0.2), iw = (int) Math.round(W * 0.34), iy = (int) Math.round(hz + (H - hz) * 0.35);
        for (int x = 0; x < iw; x += 2) {
            double k = (double) x / iw;
            int h = (int) Math.round((Math.sin(k * Math.PI) * 14 + fbm(x / 9.0, 91) * 8) / 2) * 2;
            rect(ix + x, iy - h, 2, h + 3, 0xFFE8CF8F);
            rect(ix + x, iy - h, 2, Math.max(0, h - 4), 0xFF4F9A56);
            if (h > 4) rect(ix + x, iy - h, 2, 2, 0xFF6CBF5E);
        }
        double[][] palms = {{0.38, 20}, {0.55, 26}, {0.7, 18}};
        for (int j = 0; j < palms.length; j++) {
            int bx = ix + (int) Math.round(iw * palms[j][0]), by = iy - 10, hgt = (int) palms[j][1];
            for (int i = 0; i < hgt; i++) rect(bx + (int) Math.round(Math.sin((double) i / hgt * 1.4) * 3), by - i, 2, 1, i % 3 != 0 ? 0xFF8A5A3A : 0xFF6E4529);
            int tx = bx + 3, ty = by - hgt;
            double sw = Math.sin(t * 0.002 + j) * 1.5;
            for (int a = 0; a < 6; a++) {
                double ang = a / 6.0 * Math.PI * 2 + 0.3;
                for (int r = 0; r < 9; r++) rect(tx + (int) Math.round(Math.cos(ang) * r), ty + (int) Math.round(Math.sin(ang) * r * 0.45 + r * r / 14.0 + sw * (r / 9.0)), 2, 1, 0xFF2F7A47);
            }
            rect(tx - 2, ty - 1, 5, 2, 0xFF4EA463);
        }
    }

    private void bloom(double t) {
        int hz = (int) Math.round(H * 0.66);
        sky(new double[]{0, 0.5, 0.85, 1}, new int[]{0xFF1A1840, 0xFF4A3A80, 0xFFC06A9A, 0xFFFFB08F}, hz);
        stars(t, (int) (hz * 0.6), 1);
        int sx = (int) Math.round(W * 0.3), sy = hz - 6;
        for (int y = -16; y < 6; y++) for (int x = -16; x < 16; x++) blend(sx + x, sy + y, 0xFFFFBE96, 0.25);
        rect(sx - 8, sy - 8, 16, 14, 0xFFFFD7A8);
        ridgeFlat(hz, H * 0.16, 30, 11, 0xFF5B3F7E, t * 0.0006);
        ridgeFlat(hz + 14, H * 0.14, 22, 17, 0xFF3B2A5C, t * 0.0012);
        int[] near = ridgeFlat(H - 6, H * 0.12, 16, 23, 0xFF2A1F44, 0);
        for (int i = 0; i < 9; i++) {
            int x = (int) (hash(i, 41) * W), top = near[Math.min(near.length - 1, x / 2)], s = 10 + (int) (hash(i, 42) * 8);
            rect(x, top - s, 2, s, 0xFF4A2E3E);
            int R = s + 3;
            for (int dy = -R; dy <= R * 0.6; dy += 2) for (int dx = (int) (-R * 1.5); dx <= R * 1.5; dx += 2) {
                double d = (double) (dx * dx) / (R * R * 1.6) + (double) (dy * dy) / (R * R * 0.8);
                if (d > 1 - hash(x + dx, dy + i) * 0.25) continue;
                int c = dy > R * 0.25 ? 0xFFC95F8C : d < 0.35 && dy < 0 ? 0xFFFFD3E3 : hash(dx, dy * 3 + i) > 0.5 ? 0xFFF59AC0 : 0xFFFFB3CF;
                rect(x + dx, top - s - 2 + dy, 2, 2, c);
            }
        }
        for (int i = 0; i < 40; i++) {
            double x = (hash(i, 55) * W - t * 0.008 * (0.6 + hash(i, 56))) % W, y = (hash(i, 57) * H + t * 0.01 * (0.5 + hash(i, 58))) % H;
            rect((int) ((x + W) % W), (int) y, 1 + i % 2, 1, 0xFFFFC1D8);
        }
    }
    private int[] ridgeFlat(int base, double amp, double scale, double seed, int col, double off) {
        int[] tops = new int[W / 2 + 1];
        for (int x = 0; x < W; x += 2) {
            int h = (int) Math.round((fbm((x + off) / scale, seed) * amp) / 2) * 2;
            tops[x / 2] = base - h;
            rect(x, base - h, 2, H, col);
        }
        return tops;
    }
}
