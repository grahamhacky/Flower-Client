package dev.flowerclient.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Flower's drawing kit: frosted panes, red buttons, switches, text, and values that glide instead of jumping.
 */
public final class A {
    private A() {}

    public static final int BG = 0xFF0C070D, INK = 0xFFF6EAF0, T2 = 0xFFB9A6B2, T3 = 0xFF8F7B88, LINE = 0xFF3B2A37, DARK = 0xFF14060D;
    public static final int ROSE = 0xFFFF7AA8, SUN = 0xFFFFC04A, CORN = 0xFF83A6FF, LEAF = 0xFF8FE09A, POPPY = 0xFFFF7356, RED = 0xFFFF6470;
    public static final int BERRY = 0xFFFF4D5E, ICE = 0xFFA9C8FF, CANDLE = 0xFFFFD27A;
    public static final int[] SWATCHES = {CANDLE, BERRY, ICE, 0xFFFFFFFF, LEAF, 0xFFFF9A5C, 0xFFC09BFF, ROSE};

    // the menus: clear panels on frosted glass. Red is the main button and "this is on", gold is only light. Same as the launcher
    public static final int PAGE = 0xFF141D45, DEEP = 0x1EFFFFFF, HOVER = 0x30FFFFFF, LIFT = 0x3CFFFFFF, DEEPER = 0x78050A22, TRACK = 0x40FFFFFF, SHEET = 0xD8172350,
        GO = 0xFFE0283F, GOLD = 0xFFFFD27A, WHITE = 0xFFFFFFFF, SOFT = 0xFFC9D4F2, OINK = 0xFFFFFFFF;

