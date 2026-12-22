package dev.flowerclient;

import dev.flowerclient.cosmetics.CosmeticFx;
import dev.flowerclient.cosmetics.Cosmetics;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.hud.Modules;
import dev.flowerclient.screen.FlowerMenuScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Flower Client 4 for Minecraft 1.21.11. */
public final class FlowerClient implements ClientModInitializer {
    public static final String MOD_ID = "flowerclient";
    private static final Logger LOG = LoggerFactory.getLogger("FlowerClient");

    public static KeyMapping menuKey, wardrobeKey;

    @Override
    public void onInitializeClient() {
        Modules.init();
        Cosmetics.load();

        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "flower"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.flowerclient.menu", 344, cat));      // right shift
        wardrobeKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.flowerclient.wardrobe", 75, cat)); // K

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath(MOD_ID, "hud"), (graphics, delta) -> { if (dev.flowerclient.dev.Bench.ON) dev.flowerclient.dev.Bench.hud(graphics); else Modules.renderHud(graphics); });
        HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS, vanilla -> (graphics, delta) -> { if (!Modules.ownEffects()) vanilla.render(graphics, delta); });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> Places.joined(mc));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> Places.left());

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menuKey.consumeClick()) mc.setScreen(new FlowerMenuScreen(null));
            while (wardrobeKey.consumeClick()) mc.setScreen(new CosmeticsScreen(null));
            Modules.tick(mc);
            CosmeticFx.tick(mc);
        });

        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof PauseScreen)) return;
            Screens.getButtons(screen).add(Button.builder(Component.literal("Flower"), b -> mc.setScreen(new FlowerMenuScreen(screen)))
                .bounds(8, 8, 70, 20).build());
            Screens.getButtons(screen).add(Button.builder(Component.literal("Wardrobe"), b -> mc.setScreen(new CosmeticsScreen(screen)))
                .bounds(82, 8, 70, 20).build());
        });

        dev.flowerclient.dev.AutoTest.init();
        dev.flowerclient.dev.Bench.init();
        LOG.info("Flower Client loaded for Minecraft 1.21.11");
    }
}
