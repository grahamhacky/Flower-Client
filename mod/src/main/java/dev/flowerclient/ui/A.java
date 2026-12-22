package dev.flowerclient.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Flower's drawing kit: flat square blocks, one monospaced face, and values that glide instead of jumping. */
public final class A {
    private A() {}

    /** Black, white and one pink. Pink fill means "press this" or "this one". Same as the launcher. */
    public static final int BG = 0xFF08080B, PANEL = 0xFF17131A, LIFT = 0xFF2A2028, DARK = 0xFF0E0B10, GO = 0xFFFF8FA6, GO2 = 0xFFFFB0C0, ON = 0xFF1A0409, WHITE = 0xFFFFFFFF, SOFT = 0xFFB3A6AF, BAD = 0xFFFF5A5A;
    public static final int[] SWATCHES = {GO, WHITE, 0xFFFF5A5A, 0xFFFFB454, 0xFFFFE27A, 0xFF8FE09A, 0xFF7CC8FF, 0xFFC09BFF};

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
    public static int a(int argb, float mul) { return (int) ((argb >>> 24) * Math.max(0f, Math.min(1f, mul))) << 24 | argb & 0xFFFFFF; }
    public static float ease(float t) { t = Math.max(0f, Math.min(1f, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }

    private static Style font(String n) { return Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", n))); }
    private static final Style UI = font("ui"), BOLD = font("uibold"), HUD = font("hud"), BIG = font("big");
    public static Component hud(String s) { return Component.literal(s).withStyle(HUD); }
    public static Component bold(String s) { return Component.literal(s).withStyle(BOLD); }
    public static Component ui(String s) { return Component.literal(s).withStyle(UI); }

    public static int w(String s) { return Minecraft.getInstance().font.width(ui(s)); }
    public static int wb(String s) { return Minecraft.getInstance().font.width(bold(s)); }
    public static void t(GuiGraphics g, String s, int x, int y, int c) { g.drawString(Minecraft.getInstance().font, ui(s), x, y, c, false); }
    public static void b(GuiGraphics g, String s, int x, int y, int c) { g.drawString(Minecraft.getInstance().font, bold(s), x, y, c, false); }
    public static void tr(GuiGraphics g, String s, int right, int y, int c) { t(g, s, right - w(s), y, c); }
    /** Headings, from a sharper cut of the same face. */
    public static void big(GuiGraphics g, String s, float x, float y, float scale, int c) {
        g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(scale, scale);
        g.drawString(Minecraft.getInstance().font, Component.literal(s).withStyle(BIG), 0, 0, c, false);
        g.pose().popMatrix();
    }

    public static void px(GuiGraphics g, int x0, int y0, int x1, int y1, int c) { if (x1 > x0 && y1 > y0 && c >>> 24 != 0) g.fill(x0, y0, x1, y1, c); }
    /** A line just outside a block. */
    public static void ring(GuiGraphics g, int x0, int y0, int x1, int y1, int c) { px(g, x0 - 1, y0 - 1, x1 + 1, y0, c); px(g, x0 - 1, y1, x1 + 1, y1 + 1, c); px(g, x0 - 1, y0, x0, y1, c); px(g, x1, y0, x1 + 1, y1, c); }

    /** The pink button. Only ever used for the main thing to do. */
    public static void go(GuiGraphics g, String s, int x, int y, int w, int h, boolean over) { px(g, x, y, x + w, y + h, over ? GO2 : GO); b(g, s, x + (w - wb(s)) / 2, y + h / 2 - 4, ON); }
    public static void button(GuiGraphics g, String s, int x, int y, int w, int h, boolean over) { px(g, x, y, x + w, y + h, over ? WHITE : LIFT); b(g, s, x + (w - wb(s)) / 2, y + h / 2 - 4, over ? ON : WHITE); }
    /** A switch is a word: it says what it is. */
    public static void sw(GuiGraphics g, int right, int y, boolean on, boolean over) { String s = on ? "[on]" : "[off]"; b(g, s, right - wb(s), y, over ? WHITE : on ? GO : SOFT); }
}
