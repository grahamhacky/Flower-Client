package dev.flowerclient.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** The text-art rose: 16 baked poses, swayed by picking a pose. Sizes come from the art baker. */
public final class Art {
    private Art() {}
    private static final int FRAMES = 16;
    private static final float BAKE = 1.5f; // pixels in the texture per design unit

    public enum Flower {
        ROSE("rose", 511, 719, 250.8f, 256.8f);
        final Identifier[] tex = new Identifier[FRAMES];
        final int w, h; final float ax, ay;
        Flower(String name, int w, int h, float ax, float ay) {
            this.w = w; this.h = h; this.ax = ax; this.ay = ay;
            for (int i = 0; i < FRAMES; i++) tex[i] = Identifier.fromNamespaceAndPath("flowerclient", "textures/gui/" + name + "_" + i + ".png");
        }
    }

    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("flowerclient", "textures/gui/logo.png");

    /** Draws a flower with its head centred on (x, y); unit = GUI pixels per design unit. */
    public static void flower(GuiGraphics g, Flower f, float x, float y, float unit, float phase, long now, float alpha) {
        double k = Math.sin(now / 1900.0 + phase) * 0.5 + 0.5;
        int i = (int) Math.round(k * (FRAMES - 1));
        float s = unit / BAKE;
        A.img(g, f.tex[i], x - f.ax * s, y - f.ay * s, s, f.w, f.h, A.a(0xFF100006, alpha)); // a dark copy behind keeps it solid
        A.img(g, f.tex[i], x - f.ax * s, y - f.ay * s, s, f.w, f.h, A.a(0xFFFFFFFF, alpha));
    }

    public static final float LOGO_W = 853 / BAKE, LOGO_H = 265 / BAKE;
    public static void logo(GuiGraphics g, float x, float y, float unit, float alpha) {
        A.img(g, LOGO, x, y, unit / BAKE, 853, 265, A.a(0xFFFFFFFF, alpha));
    }
}
