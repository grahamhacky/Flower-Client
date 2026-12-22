package dev.flowerclient.title;

import dev.flowerclient.ui.A;
import dev.flowerclient.ui.Art;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.function.Supplier;

/** You, in your own skin, standing in the snow on the title screen. Watches the mouse, breathes, waves, and hops when clicked. */
final class Hero {
    private static final float G = 520; // how fast a hop comes down
    private final PlayerModel wide, slim;
    private final Supplier<PlayerSkin> skin;
    private long waveAt = -9999, hopAt = -9999;
    private boolean landed;

    Hero(Minecraft mc) {
        wide = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        slim = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
        skin = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
    }

    void wave(long now) { waveAt = now; }
    void hop(long now) { hopAt = now; waveAt = now; landed = false; }

    /**
     * Draws the player with feet at (cx, foot), h tall, on a canvas scaled by f. sinceOpen runs the entrance: they drop in from above.
     * True on the frame the feet touch the snow.
     */
    boolean draw(GuiGraphics g, float cx, float foot, float h, float f, int mx, int my, long now, long sinceOpen) {
        float t = sinceOpen / 1000f, start = .55f, fall = (float) Math.sqrt(2 * (foot + 20) / G), up = 0;
        if (t < start) return false;
        if (t < start + fall) up = foot + 20 - G * (t - start) * (t - start) / 2;
        else if (waveAt < 0) waveAt = now + 350;
        float hop = (now - hopAt) / 1000f, v = 118;
        if (hop > 0 && hop < 2 * v / G) up = v * hop - G * hop * hop / 2;
        boolean touch = up <= 0 && !landed;
        if (up <= 0) landed = true;

        float s = now / 1000f % 10000, air = Math.min(1, up / 14);
        PlayerSkin sk = skin.get();
        PlayerModel m = sk.model() == PlayerModelType.SLIM ? slim : wide;
        float look = A.to("hero-look", Math.max(-1, Math.min(1, (mx - cx) / 210f)), 7), nod = A.to("hero-nod", Math.max(-1, Math.min(1, (my - (foot - h * .82f)) / 150f)), 7);
        float turn = look * 24; // the body turns a little, the head does the rest
        m.head.yRot = look * .62f; m.head.xRot = nod * .42f + (float) Math.sin(s * 1.3) * .015f;
        float breath = (float) Math.sin(s * 1.7);
        m.rightArm.xRot = (float) Math.sin(s * .9) * .04f; m.leftArm.xRot = -m.rightArm.xRot;
        m.rightArm.zRot = .07f + breath * .025f + air * .5f; m.leftArm.zRot = -m.rightArm.zRot;
        m.rightLeg.xRot = air * .35f; m.leftLeg.xRot = -air * .25f; m.rightLeg.zRot = .02f; m.leftLeg.zRot = -.02f;
        float w = (now - waveAt) / 1000f; // up, a few waves, down
        if (w > 0 && w < 2.1f) { float k = A.ease(Math.min(w / .3f, (2.1f - w) / .4f)); m.rightArm.zRot += k * (2.45f + .32f * (float) Math.sin(w * 11)); m.head.zRot = k * -.09f; } else m.head.zRot = 0;

        // the shadow stays on the snow and shrinks as they leave it
        g.pose().pushMatrix(); g.pose().translate(cx, foot - .5f); g.pose().scale(1, .2f);
        for (int i = 3; i > 0; i--) A.dot(g, 0, 0, h * (.13f + i * .045f) * (1 - air * .35f), A.a(0x380A1540, 1 - air * .5f));
        g.pose().popMatrix();
        float bh = h * 1.12f, y = foot - up; // the renderer takes window coordinates, so the canvas scale is applied here
        g.submitSkinRenderState(m, sk.body().texturePath(), .97f * h / 2.125f * f, -4f, turn, -1.0625f, Math.round((cx - h * .5f) * f), Math.round((y - h / 2 - bh / 2) * f), Math.round((cx + h * .5f) * f), Math.round((y - h / 2 + bh / 2) * f));
        // breath in the cold
        float q = (s % 4.2f) / 1.9f;
        if (q < 1 && up <= 0 && t > start + fall + .4f) for (int i = 0; i < 3; i++) { float p = Math.max(0, q - i * .09f); Art.cloud(g, cx + look * 9 + (look < 0 ? -1 : 1) * p * (15 + i * 3), foot - h * .765f + nod * 3 - p * 9, 2 + p * 7, .5f * (float) Math.sin(Math.min(1, p) * 3.14f)); }
        return touch;
    }
}
