package dev.flowerclient.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Flower 3 "Enchanted" drawing kit: obsidian slabs with a pixel bevel, item slots, Minecraft-style
 * tooltips and the enchantment glint that sweeps across anything active. Everything is plain fills so it
 * stays crisp at every GUI scale.
 */
public final class Ench {
    private Ench() {}

    // palette (ARGB)
    public static final int OBSIDIAN = 0xFF120D1C, OBSIDIAN_HI = 0xFF2C2142, OBSIDIAN_LO = 0xFF07040C, EDGE = 0xFF000000;
    public static final int AMETHYST = 0xFFB57BFF, AMETHYST_DEEP = 0xFF7A3CFF, PINK = 0xFFFF7DE9;
    public static final int XP = 0xFF80FF20, GOLD = 0xFFFFD43A, AQUA = 0xFF55FFFF, TEXT = 0xFFFFFFFF, MUTED = 0xFFA99BC2, DIM = 0xFF6E6286;
    public static final int RED = 0xFFFF5555;

    public static int a(int argb, float mul) {
        int al = (int) (((argb >>> 24) & 255) * Math.max(0f, Math.min(1f, mul)));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    public static int mix(int c1, int c2, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int ar = (c1 >>> 24) & 255, br = (c2 >>> 24) & 255;
        int r = (int) (((c1 >> 16) & 255) + (((c2 >> 16) & 255) - ((c1 >> 16) & 255)) * t);
        int g = (int) (((c1 >> 8) & 255) + (((c2 >> 8) & 255) - ((c1 >> 8) & 255)) * t);
        int b = (int) ((c1 & 255) + ((c2 & 255) - (c1 & 255)) * t);
        int al = (int) (ar + (br - ar) * t);
        return (al << 24) | (r << 16) | (g << 8) | b;
    }

    public static float ease(float t) { t = Math.max(0f, Math.min(1f, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }

    /** An obsidian slab: black outline, light bevel on the top-left, shadow on the bottom-right. */
    public static void slab(GuiGraphics g, int x0, int y0, int x1, int y1, float alpha) {
        slab(g, x0, y0, x1, y1, alpha, OBSIDIAN);
    }

    public static void slab(GuiGraphics g, int x0, int y0, int x1, int y1, float alpha, int body) {
        if (alpha <= 0.01f) return;
        g.fill(x0 + 2, y0 + 2, x1 + 2, y1 + 2, a(0x66000000, alpha));            // drop shadow
        g.fill(x0, y0, x1, y1, a(EDGE, alpha));                                     // outline
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, a(body, alpha));                     // body
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, a(OBSIDIAN_HI, alpha));              // top bevel
        g.fill(x0 + 1, y0 + 2, x0 + 2, y1 - 1, a(OBSIDIAN_HI, alpha));              // left bevel
        g.fill(x0 + 2, y1 - 2, x1 - 1, y1 - 1, a(OBSIDIAN_LO, alpha));              // bottom shade
        g.fill(x1 - 2, y0 + 2, x1 - 1, y1 - 2, a(OBSIDIAN_LO, alpha));              // right shade
        // obsidian flecks: a few fixed purple pixels so large slabs read as a texture
        int w = x1 - x0, h = y1 - y0;
        for (int i = 0; i < (w * h) / 900 + 2; i++) {
            int px = x0 + 3 + (int) (hash(i, x0 * 31 + y0) * Math.max(1, w - 6));
            int py = y0 + 3 + (int) (hash(i, y1 * 17 + x1) * Math.max(1, h - 6));
            g.fill(px, py, px + 1, py + 1, a(0xFF3B2858, alpha * 0.7f));
        }
    }

    /** A Minecraft tooltip box: near-black with the purple gradient frame. */
    public static void tooltip(GuiGraphics g, int x0, int y0, int x1, int y1, float alpha) {
        int bg = a(0xF0100010, alpha);
        g.fill(x0 + 1, y0, x1 - 1, y1, bg);
        g.fill(x0, y0 + 1, x1, y1 - 1, bg);
        int top = a(0xFF5000FF, alpha * 0.55f), bot = a(0xFF28007F, alpha * 0.55f);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, top);
        g.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, bot);
        int h = y1 - y0 - 4;
        for (int i = 0; i < h; i++) {
            int c = mix(top, bot, h <= 1 ? 0 : (float) i / (h - 1));
            g.fill(x0 + 1, y0 + 2 + i, x0 + 2, y0 + 3 + i, c);
            g.fill(x1 - 2, y0 + 2 + i, x1 - 1, y0 + 3 + i, c);
        }
    }

    /** An inventory slot (18x18 including its border). */
    public static void slot(GuiGraphics g, int x, int y, boolean hover, float alpha) {
        g.fill(x, y, x + 18, y + 18, a(0xFF0A0710, alpha));
        g.fill(x, y, x + 17, y + 1, a(0xFF050308, alpha));
        g.fill(x, y, x + 1, y + 17, a(0xFF050308, alpha));
        g.fill(x + 1, y + 17, x + 18, y + 18, a(0xFF3A2C52, alpha));
        g.fill(x + 17, y + 1, x + 18, y + 18, a(0xFF3A2C52, alpha));
        g.fill(x + 1, y + 1, x + 17, y + 17, a(0xFF1A1328, alpha));
        if (hover) g.fill(x + 1, y + 1, x + 17, y + 17, a(0x80FFFFFF, alpha));
    }

    /**
     * The enchantment glint: soft violet-to-pink bands sliding diagonally over a rectangle.
     * Drawn as thin vertical strips so it needs no texture.
     */
    public static void glint(GuiGraphics g, int x0, int y0, int x1, int y1, long now, float strength) {
        if (strength <= 0.01f) return;
        int w = x1 - x0, h = y1 - y0;
        double phase = (now % 3200) / 3200.0;
        for (int x = 0; x < w; x += 1) {
            double u = (x + h * 0.6) / (double) (w + h);
            double d = Math.abs(((u - phase) % 1 + 1) % 1 - 0.5);
            double band = Math.max(0, 1 - d * 7);
            double band2 = Math.max(0, 1 - Math.abs(((u - phase * 1.7 + 0.33) % 1 + 1) % 1 - 0.5) * 11);
            float k = (float) Math.min(1, band * 0.8 + band2 * 0.5);
            if (k <= 0.03f) continue;
            int c = mix(0xFFA36BFF, PINK, (float) u);
            g.fill(x0 + x, y0, x0 + x + 1, y1, a(c, k * strength * 0.42f));
        }
    }

    /** Obsidian button with a glint on hover. primary = amethyst-faced. */
    public static void button(GuiGraphics g, Font font, int x0, int y0, int x1, int y1, String label, float hover, boolean primary, float alpha, long now) {
        int body = primary ? mix(0xFF3A1F66, 0xFF5A2E9A, hover) : mix(OBSIDIAN, 0xFF221735, hover);
        slab(g, x0, y0, x1, y1, alpha, body);
        if (hover > 0.02f) {
            glint(g, x0 + 2, y0 + 2, x1 - 2, y1 - 2, now, hover * alpha);
            g.fill(x0, y0, x1, y0 + 1, a(0xFFFFFFFF, hover * alpha * 0.9f));
            g.fill(x0, y1 - 1, x1, y1, a(0xFFFFFFFF, hover * alpha * 0.9f));
            g.fill(x0, y0, x0 + 1, y1, a(0xFFFFFFFF, hover * alpha * 0.9f));
            g.fill(x1 - 1, y0, x1, y1, a(0xFFFFFFFF, hover * alpha * 0.9f));
        }
        int tc = hover > 0.5f ? 0xFFFFFFA0 : TEXT;
        g.drawString(font, label, (x0 + x1) / 2 - font.width(label) / 2, (y0 + y1) / 2 - 4, a(tc, alpha), true);
    }

    /** The experience bar look: dark trough, green fill, black notches every tenth. */
    public static void xpBar(GuiGraphics g, int x0, int y, int w, float fill, float alpha) {
        g.fill(x0, y, x0 + w, y + 5, a(0xFF000000, alpha));
        g.fill(x0 + 1, y + 1, x0 + w - 1, y + 4, a(0xFF1E2A12, alpha));
        int fw = (int) ((w - 2) * Math.max(0, Math.min(1, fill)));
        g.fill(x0 + 1, y + 1, x0 + 1 + fw, y + 4, a(XP, alpha));
        g.fill(x0 + 1, y + 1, x0 + 1 + fw, y + 2, a(0xFFC8FF80, alpha));
        for (int i = 1; i < 10; i++) {
            int nx = x0 + w * i / 10;
            g.fill(nx, y + 1, nx + 1, y + 4, a(0xFF000000, alpha * 0.6f));
        }
    }

    /** Text scaled around its top-left corner. */
    public static void text(GuiGraphics g, Font font, String s, float x, float y, float scale, int color, boolean shadow) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.drawString(font, s, 0, 0, color, shadow);
        g.pose().popMatrix();
    }

    public static double hash(int x, int y) { double s = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453; return s - Math.floor(s); }
}
