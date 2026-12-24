package dev.nightshade.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Colours, type and shapes. Black, white and one hot pink light, which always means "on". */
public final class Ui {
    private Ui() {}
    public static final int WINDOW = 0xF7060407, SHEET = 0xFF0D090D, TILE = 0xFF0F0B10, OVER = 0x26FFFFFF, FIELD = 0x16FFFFFF, TRACK = 0xFF2E2530, LINE = 0x1CFFFFFF,
        ACCENT = 0xFFFF1F8F, ACCENT2 = 0xFFFF55AA, LIT = 0xFF2B0619, ON_ACCENT = 0xFFFFFFFF, WHITE = 0xFFFAF4F8, SOFT = 0xFFA898A4;

    private static Style font(String n) { return Style.EMPTY.withFont(new FontDescription.Resource(id(n))); }
    private static Identifier id(String p) { return Identifier.fromNamespaceAndPath("nightshade", p); }
    private static final Style UI = font("ui"), BOLD = font("uibold"), SMALL = font("small"), TITLE = font("title");
    private static Component c(String s, Style f) { return Component.literal(s).withStyle(f); }
    public static Component bold(String s) { return c(s, BOLD); }
    private static int width(Component c) { return Minecraft.getInstance().font.width(c); }
    public static int w(String s) { return width(c(s, UI)); }
    public static int wb(String s) { return width(c(s, BOLD)); }
    public static int ws(String s) { return width(c(s, SMALL)); }
    private static void draw(GuiGraphics g, Component t, int x, int y, int c) { if (c >>> 24 > 3) g.drawString(Minecraft.getInstance().font, t, x, y, c, false); }
    public static void text(GuiGraphics g, String s, int x, int y, int c) { if (!s.isEmpty()) draw(g, c(s, UI), x, y, c); }
    public static void bold(GuiGraphics g, String s, int x, int y, int c) { if (!s.isEmpty()) draw(g, c(s, BOLD), x, y, c); }
    public static void small(GuiGraphics g, String s, int x, int y, int c) { if (!s.isEmpty()) draw(g, c(s, SMALL), x, y, c); }
    public static void title(GuiGraphics g, String s, int x, int y, int c) { draw(g, c(s, TITLE), x, y, c); }

    public static int alpha(int c, float k) { return Math.round((c >>> 24) * Math.max(0, Math.min(1, k))) << 24 | c & 0xFFFFFF; }
    public static int mix(int a, int b, float t) { int c = 0; for (int s = 0; s < 32; s += 8) { int x = a >>> s & 255, y = b >>> s & 255; c |= Math.round(x + (y - x) * t) << s; } return c; }
    public static void fill(GuiGraphics g, int x0, int y0, int x1, int y1, int c) { if (x1 > x0 && y1 > y0 && c >>> 24 != 0) g.fill(x0, y0, x1, y1, c); }

