package dev.flowerclient.title;

import dev.flowerclient.cosmetics.CosmeticsScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Flower's title screen: a slowly turning ASCII landscape with a living ASCII flower, a short boot
 * sequence the first time it opens, and a numbered menu that decodes itself when you hover it.
 * Version-specific subclasses only bridge the render method signatures.
 */
public abstract class FlowerTitleBase extends Screen {
    // ---- palette (ARGB)
    private static final int BONE = 0xFFEFE7DF, MAUVE = 0xFFB7A9B8, DIM = 0xFF6F6570, FAINT = 0xFF3A3340,
        ROSE = 0xFFE8577E, OK = 0xFF8FBF8A, BGC = 0xFF0B0A0D;
    private static final String RAMP = " .,:-=+*#%@";
    private static final int[] BG = {0xFF19171F, 0xFF211E29, 0xFF2A2633, 0xFF342E3E, 0xFF40384B};
    private static final int[] WARM = {0xFF231B1F, 0xFF33252A, 0xFF46302F, 0xFF5E3D36, 0xFF7A4D3F};
    private static final int[] PET = {0xFF3B1B27, 0xFF5B2339, 0xFF80304E, 0xFFA83D64, 0xFFD15E84, 0xFFF08EAB, 0xFFFFC4D5};
    private static final int[] CORE = {0xFF4A3418, 0xFF7A5622, 0xFFB0802E, 0xFFE0B04A, 0xFFFFD889};
    private static final int[] STEM = {0xFF2F4233, 0xFF45604A, 0xFF5F8063};
    private static final String GLYPHS = "!<>-_/[]{}=+*^?#%";
    private static final String[] SPLASHES = {"now on 26.x!", "no more 8-bit.", "grown, not rendered.", "petals per second: lots",
        "press ↑ ↓ and enter", "made by vizezx", "voracheez.xyz", "ascii is a lifestyle", "try on a cape (03)"};
    private static final String[] TASKS = {"mounting resource packs", "loading fabric", "compiling shaders", "waking up the flower", "almost there"};

    /** The boot sequence plays once per game session. */
    private static boolean booted;
    /** Set to open the vanilla title screen once (the swap mixin respects it). */
    public static boolean bypassOnce;

    private static final int CW = 6, CH = 10;
    private static final long LOAD_MS = 2200;

    private record Entry(String label, String hint, Supplier<Screen> open) {}
    private record Petal(double[] p, char c) {}

    private final List<Entry> entries = new ArrayList<>();
    private final long t0 = dev.flowerclient.cosmetics.Cosmetics.now();
    private final boolean playBoot;
    private long loadedAt = -1;
    private int sel = -1;
    private long selAt;
    private final long[] pressAt = new long[5];
    private final float[] under = new float[5];
    private float pulse;
    private final List<Petal> petals = new ArrayList<>();
    private final Random rnd = new Random();
    private final List<String[]> log = new ArrayList<>();
    private final int[] charW = new int[128];

    protected FlowerTitleBase() {
        super(Component.literal("Flower"));
        playBoot = !booted;
        booted = true;
    }

