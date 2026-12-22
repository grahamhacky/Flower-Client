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
    public static final int[] SWATCHES = {ROSE, SUN, CORN, LEAF, 0xFFB98AFF, POPPY, 0xFF5FD6CF, INK};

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
    private static final Style MONO = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "mono")));

    public static Component mono(String s) { return Component.literal(s).withStyle(MONO); }
    public static Component bold(String s) { return Component.literal(s).withStyle(UIBOLD); }
    public static Component ui(String s) { return Component.literal(s).withStyle(UI); }

    private static final int[] SMALL = {2, 1}, LARGE = {5, 3, 2, 1, 1};

    /** A block with round corners. Rows never overlap, so see-through colours stay even. */
    private static void round(GuiGraphics g, int x0, int y0, int x1, int y1, int[] in, int c) {
        int n = in.length;
        for (int i = 0; i < n; i++) { g.fill(x0 + in[i], y0 + i, x1 - in[i], y0 + i + 1, c); g.fill(x0 + in[i], y1 - i - 1, x1 - in[i], y1 - i, c); }
        g.fill(x0, y0 + n, x1, y1 - n, c);
    }
    public static void px(GuiGraphics g, int x0, int y0, int x1, int y1, int c) { round(g, x0, y0, x1, y1, SMALL, c); }
    /** The same shape as an outline, just outside the block. */
    public static void ring(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0 + 1, y0 - 1, x1 - 1, y0, c); g.fill(x0 + 1, y1, x1 - 1, y1 + 1, c); g.fill(x0 - 1, y0 + 1, x0, y1 - 1, c); g.fill(x1, y0 + 1, x1 + 1, y1 - 1, c);
    }

    /** A pane of frosted glass on a canvas W x H. Over a world the game itself is already blurred, elsewhere the frosted scene shows through. */
    public static void glass(GuiGraphics g, int x0, int y0, int x1, int y1, int W, int H, boolean world) {
        for (int i = 1; i <= 5; i++) round(g, x0 - i, y0 - i + 3, x1 + i, y1 + i + 3, LARGE, 0x0C020518);
        if (!world) {
            int n = LARGE.length;
            for (int i = 0; i < n; i++) { Art.frost(g, x0 + LARGE[i], y0 + i, x1 - LARGE[i], y0 + i + 1, W, H); Art.frost(g, x0 + LARGE[i], y1 - i - 1, x1 - LARGE[i], y1 - i, W, H); }
            Art.frost(g, x0, y0 + n, x1, y1 - n, W, H);
        }
        round(g, x0, y0, x1, y1, LARGE, world ? 0x88101A44 : 0x94101A44);
        g.fill(x0 + 5, y0, x1 - 5, y0 + 1, 0x70FFFFFF); g.fill(x0 + 5, y1 - 1, x1 - 5, y1, 0x1CFFFFFF);
        g.fill(x0, y0 + 5, x0 + 1, y1 - 5, 0x28FFFFFF); g.fill(x1 - 1, y0 + 5, x1, y1 - 5, 0x28FFFFFF);
    }

    /** The red button. Only ever used for the main thing to do. */
    public static void go(GuiGraphics g, String s, int x, int y, int w, int h, boolean over) {
        red(g, x, y, w, h, over, 1f);
        b(g, s, x + (w - wb(s)) / 2, y + h / 2 - 4, WHITE);
    }
    public static void red(GuiGraphics g, int x, int y, int w, int h, boolean over, float alpha) {
        px(g, x, y, x + w, y + h, a(over ? 0xFFF0465A : GO, alpha));
        g.fill(x + 1, y + 1, x + w - 1, y + h / 2, a(0x24FFFFFF, alpha)); g.fill(x + 2, y, x + w - 2, y + 1, a(0x70FFFFFF, alpha));
    }
    public static void button(GuiGraphics g, String s, int x, int y, int w, int h, boolean over, int c) {
        px(g, x, y, x + w, y + h, over ? 0x58FFFFFF : c); b(g, s, x + (w - wb(s)) / 2, y + h / 2 - 4, WHITE);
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
        px(g, 0, 0, 9, 9, WHITE);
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

    /** A bar made of cells, like a row of block characters. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float f, int c) {
        f = Math.max(0, Math.min(1, f));
        g.fill(x, y, x + w, y + h, 0x2EFFEBF4);
        int fw = Math.round(w * f);
        g.fill(x, y, x + fw, y + h, c);
        for (int i = 5; i < fw; i += 5) g.fill(x + i, y, x + i + 1, y + h, 0x24000000);
    }

    public static void img(GuiGraphics g, Identifier id, float x, float y, float scale, int w, int h, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, w, h, w, h, w, h, color);
        g.pose().popMatrix();
    }
}
