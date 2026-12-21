package dev.flowerclient.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Flower's ASCII kit: a bundled monospace font, thin boxes with their title set into the border, and solid
 * "inverse" blocks for whatever is selected. Pictures are baked textures, so a flower is one draw call.
 */
public final class A {
    private A() {}

    public static final int BG = 0xFF0C070D, INK = 0xFFF6EAF0, T2 = 0xFFB9A6B2, T3 = 0xFF8F7B88, LINE = 0xFF3B2A37, DARK = 0xFF14060D;
    public static final int ROSE = 0xFFFF7AA8, SUN = 0xFFFFC04A, CORN = 0xFF83A6FF, LEAF = 0xFF8FE09A, POPPY = 0xFFFF7356, RED = 0xFFFF6470;
    public static final int[] SWATCHES = {ROSE, SUN, CORN, LEAF, 0xFFB98AFF, POPPY, 0xFF5FD6CF, INK};

    private static final Style MONO = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "mono")));
    private static final Style BOLD = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "monobold")));

    public static Component mono(String s) { return Component.literal(s).withStyle(MONO); }
    public static Component bold(String s) { return Component.literal(s).withStyle(BOLD); }

    public static int w(String s) { return Minecraft.getInstance().font.width(mono(s)); }
    public static int wb(String s) { return Minecraft.getInstance().font.width(bold(s)); }
    public static void t(GuiGraphics g, String s, int x, int y, int c) { g.drawString(Minecraft.getInstance().font, mono(s), x, y, c, false); }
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

    /** A one-pixel box with its title (and an optional note on the right) breaking the top line. */
    public static void box(GuiGraphics g, int x0, int y0, int x1, int y1, String title, String note) {
        g.fill(x0, y0, x1, y1, 0xDC0C070D);
        int tl = x0 + 6, tr = title == null ? tl : tl + wb(title) + 8;
        int nl = note == null ? x1 - 6 : x1 - 6 - w(note) - 8, nr = x1 - 6;
        g.fill(x0, y0, tl, y0 + 1, LINE);
        if (note == null) g.fill(tr, y0, x1, y0 + 1, LINE);
        else { g.fill(tr, y0, nl, y0 + 1, LINE); g.fill(nr, y0, x1, y0 + 1, LINE); }
        g.fill(x0, y1 - 1, x1, y1, LINE);
        g.fill(x0, y0, x0 + 1, y1, LINE);
        g.fill(x1 - 1, y0, x1, y1, LINE);
        if (title != null) b(g, title, tl + 4, y0 - 4, INK);
        if (note != null) t(g, note, nl + 4, y0 - 4, T3);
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