    @Override
    protected void init() {
        entries.clear();
        entries.add(new Entry("Singleplayer", "your worlds", () -> new SelectWorldScreen(this)));
        entries.add(new Entry("Multiplayer", "servers · friends", () -> new JoinMultiplayerScreen(this)));
        entries.add(new Entry("Cosmetics", "capes · halos · tags", () -> new CosmeticsScreen(this)));
        entries.add(new Entry("Options", "video · controls", () -> new OptionsScreen(this, minecraft.options)));
        entries.add(new Entry("Quit", "see you soon", null));
        for (int c = 32; c < 128; c++) charW[c] = font.width(String.valueOf((char) c));
        if (!playBoot && loadedAt < 0) onLoaded(dev.flowerclient.cosmetics.Cosmetics.now() - 4000);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------ drawing

    protected void drawBackground(GuiGraphicsExtractor g) {
        g.fill(0, 0, width, height, BGC);
    }

    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        long now = dev.flowerclient.cosmetics.Cosmetics.now();
        double t = (now - t0) / 1000.0;
        int cols = width / CW + 1, rows = height / CH + 1;
        double asp = (double) CH / CW;

        double lp = playBoot ? clamp((now - t0) / (double) LOAD_MS) : 1;
        if (lp >= 1 && loadedAt < 0) onLoaded(now);
        boolean loaded = loadedAt >= 0;
        double tt = loaded ? ease(clamp((now - loadedAt) / 1100.0)) : 0;
        double grow = loaded ? 1 : ease(lp);

        double bx = cols * (0.5 + 0.2 * tt), by = rows * (0.40 + 0.07 * tt);
        double R = Math.min(cols * 0.165, rows * asp * 0.30) * (1.08 - 0.08 * tt);
        pulse *= 0.94f;
        double breathe = 1 + 0.025 * Math.sin(t * 1.4) + 0.07 * pulse;
        double rot = t * 0.12;
        double mx = (double) mouseX / CW, my = (double) mouseY / CH;
        double mdx = mx - bx, mdy = (my - by) * asp, md = Math.sqrt(mdx * mdx + mdy * mdy);
        double ma = Math.atan2(mdy, mdx), lean = 0.10 * clamp(1 - md / (R * 2.6));
        double stemTop = by + (R * grow / asp) * 0.62, stemBot = rows * 0.95;

        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                if (bloom(g, x, y, bx, by, R, grow, rot, breathe, lean, ma, t, asp)) continue;
                if (loaded && y > stemTop && y < stemBot) {
                    double k = y - stemTop, sx = bx + 1.6 * Math.sin(k * 0.11 + t * 0.7) * Math.min(1, k / 8);
                    if (Math.abs(x - sx) < 0.55) {
                        double sl = Math.cos(k * 0.11 + t * 0.7);
                        glyph(g, sl > 0.35 ? '\\' : sl < -0.35 ? '/' : '|', x, y, STEM[2]);
                        continue;
                    }
                }
                double m = 1 - tt * 0.6 * (1 - smooth(cols * 0.30, cols * 0.52, x));
                double fade = 1 - 0.6 * smooth(rows * 0.86, rows, y);
                world(g, x, y, cols, rows, t, m * fade);
            }
        }

        // drifting petals
        if (loaded && petals.size() < 16 && rnd.nextDouble() < 0.06) {
            double a = rnd.nextDouble() * Math.PI * 2;
            petals.add(new Petal(new double[]{bx + Math.cos(a) * R * 0.8, by + Math.sin(a) * R * 0.8 / asp,
                (rnd.nextDouble() - 0.5) * 0.05, 0.025 + rnd.nextDouble() * 0.04, rnd.nextDouble() * 6}, "*'`~,".charAt(rnd.nextInt(5))));
        }
        for (int i = petals.size() - 1; i >= 0; i--) {
            double[] p = petals.get(i).p();
            p[1] += p[3];
            p[0] += p[2] + Math.sin(t * 1.5 + p[4]) * 0.04;
            if (p[1] > rows) { petals.remove(i); continue; }
            glyph(g, petals.get(i).c(), (int) Math.round(p[0]), (int) Math.round(p[1]), PET[p[1] / rows > 0.8 ? 3 : 5]);
        }

        if (!loaded) drawLoader(g, lp);
        else drawMenu(g, mouseX, mouseY, now);
    }

    private boolean bloom(GuiGraphicsExtractor g, int x, int y, double bx, double by, double R, double grow, double rot,
                          double breathe, double lean, double ma, double t, double asp) {
        double dx = x - bx, dy = (y - by) * asp, Rg = R * grow + 1e-4;
        if (Math.abs(dx) > Rg * 1.2 || Math.abs(dy) > Rg * 1.2) return false;
        double rr = Math.sqrt(dx * dx + dy * dy) / Rg, a = Math.atan2(dy, dx);
        if (rr < 0.17) {
            double v = 1 - rr / 0.17, s = hash(x, y + Math.floor(t * 3));
            int ci = Math.min(4, (int) ((v * 0.7 + s * 0.3) * 4.99));
            glyph(g, s > 0.82 ? '*' : RAMP.charAt(6 + Math.min(4, (int) (v * 4.99))), x, y, CORE[ci]);
            return true;
        }
        double p2 = Math.abs(Math.cos(3 * (a - rot * 0.6) + Math.PI / 2));
        double s2 = (0.20 + 0.50 * Math.pow(p2, 1.4)) * breathe;
        if (rr < s2) {
            double I = 0.28 + 0.42 * Math.pow(rr / s2, 1.3);
            if (s2 - rr < 0.045) I = 0.92;
            I = clamp(I);
            glyph(g, RAMP.charAt(Math.min(10, 1 + (int) (I * 9.4))), x, y, PET[Math.min(6, 1 + (int) (I * 5.99))]);
            return true;
        }
        double p1 = Math.abs(Math.cos(3 * (a + rot)));
        double s1 = 0.28 + 0.72 * Math.pow(p1, 1.4);
        s1 += lean * Math.max(0, Math.cos(a - ma));
        s1 *= breathe;
        if (rr < s1) {
            double I = 0.10 + 0.42 * Math.pow(rr / s1, 1.6);
            I += 0.07 * Math.sin(a * 26 + rr * 10);
            if (s1 - rr < 0.05) I = 0.86;
            I = clamp(I);
            glyph(g, RAMP.charAt(Math.min(10, 1 + (int) (I * 9.4))), x, y, PET[Math.min(6, (int) (I * 6.99))]);
            return true;
        }
        return false;
    }

    private void world(GuiGraphicsExtractor g, int x, int y, int cols, int rows, double t, double mask) {
        double u = (double) x / cols + t * 0.006, v = (double) y / rows, TAU = Math.PI * 2;
        double hA = 0.60 + 0.04 * Math.sin(u * TAU * 2 + 1) + 0.025 * Math.sin(u * TAU * 5.3 + 0.4);
        double hB = 0.70 + 0.03 * Math.sin(u * TAU * 3.1 + 2.2) + 0.02 * Math.sin(u * TAU * 7.7);
        double b;
        int[] pal = BG;
        if (v > hB) b = 0.05 + 0.06 * hash(x, y);
        else if (v > hA) { b = 0.08 + 0.08 * hash(x, y); pal = WARM; }
        else {
            double du = fract(u - 0.35 + 0.5) - 0.5;
            du *= 1.7;
            double dv = v - 0.57, d2 = du * du + dv * dv;
            b = 0.05 + 0.16 * Math.exp(-Math.pow((v - 0.62) / 0.15, 2)) + 0.55 * Math.exp(-d2 / 0.0022) + 0.14 * Math.exp(-d2 / 0.02);
            if (v > 0.42 || d2 < 0.03) pal = WARM;
            if (v < 0.42 && hash(x, y) > 0.992) b = 0.30 + 0.25 * Math.sin(t * 2 + hash(y, x) * 60);
        }
        b *= mask;
        int ci = (int) (clamp(b) * 10.99);
        if (ci == 0) return;
        if (b < 0.45) ci = Math.min(ci, 3);
        glyph(g, RAMP.charAt(ci), x, y, pal[Math.min(4, (int) (clamp(b) * 7))]);
    }

    private void glyph(GuiGraphicsExtractor g, char c, int cx, int cy, int color) {
        if (c == ' ') return;
        int w = c < 128 ? charW[c] : font.width(String.valueOf(c));
        g.text(font, String.valueOf(c), cx * CW + (CW - w) / 2 + 1, cy * CH, color, false);
    }

    private void drawLoader(GuiGraphicsExtractor g, double lp) {
        int cx = width / 2, y = height - 64;
        double fake = Math.min(1, lp * 1.04 + 0.03 * Math.sin(lp * 20));
        int n = 28, f = (int) Math.round(n * fake);
        String k = "f l o w e r   c l i e n t";
        g.text(font, k, cx - font.width(k) / 2, y, DIM, false);
        String done = "[" + "#".repeat(f), rest = ".".repeat(n - f) + "] " + String.format("%3d%%", (int) (fake * 100));
        int bw = font.width(done + rest);
        g.text(font, done, cx - bw / 2, y + 14, ROSE, false);
        g.text(font, rest, cx - bw / 2 + font.width(done), y + 14, FAINT | 0xFF000000, false);
        String task = "> " + TASKS[Math.min(TASKS.length - 1, (int) (lp * TASKS.length))];
        g.text(font, task, cx - font.width(task) / 2, y + 28, MAUVE, false);
    }

    private void drawMenu(GuiGraphicsExtractor g, int mx, int my, long now) {
        float in = (float) ease(clamp((now - loadedAt - 300) / 700.0));
        int L = Math.max(16, width * 7 / 100);
        int top = Math.max(24, height * 17 / 100);
        int slide = (int) ((1 - in) * 16);

        // eyebrow + title
        String eyebrow = "minecraft " + version("minecraft") + " · fabric";
        g.text(font, eyebrow, L - slide, top, alpha(DIM, in), false);
        g.fill(L + font.width(eyebrow) + 6 - slide, top + 4, L + font.width(eyebrow) + 46 - slide, top + 5, alpha(FAINT, in));
        g.pose().pushMatrix();
        g.pose().translate(L - slide, top + 14);
        g.pose().scale(4f, 4f);
        g.text(font, "Flower", 0, 0, alpha(BONE, in), false);
        g.text(font, ".", font.width("Flower"), 0, alpha(ROSE, in), false);
        g.pose().popMatrix();

        // typed splash
        String s = "“" + SPLASHES[(int) ((now - loadedAt) / 6000 % SPLASHES.length)] + "”";
        long ph = (now - loadedAt) % 6000;
        int shown = ph < 3600 + s.length() * 38L ? (int) Math.min(s.length(), ph / 38) : (int) Math.max(0, s.length() - (ph - 3600 - s.length() * 38L) / 18);
        String typed = s.substring(0, Math.max(0, Math.min(s.length(), shown)));
        g.text(font, typed, L - slide, top + 54, alpha(0xFFD9A3B5, in), false);
        if ((now / 500) % 2 == 0) g.fill(L - slide + font.width(typed) + 1, top + 53, L - slide + font.width(typed) + 2, top + 62, alpha(ROSE, in));

        // menu
        int rowH = 22, y0 = top + 76;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int y = y0 + i * rowH;
            float a = (float) ease(clamp((now - loadedAt - 550 - i * 90) / 450.0));
            boolean hov = mx >= L && mx < L + 200 && my >= y - 3 && my < y + rowH - 4;
            if (hov && sel != i) select(i, now);
            boolean on = sel == i;
            under[i] += ((on ? 1f : 0f) - under[i]) * 0.25f;
            int off = (int) ((1 - a) * 14) + (int) (under[i] * 6);
            g.text(font, "→", L - 2 + (int) (under[i] * 4) - (int) ((1 - a) * 14), y + 3, alpha(ROSE, a * under[i]), false);
            g.text(font, String.format("%02d", i + 1), L + 10 + off, y + 3, alpha(on ? ROSE : DIM, a), false);
            String label = scrambled(e.label(), on ? selAt : now - 10_000, now);
            float press = clamp((now - pressAt[i]) / 250f);
            float sc = 1.5f * (pressAt[i] > 0 && press < 1 ? 0.96f + 0.04f * press : 1f);
            g.pose().pushMatrix();
            g.pose().translate(L + 28 + off, y);
            g.pose().scale(sc, sc);
            g.text(font, label, 0, 0, alpha(on ? BONE : 0xFFCFC4CC, a), false);
            g.pose().popMatrix();
            int lw = (int) (font.width(e.label()) * 1.5f);
            g.text(font, e.hint(), L + 40 + off + lw, y + 4, alpha(FAINT | 0xFF000000, a * (0.4f + 0.6f * under[i])), false);
            g.fill(L + 28 + off, y + 14, L + 28 + off + (int) (lw * under[i]), y + 15, alpha(ROSE, a));
        }

        // boot log
        int ly = y0 + entries.size() * rowH + 8;
        for (int i = 0; i < log.size() && ly + i * 10 + 9 < height - 26; i++) {
            String[] line = log.get(i);
            long st = Long.parseLong(line[2]);
            int chars = (int) clamp((now - st) / 14.0, 0, line[0].length());
            String txt = line[0].substring(0, chars);
            g.text(font, txt, L - slide, ly + i * 10, alpha(DIM, in), false);
            if (chars >= line[0].length() && "1".equals(line[1]))
                g.text(font, " ok", L - slide + font.width(txt), ly + i * 10, alpha(OK, in), false);
        }

        // account + status bar
        String acct = minecraft.getUser().getName();
        int aw = font.width(acct + "  ● online");
        g.text(font, acct, width - L - aw, 14, alpha(MAUVE, in), false);
        g.text(font, "  ●", width - L - aw + font.width(acct), 14, alpha(OK, in), false);
        g.text(font, " online", width - L - font.width(" online"), 14, alpha(DIM, in), false);

        g.fill(L, height - 22, width - L, height - 21, alpha(0xFF1A171D, in));
        String left = "fps " + minecraft.getFps() + "  ·  fabric " + version("fabricloader") + "  ·  flower v" + version("flowerclient").split("\\+")[0];
        g.text(font, left, L, height - 14, alpha(DIM, in), false);
        String right = "© mojang ab — not affiliated  ·  [v] vanilla menu";
        if (font.width(left) + font.width(right) + 24 > width - 2 * L) right = "[v] vanilla menu";
        g.text(font, right, width - L - font.width(right), height - 14, alpha(FAINT | 0xFF000000, in), false);
    }

    // ------------------------------------------------------------------ menu logic

    private void onLoaded(long at) {
        loadedAt = at;
        long base = at + 900;
        log.clear();
        log.add(new String[]{"> fabric loader " + version("fabricloader") + " ........", "1", String.valueOf(base)});
        log.add(new String[]{"> flower hud · cosmetics ......", "1", String.valueOf(base + 600)});
        log.add(new String[]{"> minecraft " + version("minecraft") + " ................", "1", String.valueOf(base + 1200)});
        if (sel < 0) { sel = 0; selAt = at + 1200; }
    }

    private void select(int i, long now) {
        if (i == sel) return;
        sel = i;
        selAt = now;
        pulse = Math.min(1f, pulse + 0.6f);
    }

    private void activate(int i) {
        select(i, dev.flowerclient.cosmetics.Cosmetics.now());
        pressAt[i] = dev.flowerclient.cosmetics.Cosmetics.now();
        pulse = 1.6f;
        Entry e = entries.get(i);
        if (e.open() == null) { minecraft.stop(); return; }
        minecraft.setScreenAndShow(e.open().get());
    }

    private String scrambled(String text, long start, long now) {
        double p = clamp((now - start) / 420.0);
        if (p >= 1) return text;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            b.append(c == ' ' || p > (double) i / text.length() + 0.12 ? c : GLYPHS.charAt(rnd.nextInt(GLYPHS.length())));
        }
        return b.toString();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (loadedAt < 0) { loadedAt = dev.flowerclient.cosmetics.Cosmetics.now() - 1100; onLoaded(loadedAt); return true; }
        int L = Math.max(16, width * 7 / 100), top = Math.max(24, height * 17 / 100), y0 = top + 76;
        for (int i = 0; i < entries.size(); i++) {
            int y = y0 + i * 22;
            if (e.x() >= L && e.x() < L + 200 && e.y() >= y - 3 && e.y() < y + 18) { activate(i); return true; }
        }
        String right = "[v] vanilla menu";
        if (e.y() >= height - 18 && e.x() >= width - L - font.width(right)) { openVanilla(); return true; }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (loadedAt < 0) { onLoaded(dev.flowerclient.cosmetics.Cosmetics.now() - 1100); return true; }
        long now = dev.flowerclient.cosmetics.Cosmetics.now();
        switch (e.key()) {
            case 264, 83 -> { select(Math.floorMod(sel + 1, entries.size()), now); return true; }  // down / S
            case 265, 87 -> { select(Math.floorMod(sel - 1, entries.size()), now); return true; }  // up / W
            case 257, 335, 32 -> { activate(Math.max(0, sel)); return true; }                    // enter / space
            case 86 -> { openVanilla(); return true; }                                          // V
            default -> { return super.keyPressed(e); }
        }
    }

    private void openVanilla() {
        bypassOnce = true;
        minecraft.setScreenAndShow(new TitleScreen());
    }

    // ------------------------------------------------------------------ helpers

    private static String version(String mod) {
        return FabricLoader.getInstance().getModContainer(mod)
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }
    private static double fract(double x) { return x - Math.floor(x); }
    private static double hash(double x, double y) { return fract(Math.sin(x * 12.9898 + y * 78.233) * 43758.5453); }
    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static double clamp(double v, double a, double b) { return v < a ? a : v > b ? b : v; }
    private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static double ease(double t) { return 1 - Math.pow(1 - t, 3); }
    private static double smooth(double a, double b, double x) { double t = clamp((x - a) / (b - a)); return t * t * (3 - 2 * t); }
    private static int alpha(int argb, double mul) {
        int a = (int) (((argb >>> 24) & 255) * Math.max(0, Math.min(1, mul)));
        return (a << 24) | (argb & 0xFFFFFF);
    }
}
