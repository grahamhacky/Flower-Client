package dev.flowerclient.module.impl;

import dev.flowerclient.gui.Theme;
import dev.flowerclient.module.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

/** Where you are and how the connection looks: server name, players online and ping. */
public class ServerInfoModule extends HudModule {
    private static final int W = 118, H = 32;

    public ServerInfoModule() { super("Server Info", "Server, players and latency", false, 0, 0); }

    @Override public float[] defaultPosition(MinecraftClient mc, int sw, int sh) { return new float[]{sw - W - 6, 6}; }
    @Override public int width(MinecraftClient mc) { return W; }
    @Override public int height(MinecraftClient mc) { return H; }

    @Override public boolean shouldRender(MinecraftClient mc) {
        return mc.player != null && mc.getNetworkHandler() != null;
    }

    private static String name(MinecraftClient mc) {
        var entry = mc.getCurrentServerEntry();
        if (entry == null) return "Singleplayer";
        String n = entry.name == null || entry.name.isBlank() ? entry.address : entry.name;
        return n.length() > 22 ? n.substring(0, 21) + "\u2026" : n;
    }

    private static int ping(MinecraftClient mc) {
        if (mc.player == null || mc.getNetworkHandler() == null) return -1;
        PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return e == null ? -1 : e.getLatency();
    }

    @Override
    public void render(DrawContext ctx, MinecraftClient mc) {
        Theme.textStrong(ctx, name(mc), 7, 5, Theme.INK);

        int players = mc.getNetworkHandler() == null ? 0 : mc.getNetworkHandler().getPlayerList().size();
        Theme.caption(ctx, mc.isInSingleplayer() ? "singleplayer" : players + " players online", 7, 19, Theme.MUTED);

        int latency = ping(mc);
        String text = latency < 0 ? "\u2014" : latency + " ms";
        int color = latency < 0 ? Theme.MUTED : latency < 60 ? Theme.LEAF : latency < 150 ? Theme.POLLEN : Theme.ROSE;
        Theme.textStrong(ctx, text, W - 7 - Theme.widthStrong(text), 5, color);
    }
}
