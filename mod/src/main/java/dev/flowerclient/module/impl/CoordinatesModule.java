package dev.flowerclient.module.impl;

import dev.flowerclient.gui.Theme;
import dev.flowerclient.module.HudModule;
import dev.flowerclient.render.Fonts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class CoordinatesModule extends HudModule {
    private static final int REFRESH_TICKS = 5;

    private final String[] lines = {"X 0", "Y 0", "Z 0", "Plains"};
    private int cachedWidth = 60;
    private int ticks;

    public CoordinatesModule() { super("Coordinates", "XYZ position and biome", true, 4, 118); }

    private void refresh(MinecraftClient mc) {
        var p = mc.player;
        if (p == null) return;
        String biome = mc.world == null ? "?" : mc.world.getBiome(p.getBlockPos()).getKey()
                .map(k -> pretty(k.getValue().getPath())).orElse("?");
        lines[0] = "X " + p.getBlockX();
        lines[1] = "Y " + p.getBlockY();
        lines[2] = "Z " + p.getBlockZ();
        lines[3] = biome;
        int w = 0;
        for (int i = 0; i < 4; i++) {
            int lw = i < 3 ? Theme.width(lines[i].substring(2)) + 11 : Theme.captionWidth(lines[3]);
            w = Math.max(w, lw);
        }
        cachedWidth = w + PAD * 2 + 1;
    }

    @Override
    public void tick(MinecraftClient mc) {
        if (mc.player == null) return;
        if (ticks++ % REFRESH_TICKS == 0) refresh(mc);
    }

    private static String pretty(String id) {
        StringBuilder b = new StringBuilder();
        for (String part : id.split("_")) {
            if (part.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return b.toString();
    }

    @Override public int width(MinecraftClient mc) {
        if (mc.player == null) return 60;
        if (ticks == 0) refresh(mc);
        return cachedWidth;
    }

    private static int rowGap() { return Theme.line() + 2; }

    @Override public int height(MinecraftClient mc) { return 3 * rowGap() + 10 + PAD * 2; }

    @Override
    public void render(DrawContext ctx, MinecraftClient mc) {
        if (mc.player == null) return;
        for (int i = 0; i < 3; i++) {
            int y = PAD + i * rowGap();
            Theme.textScaled(ctx, Fonts.body(), lines[i].substring(0, 1), PAD + 1, y + 1, Theme.hudAccent, 0.78f);
            Theme.textStrong(ctx, lines[i].substring(2), PAD + 12, y, Theme.INK);
        }
        Theme.caption(ctx, lines[3], PAD + 1, PAD + 3 * rowGap() + 1, Theme.MUTED);
    }
}
