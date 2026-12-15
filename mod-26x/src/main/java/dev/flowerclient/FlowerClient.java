package dev.flowerclient;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Minecraft 26.x entry point (Mojang mappings build).
 *
 * Step 1 of the 26.x port: this establishes the Mojang-mappings / Loom 1.15 / Java 25
 * toolchain and build so CI can confirm a Flower jar builds for 26.x at all. The HUD,
 * modules, mixins and GUI are ported on top of this once the build is green — they use
 * Mojang names (Minecraft, GuiGraphics, Component, …) that differ from the Yarn-based
 * 1.21.1 source, so they are brought over deliberately rather than renamed blindly.
 */
public final class FlowerClient implements ClientModInitializer {
    public static final String MOD_ID = "flowerclient";
    public static final String NAME = "Flower Client";
    public static final Logger LOG = LoggerFactory.getLogger("FlowerClient");

    @Override
    public void onInitializeClient() {
        LOG.info("[{}] loaded on Minecraft 26.x (Mojang mappings build).", NAME);
    }
}
