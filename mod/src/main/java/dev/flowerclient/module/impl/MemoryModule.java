package dev.flowerclient.module.impl;

import dev.flowerclient.gui.Theme;
import dev.flowerclient.module.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** How much of the game's heap is in use, with a slim usage bar. */
public class MemoryModule extends HudModule {
    private static final int W = 96, H = 30;

    private long usedMb, maxMb;
    private String label = "0 / 0 MB";

    public MemoryModule() { super("Memory", "Heap usage of the game", false, 0, 0); }

    /* No default position: joins the left column so it never lands on the right-hand stack. */
    @Override public float[] defaultPosition(MinecraftClient mc, int sw, int sh) { return null; }
    @Override public int width(MinecraftClient mc) { return W; }
    @Override public int height(MinecraftClient mc) { return H; }

    @Override
    public void tick(MinecraftClient mc) {
        Runtime rt = Runtime.getRuntime();
        maxMb = rt.maxMemory() / 1048576L;
        usedMb = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
        String next = usedMb + " / " + maxMb + " MB";
        if (!next.equals(label)) label = next;
    }

    @Override
    public void render(DrawContext ctx, MinecraftClient mc) {
        Theme.caption(ctx, "RAM", 7, 5, Theme.MUTED);
        Theme.textStrong(ctx, label, 7 + Theme.captionWidth("RAM") + 6, 4, Theme.INK);

        float frac = maxMb <= 0 ? 0 : Math.min(1f, usedMb / (float) maxMb);
        int bx = 7, by = 19, bw = W - 14, bh = 4;
        Theme.roundedRect(ctx, bx, by, bw, bh, 2, 0x1AFFFFFF);
        int fill = Math.round(bw * frac);
        if (fill > 1) {
            int color = frac > 0.85f ? Theme.ROSE : Theme.lerpColor(Theme.LEAF, Theme.POLLEN, Math.max(0f, (frac - 0.5f) * 2f));
            Theme.roundedRect(ctx, bx, by, fill, bh, 2, color);
        }
    }
}
