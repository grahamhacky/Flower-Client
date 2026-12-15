package dev.flowerclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Minecraft 26.x (unobfuscated, Mojang names) build of Flower Client.
 *
 * Renders the Flower HUD through the 26.x render-state HUD API (HudElementRegistry
 * + GuiGraphicsExtractor.text). Modules here are the ones that compute cleanly from
 * the client + player state; input-driven ones (CPS, keystrokes) and the drag HUD
 * editor are layered on in later updates.
 */
public final class FlowerClient implements ClientModInitializer {
    public static final String MOD_ID = "flowerclient";
    public static final String NAME = "Flower Client";
    public static final Logger LOG = LoggerFactory.getLogger("FlowerClient");

    private static final int LABEL = 0xFFF4A6C0; // rose accent (ARGB)
    private static final int VALUE = 0xFFFFFFFF; // white (ARGB)
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("h:mm a");
    private static final String[] DIRS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    @Override
    public void onInitializeClient() {
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "flower_hud"),
                FlowerClient::renderHud);
        LOG.info("[{}] loaded on Minecraft 26.x.", NAME);
    }

    private static void renderHud(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Font font = mc.font;
        int x = 4;
        int y = 4;

        y = line(graphics, font, x, y, "FPS ", mc.getFps() + "");

        BlockPos pos = mc.player.blockPosition();
        y = line(graphics, font, x, y, "XYZ ", pos.getX() + " " + pos.getY() + " " + pos.getZ());

        float yaw = mc.player.getYRot() % 360;
        if (yaw < 0) yaw += 360;
        String dir = DIRS[Math.round(yaw / 45f) % 8];
        y = line(graphics, font, x, y, "Facing ", dir);

        Vec3 v = mc.player.getDeltaMovement();
        double bps = Math.sqrt(v.x * v.x + v.z * v.z) * 20.0;
        y = line(graphics, font, x, y, "Speed ", String.format("%.1f b/s", bps));

        line(graphics, font, x, y, "", LocalTime.now().format(CLOCK));
    }

    /** Draws "label value" and returns the next y. */
    private static int line(GuiGraphicsExtractor g, Font font, int x, int y, String label, String value) {
        int cx = x;
        if (!label.isEmpty()) {
            g.text(font, label, cx, y, LABEL, true);
            cx += font.width(label);
        }
        g.text(font, value, cx, y, VALUE, true);
        return y + font.lineHeight + 2;
    }
}
