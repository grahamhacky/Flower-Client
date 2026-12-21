package dev.flowerclient.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** The text-art flowers: 16 baked poses each, swayed by picking a pose. Sizes come from the art baker. */
public final class Art {
    private Art() {}
    private static final int FRAMES = 16;
    private static final float BAKE = 1.5f; // pixels in the texture per design unit

    public enum Flower {
        ROSE("rose", 511, 719, 250.8f, 256.8f),
        SUNFLOWER("sunflower", 348, 331, 170.2f, 127.8f),
        CORNFLOWER("cornflower", 266, 272, 130.5f, 93.9f),
        TULIP("tulip", 166, 425, 77.2f, 135.1f),
        POPPY("poppy", 190, 260, 95.2f, 100.1f);
        final Identifier[] tex = new Identifier[FRAMES];
        final int w, h; final float ax, ay;
        Flower(String name, int w, int h, float ax, float ay) {
            this.w = w; this.h = h; this.ax = ax; this.ay = ay;
            for (int i = 0; i < FRAMES; i++) tex[i] = Identifier.fromNamespaceAndPath("flowerclient", "textures/gui/" + name + "_" + i + ".png");
        }
    }

    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("flowerclient", "textures/gui/logo.png");
    private static final Identifier GRASS = Identifier.fromNamespaceAndPath("flowerclient", "textures/gui/grass.png");

    /** Draws a flower with its head centred on (x, y); unit = GUI pixels per design unit. */
    public static void flower(GuiGraphics g, Flower f, float x, float y, float unit, float phase, long now, float alpha) {
        double k = Math.sin(now / 1900.0 + phase) * 0.5 + 0.5;
        int i = (int) Math.round(k * (FRAMES - 1));
        float s = unit / BAKE;
        for (int n = 0; n < 4; n++) A.img(g, f.tex[i], x - f.ax * s, y - f.ay * s, s, f.w, f.h, A.a(0xFF2A0212, alpha)); // a dark copy behind keeps it clear on bright pages
        A.img(g, f.tex[i], x - f.ax * s, y - f.ay * s, s, f.w, f.h, A.a(0xFFFFFFFF, alpha));
    }

    public static final float LOGO_W = 853 / BAKE, LOGO_H = 265 / BAKE;
    public static void logo(GuiGraphics g, float x, float y, float unit, float alpha) {
        A.img(g, LOGO, x, y + 2, unit / BAKE, 853, 265, A.a(0xFF3A0218, alpha));
        for (int i = 0; i < 3; i++) A.img(g, LOGO, x, y, unit / BAKE, 853, 265, A.a(0xFFFFFFFF, alpha));
    }

    /** The meadow strip, sitting on the bottom edge and ending at the right one. */
    public static void grass(GuiGraphics g, float right, float bottom, float unit) {
        float s = unit / BAKE;
        A.img(g, GRASS, right - 1226 * s, bottom - 195 * s, s, 1226, 195, 0xFFFFFFFF);
    }
}
