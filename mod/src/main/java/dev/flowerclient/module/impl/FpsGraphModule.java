package dev.flowerclient.module.impl;

import dev.flowerclient.gui.Theme;
import dev.flowerclient.module.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Frame rate now, plus a short history so stutters are visible instead of just a number. */
public class FpsGraphModule extends HudModule {
    private static final int W = 82, H = 30, SAMPLES = 60;
    private static final int GRAPH_Y = 18, GRAPH_H = 7;

    private final int[] history = new int[SAMPLES];
    private int cursor, filled;

    public FpsGraphModule() { super("FPS Graph", "Frame rate history", false, 0, 0); }

    @Override public float[] defaultPosition(MinecraftClient mc, int sw, int sh) { return new float[]{sw - W - 6, 42}; }
    @Override public int width(MinecraftClient mc) { return W; }
    @Override public int height(MinecraftClient mc) { return H; }

    @Override
    public void tick(MinecraftClient mc) {
        history[cursor] = Math.max(0, mc.getCurrentFps());
        cursor = (cursor + 1) % SAMPLES;
        if (filled < SAMPLES) filled++;
    }

    @Override
    public void render(DrawContext ctx, MinecraftClient mc) {
        int fps = Math.max(0, mc.getCurrentFps());
        String value = String.valueOf(fps);
        Theme.textStrong(ctx, value, 7, 5, Theme.INK);
        Theme.caption(ctx, "fps", 9 + Theme.widthStrong(value), 7, Theme.MUTED);

        int gx = 7, gw = W - 14;
        ctx.fill(gx, GRAPH_Y + GRAPH_H, gx + gw, GRAPH_Y + GRAPH_H + 1, 0x1AFFFFFF);
        if (filled == 0) return;

        int peak = 60;
        for (int i = 0; i < filled; i++) peak = Math.max(peak, history[(cursor - filled + i + SAMPLES * 2) % SAMPLES]);
        int step = Math.max(1, Math.round(gw / (float) SAMPLES));
        for (int i = 0; i < filled; i++) {
            int v = history[(cursor - filled + i + SAMPLES * 2) % SAMPLES];
            int bh = Math.max(1, Math.round(v / (float) peak * GRAPH_H));
            int x = gx + Math.round(i * gw / (float) SAMPLES);
            int color = Theme.lerpColor(Theme.ROSE, Theme.LEAF, v / (float) peak);
            ctx.fill(x, GRAPH_Y + GRAPH_H - bh, Math.min(gx + gw, x + step), GRAPH_Y + GRAPH_H,
                    Theme.withAlpha(color, 0.85f));
        }
    }
}
