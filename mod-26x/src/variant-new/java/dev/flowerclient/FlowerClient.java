package dev.flowerclient;

import dev.flowerclient.cosmetics.CosmeticsBoot;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point for Minecraft 26.4+ where the HUD element receives only the graphics
 * object. Shared rendering lives in {@link FlowerHud}.
 */
public final class FlowerClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("FlowerClient");

    @Override
    public void onInitializeClient() {
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(FlowerHud.MOD_ID, "flower_hud"),
                graphics -> FlowerHud.draw(graphics));
        CosmeticsBoot.init();
        LOG.info("[{}] loaded on Minecraft 26.x.", FlowerHud.NAME);
    }
}
