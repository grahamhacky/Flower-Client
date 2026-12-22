package dev.flowerclient.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The Christmas scene and everything that decorates the glass. All pictures are original renders. */
public final class Art {
    private Art() {}
    private static Identifier id(String n) { return Identifier.fromNamespaceAndPath("flowerclient", "textures/gui/" + n + ".png"); }
    private static final Identifier SCENE = id("scene"), FROST = id("frost"), LOGO = id("logo"), POINSETTIA = id("poinsettia"), CAP = id("snowcap"), CAP_R = id("snowcap_r"), LIGHTS_A = id("lights_a"), LIGHTS_B = id("lights_b");

    /** Fills part of the canvas with the matching part of a 16:9 picture that covers all of it. */
    private static void cover(GuiGraphics g, Identifier t, int x0, int y0, int x1, int y1, int W, int H) {
        float k = Math.max(W / 16f, H / 9f);
        int tw = (int) Math.ceil(16 * k), th = (int) Math.ceil(9 * k);
        g.blit(RenderPipelines.GUI_TEXTURED, t, x0, y0, x0 + (tw - W) / 2f, y0 + (th - H) / 2f, x1 - x0, y1 - y0, x1 - x0, y1 - y0, tw, th, 0xFFFFFFFF);
    }
    public static void scene(GuiGraphics g, int W, int H) { cover(g, SCENE, 0, 0, W, H, W, H); }
    public static void frost(GuiGraphics g, int x0, int y0, int x1, int y1, int W, int H) { cover(g, FROST, x0, y0, x1, y1, W, H); }

    /** Falling snow, worked out from the clock so nothing has to be stored. */
    public static void snow(GuiGraphics g, int W, int H, long now) {
        for (int i = 0; i < 90; i++) {
            float z = (i * 37 % 90) / 90f, s = z > .8f ? 2 : 1;
            double y = (now / 1000.0 * (7 + z * 17) + i * 61.7) % (H + 8) - 4, x = ((i * 97.31 + Math.sin(now / 1900.0 + i) * 7) % W + W) % W;
            g.pose().pushMatrix(); g.pose().translate((float) x, (float) y); g.pose().scale(s * .75f, s * .75f);
            g.fill(0, 0, 1, 1, A.a(0xFFFFFFFF, .35f + z * .5f));
            g.pose().popMatrix();
        }
    }

    public static final float LOGO_RATIO = 0.2831f;
    public static void logo(GuiGraphics g, float x, float y, float width, float alpha) { A.img(g, LOGO, x, y, width / 830f, 830, 235, A.a(0xFFFFFFFF, alpha)); }
    public static void poinsettia(GuiGraphics g, float cx, float cy, float size) { A.img(g, POINSETTIA, cx - size / 2, cy - size / 2, size / 128f, 128, 128, 0xFFFFFFFF); }

    /** Snow lying along the top edge of a pane. */
    public static void cap(GuiGraphics g, int x0, int x1, int y) {
        int half = Math.min(1024, x1 - x0); // 2 texture pixels per unit, so half the width is this many of them
        g.pose().pushMatrix(); g.pose().translate(x0, y - 15.5f); g.pose().scale(.5f, .5f);
        g.blit(RenderPipelines.GUI_TEXTURED, CAP, 0, 0, 0f, 0f, half, 64, half, 64, 1024, 64, 0xFFFFFFFF);
        g.blit(RenderPipelines.GUI_TEXTURED, CAP_R, (x1 - x0) * 2 - half, 0, 1024f - half, 0f, half, 64, half, 64, 1024, 64, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    /** The string of lights along the top, fading between two states. */
    public static void lights(GuiGraphics g, int W, long now, float alpha) {
        float k = (float) (Math.sin(now / 700.0) * .5 + .5), s = W / 1600f;
        A.img(g, LIGHTS_A, 0, 0, s, 1600, 110, A.a(0xFFFFFFFF, alpha));
        A.img(g, LIGHTS_B, 0, 0, s, 1600, 110, A.a(0xFFFFFFFF, alpha * k));
    }
}
