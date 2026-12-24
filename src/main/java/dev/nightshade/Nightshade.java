package dev.nightshade;

import dev.nightshade.core.Client;
import dev.nightshade.gui.ClickGui;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class Nightshade implements ClientModInitializer {
    public static KeyMapping menu;

    @Override
    public void onInitializeClient() {
        Client.init();
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("nightshade", "main"));
        menu = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.nightshade.menu", 345, cat)); // right ctrl
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("nightshade", "hud"),
            (g, delta) -> Client.frame(g, delta.getGameTimeDeltaPartialTick(true)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> Client.left());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.consumeClick()) mc.setScreen(new ClickGui());
            Client.tick(mc);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(s -> dev.nightshade.modules.Friends.clean());
        dev.nightshade.dev.AutoTest.init();
    }
}
