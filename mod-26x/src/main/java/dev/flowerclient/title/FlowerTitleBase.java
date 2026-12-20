package dev.flowerclient.title;

import dev.flowerclient.cosmetics.Cosmetics;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import net.fabricmc.loader.api.FabricLoader;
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
import java.util.function.Supplier;

/**
 * Flower 2.0 title screen: an animated pixel-art scene (the same one the launcher shows, picked in the
 * launcher's Appearance settings) with a column of glass buttons, a "new in 2.0" card and a welcome
 * note the first time it opens. Version-specific subclasses only bridge the render method signatures.
 */
public abstract class FlowerTitleBase extends Screen {
    private static final int WHITE = 0xFFFFFFFF, T2 = 0xFFD6DCEA, T3 = 0xFF9AA5BD, ROSE = 0xFFFF8FB6, MINT = 0xFF7CF5C8;

    /** Set to open the vanilla title screen once (the swap mixin respects it). */
    public static boolean bypassOnce;
    private static boolean welcomed;
    private static final PixelBg BG = Glass.SCENE;

    private record Entry(String label, String hint, String key, Supplier<Screen> open) {}

    private final List<Entry> entries = new ArrayList<>();
    private final long t0 = Cosmetics.now();
    private final boolean showWelcome;
    private int sel = 0;
    private final float[] hov = new float[5];
    private final long[] pressAt = new long[5];

    protected FlowerTitleBase() {
        super(Component.literal("Flower"));
        showWelcome = !welcomed;
        welcomed = true;
    }

