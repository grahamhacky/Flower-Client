package dev.flowerclient.module.impl;

import dev.flowerclient.module.Category;
import dev.flowerclient.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/** A subtle field of drifting, twinkling stars drawn over the screen. */
public class StarfieldModule extends Module {
    private static final int COUNT = 90;
    private final float[] bx = new float[COUNT]; // base position 0..1
    private final float[] by = new float[COUNT];
    private final float[] drift = new float[COUNT];
    private final float[] phase = new float[COUNT];
    private final int[] size = new int[COUNT];
    private final boolean[] rose = new boolean[COUNT];
    private boolean seeded;

    public StarfieldModule() { super("Starfield", "Drifting, twinkling stars across the screen", Category.UTILITY, false); }

    private void seed() {
        Random r = new Random(0xF107E7L);
        for (int i = 0; i < COUNT; i++) {
            bx[i] = r.nextFloat();
            by[i] = r.nextFloat();
            drift[i] = 0.003f + r.nextFloat() * 0.012f;
            phase[i] = r.nextFloat() * 6.2832f;
            size[i] = r.nextInt(10) < 2 ? 2 : 1;
            rose[i] = r.nextInt(4) == 0;
        }
        seeded = true;
    }

    /** Draws the whole starfield. Called from the HUD render pass. */
    public void renderOverlay(DrawContext ctx, MinecraftClient mc) {
        if (!isEnabled()) return;
        if (!seeded) seed();
        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        double t = System.nanoTime() / 1e9;
        for (int i = 0; i < COUNT; i++) {
            float fx = ((bx[i] + (float) (t * drift[i])) % 1f + 1f) % 1f;
            float fy = ((by[i] + (float) (Math.sin(t * 0.1 + phase[i]) * 0.015f)) % 1f + 1f) % 1f;
            int x = Math.round(fx * sw);
            int y = Math.round(fy * sh);
            float tw = 0.3f + 0.7f * (float) (0.5 + 0.5 * Math.sin(t * 2.0 + phase[i]));
            int a = Math.round(tw * 150);
            int rgb = rose[i] ? 0xF4A6C0 : 0xFFFFFF;
            int col = (a << 24) | rgb;
            int s = size[i];
            ctx.fill(x, y, x + s, y + s, col);
            if (s > 1) {
                int glow = (Math.round(tw * 60) << 24) | rgb;
                ctx.fill(x - 1, y, x, y + s, glow);
                ctx.fill(x + s, y, x + s + 1, y + s, glow);
                ctx.fill(x, y - 1, x + s, y, glow);
                ctx.fill(x, y + s, x + s, y + s + 1, glow);
            }
        }
    }
}
