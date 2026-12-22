package dev.flowerclient.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The Christmas scene and everything that decorates the glass. All pictures are original renders. */
public final class Art {
    private Art() {}
    private static Identifier id(String n) { return Identifier.fromNamespaceAndPath("flowerclient", "textures/gui/" + n + ".png"); }
    private static final Identifier SCENE = id("scene"), FROST = id("frost"), LOGO = id("logo"), POINSETTIA = id("poinsettia"), CAP = id("snowcap"), CAP_R = id("snowcap_r"), LIGHTS_A = id("lights_a"), LIGHTS_B = id("lights_b"),
        PUFF = id("puff"), FLAKE = id("flake"), SLEIGH = id("sleigh");
    private static final Identifier[] GLOW = {id("hearth"), id("treea"), id("treeb"), id("star")};
    /** The chimneys in the picture (across, down, size), where the smoke starts. */
    private static final float[][] CHIMNEYS = {{.3637f, .5145f, 1.12f}, {.2163f, .5210f, 1}, {.5137f, .5405f, .94f}, {.9096f, .5040f, .98f}};
    private static long lit; // when the village lights came on

    /** Fills part of the canvas with the matching part of a 16:9 picture that covers all of it. */
    private static void cover(GuiGraphics g, Identifier t, int x0, int y0, int x1, int y1, int W, int H, int color) {
        float k = Math.max(W / 16f, H / 9f);
        int tw = (int) Math.ceil(16 * k), th = (int) Math.ceil(9 * k);
        g.blit(RenderPipelines.GUI_TEXTURED, t, x0, y0, x0 + (tw - W) / 2f, y0 + (th - H) / 2f, x1 - x0, y1 - y0, x1 - x0, y1 - y0, tw, th, color);
    }

    /** The whole living scene: the unlit village, each group of lights fading on its own, smoke, sleigh and snow. */
    public static void scene(GuiGraphics g, int W, int H, float mx, float my, long now) {
        if (lit == 0 || Minecraft.getInstance().getOverlay() != null) lit = now; // dark until Minecraft has finished loading
        float px = A.to("scene-x", (.5f - mx) * 9, 3), py = A.to("scene-y", (.5f - my) * 5, 3), s = now / 1000f % 100000, on = (now - lit) / 1000f;
        g.pose().pushMatrix();
        g.pose().translate(W / 2f + px, H / 2f + py); g.pose().scale(1.03f, 1.03f); g.pose().translate(-W / 2f, -H / 2f);
        cover(g, SCENE, 0, 0, W, H, W, H, 0xFFFFFFFF);
        float[] k = {.95f + .05f * (float) (Math.sin(s * 2.3) * Math.sin(s * 5.1)), .64f + .36f * (float) Math.sin(s * 1.85), .64f - .36f * (float) Math.sin(s * 1.85 + .5), .8f + .2f * (float) Math.sin(s * 2.4)};
        for (int i = 0; i < 4; i++) { float a = k[i] * A.ease((on - .35f - i * .28f) / .5f); if (a > .01f) cover(g, GLOW[i], 0, 0, W, H, W, H, A.a(0xFFFFFFFF, a)); }
        float u = Math.max(W / 16f, H / 9f), tw = 16 * u, th = 9 * u;
        for (int c = 0; c < 4; c++) for (int i = 0; i < 9; i++) {
            float q = (s / 6.2f + i / 9f + c * .37f) % 1, z = CHIMNEYS[c][2] * u / 40f, r = (4.5f + q * 17) * z;
            float x = (W - tw) / 2 + CHIMNEYS[c][0] * tw + (q * q * 24 + (float) Math.sin(s * 1.1 + i * 2) * 3 * q) * z, y = (H - th) / 2 + CHIMNEYS[c][1] * th - q * 48 * z;
            A.img(g, PUFF, x - r, y - r, r / 32, 64, 64, A.a(0xFFFFFFFF, .5f * Math.min(1, q * 9) * (float) Math.pow(1 - q, 1.4)));
        }
        float q = (s - 6) % 58 / 15; // the sleigh crosses every minute or so
        if (q > 0 && q < 1) A.img(g, SLEIGH, q * (W + 130) - 110, H * .29f - (float) Math.sin(q * 3.1) * H * .13f + (float) Math.sin(s * 2.2) * 2, .27f, 312, 64, 0xF0FFFFFF);
        float t = (s + 3) % 17 / .7f; // a shooting star
        if (t < 1) { int n = (int) ((s + 3) / 17); float x = W * (.12f + n * 37 % 50 / 100f) + t * 110, y = H * (.06f + n * 13 % 12 / 100f) + t * 34; g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().rotate(.3f); for (int i = 0; i < 24; i++) g.fill(-i * 2 - 2, 0, -i * 2, 1, A.a(0xFFFFFFFF, (1 - i / 24f) * (float) Math.sin(t * 3.14))); g.pose().popMatrix(); }
        g.pose().popMatrix();
    }
    public static void frost(GuiGraphics g, int x0, int y0, int x1, int y1, int W, int H) { cover(g, FROST, x0, y0, x1, y1, W, H, 0xFFFFFFFF); }

    /** Falling snow, worked out from the clock so nothing has to be stored. Near flakes are bigger and faster. */
    public static void snow(GuiGraphics g, int W, int H, long now, float mx) {
        float s = now / 1000f % 100000, lean = A.to("snow-x", (.5f - mx) * 26, 2.5f);
        for (int i = 0; i < 110; i++) {
            float z = (i * 37 % 110) / 110f, r = .7f + z * z * 2.3f;
            float y = (s * (9 + z * 24) + i * 61.7f) % (H + 12) - 6, x = i * 97.31f + (float) Math.sin(s / 1.6 + i) * 6 + (float) Math.sin(s / 7) * 26 * z + lean * z;
            x = ((x % (W + 12)) + W + 12) % (W + 12) - 6;
            A.img(g, FLAKE, x - r, y - r, r / 16, 32, 32, A.a(0xFFFFFFFF, .35f + z * .6f));
        }
    }
    /** A soft round cloud: chimney smoke, breath in the cold. */
    public static void cloud(GuiGraphics g, float x, float y, float r, float alpha) { A.img(g, PUFF, x - r, y - r, r / 32, 64, 64, A.a(0xFFFFFFFF, alpha)); }
    public static void flake(GuiGraphics g, float x, float y, float r, float alpha) { A.img(g, FLAKE, x - r, y - r, r / 16, 32, 32, A.a(0xFFFFFFFF, alpha)); }

    public static final float LOGO_RATIO = 0.2831f;
    public static void logo(GuiGraphics g, float x, float y, float width, float alpha) { A.img(g, LOGO, x, y, width / 830f, 830, 235, A.a(0xFFFFFFFF, alpha)); }
    public static void poinsettia(GuiGraphics g, float cx, float cy, float size) {
        g.pose().pushMatrix(); g.pose().translate(cx, cy); g.pose().rotate((float) Math.sin(System.nanoTime() / 1.7e9) * .09f);
        A.img(g, POINSETTIA, -size / 2, -size / 2, size / 128f, 128, 128, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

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