    @Override
    protected void init() {
        Glass.reload();
        BG.configure(Glass.background, Glass.animated);
        entries.clear();
        entries.add(new Entry("Singleplayer", "Your worlds", "Enter", () -> new SelectWorldScreen(this)));
        entries.add(new Entry("Multiplayer", "Servers and friends", "", () -> new JoinMultiplayerScreen(this)));
        entries.add(new Entry("Wardrobe", "Capes, halos and name styles", "K", () -> new CosmeticsScreen(this)));
        entries.add(new Entry("Options", "Video, controls and sound", "", () -> new OptionsScreen(this, minecraft.options)));
        entries.add(new Entry("Quit game", "See you soon", "", null));
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------ layout
    private int left() { return Math.max(14, width * 6 / 100); }
    private int top() { return Math.max(16, height * 13 / 100); }
    private int btnW() { return Math.max(170, Math.min(230, width * 36 / 100)); }
    private static final int BTN_H = 30, GAP = 5;
    private int btnY(int i) { return top() + 54 + i * (BTN_H + GAP); }
    private boolean over(int i, double mx, double my) { int x = left(), y = btnY(i); return mx >= x && mx < x + btnW() && my >= y && my < y + BTN_H; }

    // ------------------------------------------------------------------ drawing
    protected void drawBackground(GuiGraphicsExtractor g) {
        BG.draw(g, width, height, Cosmetics.now());
        // darken behind the menu column so text stays readable on bright scenes
        int span = Math.max(1, width / 2);
        for (int x = 0; x < span; x += 2) g.fill(x, 0, x + 2, height, Glass.a(0xFF030614, 0.5f * (1f - (float) x / span)));
        for (int y = 0; y < 30; y++) g.fill(0, y, width, y + 1, Glass.a(0xFF030614, 0.35f * (1f - y / 30f)));
    }

    protected void draw(GuiGraphicsExtractor g, int mx, int my) {
        long now = Cosmetics.now();
        float in = ease((now - t0) / 700f);
        int L = left(), T = top();
        int slide = (int) ((1 - in) * 14);

        // wordmark: pixel flower + "Flower" + 2.0 pill
        flowerMark(g, L - slide, T + 2, in);
        g.pose().pushMatrix();
        g.pose().translate(L + 30 - slide, T);
        g.pose().scale(3.2f, 3.2f);
        g.text(font, "Flower", 0, 0, Glass.a(WHITE, in), true);
        g.pose().popMatrix();
        int px = L + 30 + (int) (font.width("Flower") * 3.2f) + 6 - slide;
        Glass.pane(g, px, T + 2, px + font.width("2.0") + 12, T + 15, 6, 0, 1, in, false);
        g.text(font, "2.0", px + 6, T + 5, Glass.a(WHITE, in), false);
        g.text(font, "Minecraft " + version("minecraft") + "  with Fabric", L - slide, T + 38, Glass.a(T3, in), false);

        // menu
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            float a = ease((now - t0 - 140 - i * 70) / 520f);
            boolean on = over(i, mx, my) || (sel == i && !anyHover(mx, my));
            if (over(i, mx, my)) sel = i;
            hov[i] += ((on ? 1f : 0f) - hov[i]) * 0.22f;
            float press = pressAt[i] > 0 ? Math.min(1f, (now - pressAt[i]) / 220f) : 1f;
            int x = L + (int) ((1 - a) * 22) + (int) (hov[i] * 4), y = btnY(i);
            int w = btnW() - (press < 1 ? (int) ((1 - press) * 6) : 0);
            boolean primary = i == 0;
            Glass.pane(g, x, y, x + w, y + BTN_H, 10, hov[i], primary ? 1f : 0f, a, false);
            g.pose().pushMatrix();
            g.pose().translate(x + 12, y + 5);
            g.pose().scale(1.15f, 1.15f);
            g.text(font, e.label(), 0, 0, Glass.a(WHITE, a), true);
            g.pose().popMatrix();
            g.text(font, e.hint(), x + 12, y + 18, Glass.a(primary ? 0xFFFFE3EE : T2, a * (0.7f + 0.3f * hov[i])), false);
            if (!e.key().isEmpty()) {
                int kw = font.width(e.key()) + 8, kx = x + w - kw - 8;
                Glass.round(g, kx, y + 9, kx + kw, y + 21, 4, Glass.a(0x40FFFFFF, a));
                g.text(font, e.key(), kx + 4, y + 11, Glass.a(WHITE, a), false);
            } else {
                g.text(font, ">", x + w - 14 + (int) (hov[i] * 3), y + 11, Glass.a(WHITE, a * hov[i]), false);
            }
        }

        // small actions under the menu
        int by = btnY(entries.size()) + 4;
        float ba = ease((now - t0 - 560) / 500f);
        String vtxt = "Vanilla menu  V";
        int vw = font.width(vtxt) + 18;
        boolean vh = mx >= L && mx < L + vw && my >= by && my < by + 18;
        Glass.pane(g, L, by, L + vw, by + 18, 9, vh ? 1 : 0, 0, ba, false);
        g.text(font, vtxt, L + 9, by + 5, Glass.a(T2, ba), false);

        // right column card
        if (width >= 480) {
            float ca = ease((now - t0 - 300) / 600f);
            int cw = Math.min(190, width * 30 / 100), cx = width - L - cw + (int) ((1 - ca) * 18), cy = T + 2;
            Glass.pane(g, cx, cy, cx + cw, cy + 92, 12, 0, 0, ca, true);
            g.pose().pushMatrix();
            g.pose().translate(cx + cw - 58, cy - 4);
            g.pose().scale(3f, 3f);
            g.text(font, "2.0", 0, 0, Glass.a(0xFFFFFFFF, ca * 0.16f), false);
            g.pose().popMatrix();
            g.text(font, "New in Flower 2.0", cx + 12, cy + 11, Glass.a(WHITE, ca), true);
            String[] lines = {"Each version has its own mods", "Mods update when you press Play", "Glass menus, pick a background", "Wardrobe moved to K"};
            for (int i = 0; i < lines.length; i++) {
                g.fill(cx + 12, cy + 31 + i * 13, cx + 15, cy + 34 + i * 13, Glass.a(MINT, ca));
                g.text(font, lines[i], cx + 20, cy + 28 + i * 13, Glass.a(T2, ca), false);
            }
            // account pill
            String name = minecraft.getUser().getName();
            int aw = font.width(name) + 24, ax = width - L - aw, ay = height - 34;
            Glass.pane(g, ax, ay, ax + aw, ay + 18, 9, 0, 0, ca, false);
            g.fill(ax + 8, ay + 7, ax + 12, ay + 11, Glass.a(MINT, ca));
            g.text(font, name, ax + 16, ay + 5, Glass.a(WHITE, ca), false);
        }

        // footer
        g.text(font, "Flower " + version("flowerclient").split("\\+")[0] + "   " + minecraft.getFps() + " fps", L, height - 14, Glass.a(T3, in), false);
        String right = "Not affiliated with Mojang or Microsoft";
        g.text(font, right, width - L - font.width(right), height - 14, Glass.a(0xFF6F7A92, in), false);

        if (showWelcome) welcome(g, now);
    }