    /** Values that glide to where they should be. Each has a name, and moves by time, so it looks the same at 60 and 400 FPS. */
    private static final java.util.Map<String, float[]> GLIDE = new java.util.HashMap<>();
    private static final long ZERO = System.nanoTime();
    public static float to(String name, float target, float speed) { return to(name, target, speed, target); }
    public static float to(String name, float target, float speed, float start) {
        float now = (System.nanoTime() - ZERO) / 1e9f;
        float[] v = GLIDE.computeIfAbsent(name, n -> new float[]{start, now});
        float dt = Math.min(.1f, now - v[1]);
        if (now - v[1] > 1.5f) v[0] = start; // not drawn for a while: begin again instead of gliding from an old place
        v[1] = now;
        v[0] += (target - v[0]) * (1 - (float) Math.exp(-speed * dt));
        if (Math.abs(target - v[0]) < .002f) v[0] = target;
        return v[0];
    }
    public static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t)); int c = 0;
        for (int s = 0; s < 32; s += 8) { int x = a >>> s & 255, y = b >>> s & 255; c |= Math.round(x + (y - x) * t) << s; }
        return c;
    }
    /** Eases out past the end a little and settles back. */
    public static float spring(float t) { t = Math.max(0f, Math.min(1f, t)); float u = t - 1; return 1 + 2.2f * u * u * u + 1.2f * u * u; }

    private static final Style UI = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "ui")));
    private static final Style UIBOLD = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "uibold")));
    private static final Style HUD = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "hud")));
    private static final Style MONO = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "mono")));

    public static Component mono(String s) { return Component.literal(s).withStyle(MONO); }
    /** The bold face with every digit equally wide, so a changing number doesn't wobble. */
    public static Component hud(String s) { return Component.literal(s).withStyle(HUD); }
    public static Component bold(String s) { return Component.literal(s).withStyle(UIBOLD); }
    public static Component ui(String s) { return Component.literal(s).withStyle(UI); }

    private static final int[] LARGE = {4, 3, 2, 1, 1};

    /** A block with round corners. Rows never overlap, so see-through colours stay even. */
    private static void round(GuiGraphics g, int x0, int y0, int x1, int y1, int[] in, int c) {
        int n = in.length;
        for (int i = 0; i < n; i++) { g.fill(x0 + in[i], y0 + i, x1 - in[i], y0 + i + 1, c); g.fill(x0 + in[i], y1 - i - 1, x1 - in[i], y1 - i, c); }
        g.fill(x0, y0 + n, x1, y1 - n, c);
    }

    // Every smooth shape comes from one picture, kit.png (128x128 units, made by the art scripts), cut into nine so corners never stretch.
    private static final Identifier KIT = Identifier.fromNamespaceAndPath("flowerclient", "textures/gui/kit.png"), ICONS = Identifier.fromNamespaceAndPath("flowerclient", "textures/gui/icons.png");
    private static void hollow(GuiGraphics g, int u, int v, int size, int b, int x, int y, int w, int h, int c) { nine(g, u, v, size, b, x, y, w, h, c, false); }
    private static void nine(GuiGraphics g, int u, int v, int size, int b, int x, int y, int w, int h, int c) { nine(g, u, v, size, b, x, y, w, h, c, true); }
    private static void nine(GuiGraphics g, int u, int v, int size, int b, int x, int y, int w, int h, int c, boolean middle) {
        if (w <= 0 || h <= 0 || c >>> 24 == 0) return;
        int bx = Math.min(b, w / 2), by = Math.min(b, h / 2), in = size - 2 * b;
        int[] dx = {x, x + bx, x + w - bx, x + w}, dy = {y, y + by, y + h - by, y + h}, su = {u, u + b, u + size - b}, sw = {b, in, b};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            if (i == 1 && j == 1 && !middle) continue;
            int pw = dx[i + 1] - dx[i], ph = dy[j + 1] - dy[j];
            if (pw > 0 && ph > 0) g.blit(RenderPipelines.GUI_TEXTURED, KIT, dx[i], dy[j], (float) su[i], (float) (v + su[j] - u), pw, ph, sw[i], sw[j], 128, 128, c);
        }
    }
    /** A block with smooth round corners. */
    public static void px(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        if (Math.min(x1 - x0, y1 - y0) < 9) nine(g, 40, 0, 8, 3, x0, y0, x1 - x0, y1 - y0, c); else nine(g, 0, 0, 16, 5, x0, y0, x1 - x0, y1 - y0, c);
    }
    /** A light line around the inside of that block, brightest along the top. */
    public static void edge(GuiGraphics g, int x0, int y0, int x1, int y1, int c) { hollow(g, 20, 0, 16, 5, x0, y0, x1 - x0, y1 - y0, c); }
    /** The same shape as an outline, just outside the block. */
    public static void ring(GuiGraphics g, int x0, int y0, int x1, int y1, int c) { hollow(g, 0, 48, 20, 7, x0 - 2, y0 - 2, x1 - x0 + 4, y1 - y0 + 4, c); }
    public static void shade(GuiGraphics g, int x0, int y0, int x1, int y1, int grow, int c) { nine(g, 60, 20, 48, 22, x0 - grow, y0 - grow, x1 - x0 + 2 * grow, y1 - y0 + 2 * grow, c); }
    public static void dot(GuiGraphics g, float cx, float cy, float r, int c) {
        g.pose().pushMatrix(); g.pose().translate(cx - r, cy - r); g.pose().scale(r / 5, r / 5);
        g.blit(RenderPipelines.GUI_TEXTURED, KIT, 0, 0, 52f, 0f, 10, 10, 10, 10, 128, 128, c);
        g.pose().popMatrix();
    }

    private static final java.util.List<String> ICON = java.util.List.of("target", "reach", "combo", "pops", "hitcolor", "crosshair", "cps", "keystrokes", "counter", "armor", "fps", "ping", "coords", "direction", "speed", "effects", "biome", "server", "day", "clock", "memory", "togglesprint", "discord", "zoom", "features", "move", "wardrobe", "setups", "edit", "close", "back", "heart", "key", "reset", "check", "play", "world", "people", "options", "quit");
    /** A line icon in a square of this size. Every module has one named after its id. */
    public static void icon(GuiGraphics g, String name, float x, float y, float size, int c) {
        int i = ICON.indexOf(name), rows = (ICON.size() + 7) / 8;
        if (i < 0 || c >>> 24 == 0) return;
        g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(size / 24, size / 24);
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, 0, 0, i % 8 * 24f, i / 8 * 24f, 24, 24, 24, 24, 192, rows * 24, c);
        g.pose().popMatrix();
    }

    /** A smooth round-ended bar, filled up to f. */
    public static void meter(GuiGraphics g, int x, int y, int w, int h, float f, int c, int track) {
        px(g, x, y, x + w, y + h, track);
        float fw = w * Math.max(0, Math.min(1, f));
        if (fw < .5f) return;
        g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(fw / Math.max(h, Math.round(fw)), 1);
        px(g, 0, 0, Math.max(h, Math.round(fw)), h, c);
        if (h > 4) g.fill(2, 1, Math.max(h, Math.round(fw)) - 2, 2, a(0x58FFFFFF, (c >>> 24) / 255f));
        g.pose().popMatrix();
    }
    /** Black or white, whichever reads better on a colour. */
    public static int on(int c) { return (c >> 16 & 255) * .3f + (c >> 8 & 255) * .59f + (c & 255) * .11f > 160 ? 0xFF141D45 : WHITE; }

    /** A pane of frosted glass on a canvas W x H. Over a world the game itself is already blurred, elsewhere the frosted scene shows through. */
    public static void glass(GuiGraphics g, int x0, int y0, int x1, int y1, int W, int H, boolean world) {
        shade(g, x0, y0 + 3, x1, y1 + 3, 10, 0x78020518);
        if (world) nine(g, 0, 20, 24, 8, x0, y0, x1 - x0, y1 - y0, 0x96101A44);
        else {
            int n = LARGE.length;
            for (int i = 0; i < n; i++) { Art.frost(g, x0 + LARGE[i], y0 + i, x1 - LARGE[i], y0 + i + 1, W, H); Art.frost(g, x0 + LARGE[i], y1 - i - 1, x1 - LARGE[i], y1 - i, W, H); }
            Art.frost(g, x0, y0 + n, x1, y1 - n, W, H);
            round(g, x0, y0, x1, y1, LARGE, 0x94101A44);
        }
        hollow(g, 28, 20, 24, 8, x0, y0, x1 - x0, y1 - y0, 0x80FFFFFF);
    }

    /** The red button. Only ever used for the main thing to do. */
    public static void go(GuiGraphics g, String s, int x, int y, int w, int h, boolean over) {
        red(g, x, y, w, h, over, 1f);
        b(g, s, x + (w - wb(s)) / 2, y + h / 2 - 4, WHITE);
    }
    public static void red(GuiGraphics g, int x, int y, int w, int h, boolean over, float alpha) {
        px(g, x, y, x + w, y + h, a(over ? 0xFFF0465A : GO, alpha));
        px(g, x + 1, y + 1, x + w - 1, y + h / 2 + 1, a(0x20FFFFFF, alpha)); edge(g, x, y, x + w, y + h, a(0x78FFFFFF, alpha));
    }
    public static void button(GuiGraphics g, String s, int x, int y, int w, int h, boolean over, int c) {
        px(g, x, y, x + w, y + h, over ? 0x58FFFFFF : c); edge(g, x, y, x + w, y + h, over ? 0x70FFFFFF : 0x30FFFFFF); b(g, s, x + (w - wb(s)) / 2, y + h / 2 - 4, WHITE);
    }
    /** A real switch, 24x13: red and to the right is on. */
    public static void sw(GuiGraphics g, int x, int y, boolean on, int track) {
        sw(g, x, y, on ? 1f : 0f, track);
    }
    /** The same switch part of the way across, k = 0 to 1. The knob stretches as it slides. */
    public static void sw(GuiGraphics g, int x, int y, float k, int track) {
        px(g, x, y, x + 24, y + 13, mix(track, GO, k));
        float mid = 1 - Math.abs(k * 2 - 1);
        g.pose().pushMatrix(); g.pose().translate(x + 2 + k * 11 - mid, y + 2); g.pose().scale(1 + mid * .22f, 1);
        dot(g, 4.5f, 4.5f, 4.5f, WHITE);
        g.pose().popMatrix();
    }

    public static int w(String s) { return Minecraft.getInstance().font.width(ui(s)); }
    public static int wb(String s) { return Minecraft.getInstance().font.width(bold(s)); }
    public static void t(GuiGraphics g, String s, int x, int y, int c) { g.drawString(Minecraft.getInstance().font, ui(s), x, y, c, false); }
    public static void b(GuiGraphics g, String s, int x, int y, int c) { g.drawString(Minecraft.getInstance().font, bold(s), x, y, c, false); }
    public static void tr(GuiGraphics g, String s, int right, int y, int c) { t(g, s, right - w(s), y, c); }

    public static void big(GuiGraphics g, String s, float x, float y, float scale, int c) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        b(g, s, 0, 0, c);
        g.pose().popMatrix();
    }

    public static void big(GuiGraphics g, String s, float x, float y, float scale, int c, boolean bold) {
        if (bold) { big(g, s, x, y, scale, c); return; }
        g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(scale, scale); t(g, s, 0, 0, c); g.pose().popMatrix();
    }

    public static int a(int argb, float mul) {
        int al = (int) (((argb >>> 24) & 255) * Math.max(0f, Math.min(1f, mul)));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    public static float ease(float t) { t = Math.max(0f, Math.min(1f, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }

    /** A panel with its title above it. */
    public static void box(GuiGraphics g, int x0, int y0, int x1, int y1, String title, int c) {
        px(g, x0, y0, x1, y1, c);
        if (title != null) b(g, title, x0 + 1, y0 - 12, WHITE);
    }

    public static void img(GuiGraphics g, Identifier id, float x, float y, float scale, int w, int h, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, w, h, w, h, w, h, color);
        g.pose().popMatrix();
    }
}
