package dev.flowerclient.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

/**
 * A smooth round block, with an outline over it if wanted, handed to the game as one piece instead of up to seventeen.
 * The game compares every new piece with those already on screen, so this is most of what Flower's HUD used to cost.
 */
final class Shape implements GuiElementRenderState {
    private static final float T = 1 / 128f; // kit.png is 128 units wide

    private final TextureSetup texture;
    private final Matrix3x2f pose;
    private final ScreenRectangle scissor, bounds;
    private final int x, y, w, h, u, v, size, b, color, u2, color2;
    private final boolean middle;

    private Shape(GuiGraphics g, TextureSetup texture, int u, int v, int size, int b, int x, int y, int w, int h, int color, boolean middle, int u2, int color2) {
        this.texture = texture; this.u = u; this.v = v; this.size = size; this.b = b; this.x = x; this.y = y; this.w = w; this.h = h;
        this.color = color; this.middle = middle; this.u2 = u2; this.color2 = color2;
        pose = new Matrix3x2f(g.pose());
        scissor = g.scissorStack.peek();
        ScreenRectangle r = new ScreenRectangle(x, y, w, h).transformMaxBounds(pose);
        bounds = scissor == null ? r : scissor.intersection(r);
    }

    /** color2 = 0 for no outline. The outline is the shape at u2 in the picture, on the same row and of the same size. */
    static void draw(GuiGraphics g, Identifier kit, int u, int v, int size, int b, int x, int y, int w, int h, int color, boolean middle, int u2, int color2) {
        if (w <= 0 || h <= 0 || color >>> 24 == 0 && color2 >>> 24 == 0) return;
        AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(kit);
        Shape s = new Shape(g, TextureSetup.singleTexture(t.getTextureView(), t.getSampler()), u, v, size, b, x, y, w, h, color, middle, u2, color2);
        if (s.bounds != null) g.guiRenderState.submitGuiElement(s);
    }

    @Override public void buildVertices(VertexConsumer c) {
        if (color >>> 24 != 0) nine(c, u, color, middle);
        if (color2 >>> 24 != 0) nine(c, u2, color2, false);
    }

    private void nine(VertexConsumer c, int u, int col, boolean middle) {
        int bx = Math.min(b, w / 2), by = Math.min(b, h / 2);
        for (int i = 0; i < 3; i++) {
            float x0 = i == 0 ? x : i == 1 ? x + bx : x + w - bx, x1 = i == 0 ? x + bx : i == 1 ? x + w - bx : x + w;
            if (x1 <= x0) continue;
            float u0 = (i == 0 ? u : i == 1 ? u + b : u + size - b) * T, u1 = (i == 0 ? u + b : i == 1 ? u + size - b : u + size) * T;
            for (int j = 0; j < 3; j++) {
                float y0 = j == 0 ? y : j == 1 ? y + by : y + h - by, y1 = j == 0 ? y + by : j == 1 ? y + h - by : y + h;
                if (y1 <= y0 || i == 1 && j == 1 && !middle) continue;
                float v0 = (j == 0 ? v : j == 1 ? v + b : v + size - b) * T, v1 = (j == 0 ? v + b : j == 1 ? v + size - b : v + size) * T;
                c.addVertexWith2DPose(pose, x0, y0).setUv(u0, v0).setColor(col);
                c.addVertexWith2DPose(pose, x0, y1).setUv(u0, v1).setColor(col);
                c.addVertexWith2DPose(pose, x1, y1).setUv(u1, v1).setColor(col);
                c.addVertexWith2DPose(pose, x1, y0).setUv(u1, v0).setColor(col);
            }
        }
    }

    @Override public RenderPipeline pipeline() { return RenderPipelines.GUI_TEXTURED; }
    @Override public TextureSetup textureSetup() { return texture; }
    @Override public ScreenRectangle scissorArea() { return scissor; }
    @Override public ScreenRectangle bounds() { return bounds; }
}
