package dev.flowerclient.ui;

import net.minecraft.client.gui.GuiGraphics;

/**
 * The Flower 3 menu background: the End. A violet void, an end-stone island with chorus plants,
 * obsidian pillars capped with spinning end crystals whose beams meet above the island, portal
 * particles drifting up, and every so often the dragon crossing the sky.
 *
 * Rendered into a ~320-pixel-wide ARGB buffer twelve times a second and drawn as runs of
 * same-coloured blocks, so it looks like Minecraft pixel art at any GUI scale.
 */
public final class EndScene {
    private int W, H;
    private int[] buf = new int[0];
    private long lastDraw = Long.MIN_VALUE;
    private int[] runs = new int[0];
    private int runCount;

    /** One scene shared by every Flower screen so the animation doesn't restart between them. */
    public static final EndScene SHARED = new EndScene();

    public void draw(GuiGraphics g, int width, int height, long now) {
        int block = Math.max(1, Math.round(width / 320f));
        int w = (width + block - 1) / block, h = (height + block - 1) / block;
        if (w != W || h != H) { W = w; H = h; buf = new int[W * H]; lastDraw = Long.MIN_VALUE; }
        if (lastDraw == Long.MIN_VALUE || now - lastDraw >= 80) {
            render(now);
            lastDraw = now;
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

    private static int quant(int c) { return 0xFF000000 | (c & 0xFCFCFC); }

    // ------------------------------------------------------------------ helpers
    private static double hash(double x, double y) { double s = Math.sin(x * 127.1 + y * 311.7) * 43758.5453; return s - Math.floor(s); }
    private static double n1(double x, double seed) { double i = Math.floor(x), f = x - i, u = f * f * (3 - 2 * f); return hash(i, seed) * (1 - u) + hash(i + 1, seed) * u; }
    private static double fbm(double x, double seed) { return n1(x, seed) * 0.6 + n1(x * 2.1, seed + 7) * 0.28 + n1(x * 4.3, seed + 13) * 0.12; }
    private static int rgb(int r, int g, int b) { return 0xFF000000 | (cl(r) << 16) | (cl(g) << 8) | cl(b); }
    private static int cl(int v) { return v < 0 ? 0 : Math.min(255, v); }
    private static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        return rgb((int) Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t),
            (int) Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t),
            (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * t));
    }
    private void set(int x, int y, int c) { if (x >= 0 && y >= 0 && x < W && y < H) buf[y * W + x] = c; }
    private void blend(int x, int y, int c, double a) { if (x >= 0 && y >= 0 && x < W && y < H) buf[y * W + x] = mix(buf[y * W + x], c, a); }
    private void rect(int x, int y, int w, int h, int c) {
        for (int yy = Math.max(0, y); yy < Math.min(H, y + h); yy++) for (int xx = Math.max(0, x); xx < Math.min(W, x + w); xx++) buf[yy * W + xx] = c;
    }

    // ------------------------------------------------------------------ scene
    private void render(long now) {
        double t = now / 1000.0;
        int horizon = (int) (H * 0.70);

        // sky: deep violet void, lighter toward the horizon, with the End's streaky speckle
        for (int y = 0; y < H; y++) {
            double v = (double) y / H;
            int base = mix(0xFF07040D, 0xFF231338, Math.pow(v, 1.6));
            for (int x = 0; x < W; x++) {
                double s = hash(x, y);
                int c = base;
                if (s > 0.985) c = mix(base, 0xFF4A3270, 0.55);
                else if (s > 0.96) c = mix(base, 0xFF2E1F46, 0.6);
                buf[y * W + x] = c;
            }
        }
        // stars that twinkle
        for (int i = 0; i < W * H / 260; i++) {
            int x = (int) (hash(i, 3) * W), y = (int) (hash(i, 9) * horizon);
            double tw = 0.5 + 0.5 * Math.sin(t * (0.8 + hash(i, 4) * 2.2) + i);
            if (tw > 0.35) blend(x, y, 0xFFE9DDFF, tw * 0.85);
            if (tw > 0.93 && hash(i, 6) > 0.6) { blend(x - 1, y, 0xFFCDB5FF, 0.4); blend(x + 1, y, 0xFFCDB5FF, 0.4); }
        }
        // far floating islands
        for (int k = 0; k < 3; k++) {
            int cx = (int) (W * (0.12 + k * 0.38) + Math.sin(t * 0.05 + k) * 3);
            int cy = (int) (H * (0.38 + 0.08 * k));
            int r = 6 + k * 2;
            for (int x = -r; x <= r; x++) {
                int depth = (int) Math.round((1 - (x * x) / (double) (r * r)) * (3 + k));
                for (int d = 0; d <= depth; d++) set(cx + x, cy + d, d == 0 ? 0xFF6E6A4C : mix(0xFF4D4A35, 0xFF201A2A, d / (double) depth));
            }
        }

        // the main island
        int islandL = (int) (W * 0.06), islandR = (int) (W * 0.94);
        int[] top = new int[W];
        for (int x = 0; x < W; x++) {
            double u = (x - islandL) / (double) (islandR - islandL);
            if (u < 0 || u > 1) { top[x] = H + 10; continue; }
            double dome = Math.sqrt(Math.max(0, 1 - Math.pow(u * 2 - 1, 2)));
            top[x] = horizon - (int) (dome * H * 0.07) - (int) (fbm(x * 0.09, 2) * 4);
        }
        for (int x = 0; x < W; x++) {
            if (top[x] > H) continue;
            double u = (x - islandL) / (double) (islandR - islandL);
            int bottom = horizon + (int) (Math.sqrt(Math.max(0, 1 - Math.pow(u * 2 - 1, 2))) * H * 0.26) + (int) (fbm(x * 0.13, 5) * 6);
            for (int y = top[x]; y < Math.min(H, bottom); y++) {
                int d = y - top[x];
                double grain = hash(x, y);
                int c;
                if (d == 0) c = 0xFFF2F0BE;
                else if (d < 3) c = grain > 0.7 ? 0xFFDCD9A0 : 0xFFE6E3AA;
                else {
                    double k = (double) (y - horizon + 6) / Math.max(1, bottom - horizon + 6);
                    c = mix(grain > 0.75 ? 0xFFC4C08A : 0xFFD0CC95, 0xFF2A2038, Math.max(0, k) * 1.15);
                }
                set(x, y, c);
            }
        }

        // obsidian pillars with crystals
        int[] px = {(int) (W * 0.16), (int) (W * 0.30), (int) (W * 0.70), (int) (W * 0.84), (int) (W * 0.56)};
        int[] ph = {(int) (H * 0.40), (int) (H * 0.30), (int) (H * 0.34), (int) (H * 0.44), (int) (H * 0.22)};
        int[] pw = {9, 7, 8, 10, 6};
        int beamX = W / 2, beamY = (int) (H * 0.10 + Math.sin(t * 0.7) * 2);
        int[][] crystal = new int[px.length][2];
        for (int i = 0; i < px.length; i++) {
            int base = top[Math.max(0, Math.min(W - 1, px[i]))];
            int x0 = px[i] - pw[i] / 2, y0 = base - ph[i];
            for (int y = y0; y < base + 2; y++) for (int x = x0; x < x0 + pw[i]; x++) {
                double gr = hash(x, y * 3 + i);
                int c = gr > 0.9 ? 0xFF3A2860 : gr > 0.7 ? 0xFF1C1430 : 0xFF140E22;
                if (x == x0) c = 0xFF2A1E44;
                if (x == x0 + pw[i] - 1) c = 0xFF0A0612;
                set(x, y, c);
            }
            // iron cage on the two tallest, like the real ones
            if (i == 0 || i == 3) {
                for (int x = x0 - 1; x <= x0 + pw[i]; x++) { set(x, y0 - 6, 0xFF8C8C96); set(x, y0 - 1, 0xFF8C8C96); }
                for (int y = y0 - 6; y < y0; y++) { set(x0 - 1, y, 0xFF8C8C96); set(x0 + pw[i], y, 0xFF8C8C96); set(px[i], y, 0xFF6C6C76); }
            }
            int cy = y0 - 5 + (int) Math.round(Math.sin(t * 2 + i) * 1.5);
            crystal[i][0] = px[i]; crystal[i][1] = cy;
        }
        // beams first, so crystals sit on top of them
        for (int[] c : crystal) line(c[0], c[1], beamX, beamY, t);
        // glow where the beams meet
        for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
            double d = Math.sqrt(dx * dx + dy * dy);
            if (d <= 4) blend(beamX + dx, beamY + dy, 0xFFF4D8FF, (1 - d / 4) * 0.7);
        }
        for (int i = 0; i < crystal.length; i++) crystalAt(crystal[i][0], crystal[i][1], t + i);

        // chorus plants
        int[] cxs = {(int) (W * 0.40), (int) (W * 0.63), (int) (W * 0.22), (int) (W * 0.77)};
        for (int i = 0; i < cxs.length; i++) chorus(cxs[i], top[Math.max(0, Math.min(W - 1, cxs[i]))], 8 + i * 3, i);

        // exit portal frame (bedrock) in the middle of the island
        int pc = W / 2, pt = top[Math.max(0, Math.min(W - 1, pc))];
        rect(pc - 9, pt - 2, 18, 2, 0xFF3C3C3C);
        rect(pc - 1, pt - 9, 2, 7, 0xFF3C3C3C);
        for (int x = pc - 7; x < pc + 7; x++) set(x, pt - 2, hash(x, (int) (t * 6)) > 0.5 ? 0xFF0B1A1C : 0xFF1C0E2E);

        // portal particles rising
        for (int i = 0; i < 70; i++) {
            double life = ((t * (0.18 + hash(i, 2) * 0.25)) + hash(i, 1)) % 1.0;
            int x = (int) (hash(i, 5) * W + Math.sin(t + i) * 2);
            int y = (int) (H - life * H * 0.9);
            double a = Math.sin(life * Math.PI);
            blend(x, y, hash(i, 8) > 0.5 ? 0xFFD07BFF : 0xFF9B5CFF, a * 0.9);
        }

        // the dragon crosses every 26 seconds
        double cycle = (t % 26.0) / 9.0;
        if (cycle < 1) {
            int dx = (int) (-30 + cycle * (W + 60));
            int dy = (int) (H * 0.16 + Math.sin(cycle * Math.PI * 2) * 6);
            dragon(dx, dy, (int) (t * 5) % 2 == 0);
        }

        // vignette
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double vx = (x - W / 2.0) / (W / 2.0), vy = (y - H / 2.0) / (H / 2.0);
            double v = Math.max(0, vx * vx * 0.5 + vy * vy * 0.6 - 0.35);
            if (v > 0) buf[y * W + x] = mix(buf[y * W + x], 0xFF030106, Math.min(0.7, v));
        }
    }

    private void line(int x0, int y0, int x1, int y1, double t) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int s = 0; s <= steps; s++) {
            double u = s / (double) Math.max(1, steps);
            int x = (int) Math.round(x0 + (x1 - x0) * u), y = (int) Math.round(y0 + (y1 - y0) * u);
            double pulse = 0.5 + 0.5 * Math.sin(u * 18 - t * 6);
            blend(x, y, 0xFFE7C8FF, 0.25 + pulse * 0.3);
            blend(x, y + 1, 0xFF8E4BFF, 0.15);
        }
    }

    private void crystalAt(int cx, int cy, double t) {
        // glow
        for (int dy = -5; dy <= 5; dy++) for (int dx = -5; dx <= 5; dx++) {
            double d = Math.sqrt(dx * dx + dy * dy);
            if (d <= 5) blend(cx + dx, cy + dy, 0xFFFF9CF0, (1 - d / 5) * 0.35);
        }
        // spinning frame: a square whose visible width breathes as it turns
        int hw = 2 + (int) Math.round(Math.abs(Math.cos(t * 1.6)) * 1.5);
        for (int x = -hw; x <= hw; x++) { set(cx + x, cy - 3, 0xFFDCC8F0); set(cx + x, cy + 3, 0xFFDCC8F0); }
        for (int y = -3; y <= 3; y++) { set(cx - hw, y + cy, 0xFFDCC8F0); set(cx + hw, y + cy, 0xFFDCC8F0); }
        // core
        rect(cx - 1, cy - 1, 3, 3, 0xFFFF6FD8);
        set(cx, cy, 0xFFFFE6FA);
    }

    private void chorus(int x, int ground, int height, int seed) {
        int stem = 0xFF8E6B8E, dark = 0xFF5E3F63, flower = 0xFFD8B4E2;
        for (int y = 0; y < height; y++) { set(x, ground - y, y % 3 == 0 ? dark : stem); set(x + 1, ground - y, dark); }
        int b1 = ground - height / 2, len = 3 + seed % 2;
        for (int i = 0; i < len; i++) { set(x - 1 - i, b1, stem); set(x + 2 + i, b1 - 2, stem); }
        for (int i = 0; i < 3; i++) { set(x - len, b1 - 1 - i, stem); set(x + 1 + len, b1 - 3 - i, stem); }
        rect(x - len - 1, b1 - 5, 3, 2, flower);
        rect(x + len, b1 - 7, 3, 2, flower);
        rect(x - 1, ground - height - 2, 3, 3, flower);
        set(x, ground - height - 1, 0xFFF4E4FA);
    }

    private void dragon(int x, int y, boolean wingsUp) {
        int body = 0xFF0C0A10, edge = 0xFF241E2C, eye = 0xFFE07BFF;
        // body + tail
        rect(x, y, 16, 3, body);
        for (int i = 0; i < 12; i++) set(x - i - 1, y + 1 + (i > 6 ? 1 : 0), body);
        // neck + head
        rect(x + 16, y - 1, 5, 3, body);
        rect(x + 21, y - 2, 6, 4, body);
        rect(x + 27, y - 1, 3, 2, body);
        set(x + 24, y - 1, eye);
        set(x + 25, y - 1, eye);
        // wings
        int wy = wingsUp ? -1 : 1;
        for (int i = 0; i < 10; i++) {
            int len = 10 - i;
            for (int k = 0; k < len; k++) set(x + 4 + i, y + wy * (k + 1), k == len - 1 ? edge : body);
        }
        for (int dx = 4; dx < 14; dx++) set(dx + x, y + wy * (11 - (dx - 4)), edge);
    }
}