    private boolean anyHover(double mx, double my) {
        for (int i = 0; i < entries.size(); i++) if (over(i, mx, my)) return true;
        return false;
    }

    private void welcome(GuiGraphicsExtractor g, long now) {
        long t = now - t0 - 900;
        if (t < 0 || t > 6500) return;
        float a = t < 500 ? ease(t / 500f) : t > 6000 ? 1 - (t - 6000) / 500f : 1;
        String title = "Welcome to Flower 2.0", sub = "Press K any time for your wardrobe";
        int w = Math.max(font.width(title), font.width(sub)) + 44, x = (width - w) / 2, y = 10 + (int) ((1 - a) * -14);
        Glass.pane(g, x, y, x + w, y + 30, 15, 0, 0, a, true);
        flowerMark(g, x + 8, y + 7, a * 0.9f);
        g.text(font, title, x + 34, y + 6, Glass.a(WHITE, a), false);
        g.text(font, sub, x + 34, y + 17, Glass.a(T2, a), false);
        int bar = (int) ((w - 40) * (1 - Math.min(1f, t / 6500f)));
        g.fill(x + 20, y + 28, x + 20 + bar, y + 29, Glass.a(0xFFFFFFFF, a * 0.5f));
    }

    /** A five-petal pixel flower, 18x18. */
    private static void flowerMark(GuiGraphicsExtractor g, int x, int y, float a) {
        int[][] petals = {{6, 0}, {12, 5}, {10, 12}, {2, 12}, {0, 5}};
        for (int[] p : petals) {
            Glass.round(g, x + p[0], y + p[1], x + p[0] + 7, y + p[1] + 7, 3, Glass.a(0xFFFF8FB6, a));
            g.fill(x + p[0] + 2, y + p[1] + 1, x + p[0] + 5, y + p[1] + 3, Glass.a(0xFFFFD1E3, a));
        }
        Glass.round(g, x + 6, y + 6, x + 13, y + 13, 3, Glass.a(0xFFFFE7A6, a));
    }

    // ------------------------------------------------------------------ input
    private void activate(int i) {
        sel = i;
        pressAt[i] = Cosmetics.now();
        Entry e = entries.get(i);
        if (e.open() == null) { minecraft.stop(); return; }
        minecraft.setScreenAndShow(e.open().get());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        for (int i = 0; i < entries.size(); i++) if (over(i, e.x(), e.y())) { activate(i); return true; }
        int L = left(), by = btnY(entries.size()) + 4, vw = font.width("Vanilla menu  V") + 18;
        if (e.x() >= L && e.x() < L + vw && e.y() >= by && e.y() < by + 18) { openVanilla(); return true; }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        switch (e.key()) {
            case 264, 83 -> { sel = Math.floorMod(sel + 1, entries.size()); return true; }   // down / S
            case 265, 87 -> { sel = Math.floorMod(sel - 1, entries.size()); return true; }   // up / W
            case 257, 335, 32 -> { activate(Math.max(0, sel)); return true; }               // enter / space
            case 75 -> { activate(2); return true; }                                         // K: wardrobe
            case 86 -> { openVanilla(); return true; }                                       // V
            default -> { return super.keyPressed(e); }
        }
    }

    private void openVanilla() {
        bypassOnce = true;
        minecraft.setScreenAndShow(new TitleScreen());
    }

    // ------------------------------------------------------------------ helpers
    private static String version(String mod) {
        return FabricLoader.getInstance().getModContainer(mod).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }
    private static float ease(float t) { t = t < 0 ? 0 : Math.min(1, t); return 1 - (1 - t) * (1 - t) * (1 - t); }
}
