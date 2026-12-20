package dev.flowerclient.cosmetics;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Wires up cosmetics: the wardrobe key (K), a "Wardrobe" button on the pause menu, and the particle ticker.
 * Flower 2.0 moved the key from O to K because O opens the friends list in Minecraft 26.3+. The mapping got
 * a new id so the new default applies even where an old options.txt still binds the old one to O.
 */
public final class CosmeticsBoot {
    private CosmeticsBoot() {}

    private static KeyMapping open;

    public static void init() {
        Cosmetics.load();
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("flowerclient", "flower"));
        open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.flowerclient.wardrobe", 75, cat));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) mc.setScreenAndShow(new CosmeticsScreen(null));
            CosmeticFx.tick(mc);
        });

        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof PauseScreen)) return;
            Button b = Button.builder(Component.literal("✿ Wardrobe  [K]"), btn -> mc.setScreenAndShow(new CosmeticsScreen(screen)))
                .bounds(8, 8, 104, 20).build();
            Screens.getWidgets(screen).add(b);
        });
    }
}
