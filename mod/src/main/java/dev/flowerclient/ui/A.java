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

    // the menus: one flat page colour, darker panels, yellow for "go" and paper for "on". Same values as the launcher
    public static final int PAGE = 0xFFB8154F, DEEP = 0xFF860A37, LIFT = 0xFFD43069, DEEPER = 0xFF5F0425, VPAGE = 0xFF6B2ED0, VDEEP = 0xFF491A99, VLIFT = 0xFF8449EC,
        GO = 0xFFFFD43B, GO2 = 0xFFD99E00, PAPER = 0xFFFFF6EA, WHITE = 0xFFFFFFFF, SOFT = 0xFFFFD9E6, OINK = 0xFF2A0716, OSOFT = 0xFF5B4350;

    private static final Style UI = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "ui")));
    private static final Style UIBOLD = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "uibold")));
    private static final Style MONO = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("flowerclient", "mono")));

    public static Component mono(String s) { return Component.literal(s).withStyle(MONO); }
    public static Component bold(String s) { return Component.literal(s).withStyle(UIBOLD); }
    public static Component ui(String s) { return Component.literal(s).withStyle(UI); }

    /** A block with its corners cut by a step, the shape every panel, tile and button uses. */
    public static void px(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0 + 2, y0, x1 - 2, y0 + 2, c); g.fill(x0, y0 + 2, x1, y1 - 2, c); g.fill(x0 + 2, y1 - 2, x1 - 2, y1, c);
    }
    /** The yellow button. Only ever used for the main thing to do. */
    public static void go(GuiGraphics g, String s, int x, int y, int w, int h, boolean over) {
        px(g, x, y, x + w, y + h, over ? 0xFFFFE27A : GO); g.fill(x + 2, y + h - 2, x + w - 2, y + h, GO2);
        b(g, s, x + (w - wb(s)) / 2, y + h / 2 - 5, OINK);
    }
    public static void button(GuiGraphics g, String s, int x, int y, int w, int h, boolean over, int c) {
        px(g, x, y, x + w, y + h, over ? WHITE : c); b(g, s, x + (w - wb(s)) / 2, y + h / 2 - 4, over ? OINK : WHITE);
    }
    /** A real switch, 24x13: yellow and to the right is on. */
    public static void sw(GuiGraphics g, int x, int y, boolean on, int track) {
        px(g, x, y, x + 24, y + 13, on ? GO : track); g.fill(on ? x + 13 : x + 2, y + 2, on ? x + 22 : x + 11, y + 11, on ? OINK : SOFT);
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