    // ---------------------------------------------------------------- smooth shapes, from white textures that get tinted
    private static final Identifier ROUND = id("textures/ui/round.png"), RING = id("textures/ui/ring.png"), SHADOW = id("textures/ui/shadow.png"), HALO = id("textures/ui/halo.png");
    private static final Map<String, Identifier> ICONS = new HashMap<>();
    /** Part of a square texture, stretched to a place on screen. */
    private static void part(GuiGraphics g, Identifier t, int size, int x, int y, int w, int h, int u, int v, int uw, int vh, int c) { if (w > 0 && h > 0) g.blit(RenderPipelines.GUI_TEXTURED, t, x, y, (float) u, (float) v, w, h, uw, vh, size, size, c); }
    private static void corners(GuiGraphics g, Identifier t, int x, int y, int w, int h, int r, int c) {
        part(g, t, 64, x, y, r, r, 0, 0, 32, 32, c); part(g, t, 64, x + w - r, y, r, r, 32, 0, 32, 32, c);
        part(g, t, 64, x, y + h - r, r, r, 0, 32, 32, 32, c); part(g, t, 64, x + w - r, y + h - r, r, r, 32, 32, 32, 32, c);
    }
    /** A filled box with round corners. Its pieces never overlap, so see-through colours stay even. */
    public static void round(GuiGraphics g, int x, int y, int w, int h, int r, int c) {
        if (w <= 0 || h <= 0 || c >>> 24 == 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r > 0) corners(g, ROUND, x, y, w, h, r, c);
        fill(g, x + r, y, x + w - r, y + r, c); fill(g, x, y + r, x + w, y + h - r, c); fill(g, x + r, y + h - r, x + w - r, y + h, c);
    }
    /** A hairline round a box. */
    public static void outline(GuiGraphics g, int x, int y, int w, int h, int r, int c) {
        corners(g, RING, x, y, w, h, r, c);
        fill(g, x + r, y, x + w - r, y + 1, c); fill(g, x + r, y + h - 1, x + w - r, y + h, c); fill(g, x, y + r, x + 1, y + h - r, c); fill(g, x + w - 1, y + r, x + w, y + h - r, c);
    }
    /** A soft shadow that reaches s outside a box. */
    public static void shadow(GuiGraphics g, int x, int y, int w, int h, int s, int c) {
        int k = Math.min(s * 2, Math.min(w, h) / 2 + s), x0 = x - s, y0 = y - s, x1 = x + w + s, y1 = y + h + s;
        int[] xs = {x0, x0 + k, x1 - k, x1}, ys = {y0, y0 + k, y1 - k, y1}, t = {0, 44, 52, 96};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) part(g, SHADOW, 96, xs[i], ys[j], xs[i + 1] - xs[i], ys[j + 1] - ys[j], t[i], t[j], t[i + 1] - t[i], t[j + 1] - t[j], c);
    }
    public static void icon(GuiGraphics g, String n, int x, int y, int size, int c) { if (c >>> 24 > 3) part(g, ICONS.computeIfAbsent(n, k -> id("textures/icon/" + k + ".png")), 48, x, y, size, size, 0, 0, 48, 48, c); }
    /** Light spilling s out from a box. Draw it before the box. */
    public static void glow(GuiGraphics g, int x, int y, int w, int h, int s, float k) { if (k > .01f) shadow(g, x, y, w, h, s, alpha(ACCENT, k)); }
    /** A round light around a point, rx wide and ry tall each way. */
    public static void halo(GuiGraphics g, int cx, int cy, int rx, int ry, float k) { if (k > .01f) part(g, HALO, 128, cx - rx, cy - ry, rx * 2, ry * 2, 0, 0, 128, 128, alpha(ACCENT, k)); }
    /** A slow breath between .75 and 1, so lit things feel alive without flickering. */
    public static float breath() { return .875f + .125f * (float) Math.sin(System.currentTimeMillis() % 3600 / 3600.0 * Math.PI * 2); }
    public static void toggle(GuiGraphics g, int x, int y, float k) { glow(g, x, y, 24, 14, 6, .6f * k * breath()); round(g, x, y, 24, 14, 7, mix(TRACK, ACCENT, k)); round(g, x + 2 + Math.round(10 * k), y + 2, 10, 10, 5, WHITE); }

    // ---------------------------------------------------------------- marks in the world
    /** An outline with a dark edge, so it reads against snow and sky alike. */
    public static void frame(GuiGraphics g, int x0, int y0, int x1, int y1, int c) { ring(g, x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0x80000000); ring(g, x0, y0, x1, y1, c); }
    private static void ring(GuiGraphics g, int x0, int y0, int x1, int y1, int c) { fill(g, x0, y0, x1, y0 + 1, c); fill(g, x0, y1 - 1, x1, y1, c); fill(g, x0, y0 + 1, x0 + 1, y1 - 1, c); fill(g, x1 - 1, y0 + 1, x1, y1 - 1, c); }
    public static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int c) {
        float dx = x1 - x0, dy = y1 - y0;
        g.pose().pushMatrix(); g.pose().translate(x0, y0); g.pose().rotate((float) Math.atan2(dy, dx));
        fill(g, 0, 0, Math.round((float) Math.sqrt(dx * dx + dy * dy)), 1, c);
        g.pose().popMatrix();
    }
}
