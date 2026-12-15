package dev.flowerclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Minecraft 26.x (unobfuscated, Mojang names) build of Flower Client.
 *
 * Core HUD first: FPS and coordinates, drawn through the 26.x render-state HUD API
 * (HudElementRegistry + GuiGraphicsExtractor). More modules and the HUD editor are
 * layered on once this renders.
 */
public final class FlowerClient implements ClientModInitializer {
    public static final String MOD_ID = "flowerclient";
    public static final String NAME = "Flower Client";
    public static final Logger LOG = LoggerFactory.getLogger("FlowerClient");

    private static final int WHITE = 0xFFFFFFFF;

    @Override
    public void onInitializeClient() {
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "flower_hud"),
                FlowerClient::renderHud);
        LOG.info("[{}] loaded on Minecraft 26.x.", NAME);
    }

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Font font = mc.font;
        int x = 4;
        int y = 4;
        // 26.x text API: text(font, string|Component, x, y, ARGB color, dropShadow)
        graphics.text(font, mc.getFps() + " FPS", x, y, WHITE, true);
        BlockPos pos = mc.player.blockPosition();
        graphics.text(font, "XYZ " + pos.getX() + " " + pos.getY() + " " + pos.getZ(), x, y + 11, WHITE, true);
    }
}
