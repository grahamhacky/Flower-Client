package dev.flowerclient.module.impl;

import dev.flowerclient.gui.Theme;
import dev.flowerclient.module.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Health, absorption and hunger as numbers with slim bars - easier to read than half-hearts. */
public class HealthModule extends HudModule {
    private static final int W = 96, H = 32;

    public HealthModule() { super("Health", "Health, absorption and hunger", false, 0, 0); }

    @Override public float[] defaultPosition(MinecraftClient mc, int sw, int sh) { return new float[]{sw / 2f - W / 2f, sh - 84}; }
    @Override public int width(MinecraftClient mc) { return W; }
    @Override public int height(MinecraftClient mc) { return H; }

    @Override public boolean shouldRender(MinecraftClient mc) { return mc.player != null; }

    @Override
    public void render(DrawContext ctx, MinecraftClient mc) {
        var p = mc.player;
        if (p == null) return;

        float hp = p.getHealth();
        float max = Math.max(1f, p.getMaxHealth());
        float absorb = p.getAbsorptionAmount();
        float food = p.getHungerManager().getFoodLevel();

        row(ctx, 5, "HP", Math.round(hp + absorb), hp / max, Theme.ACCENT_DEEP);
        row(ctx, 19, "FOOD", Math.round(food), food / 20f, Theme.LEAF);
        if (absorb > 0) {
            Theme.caption(ctx, "+" + Math.round(absorb) + " absorb", W - 7 - Theme.captionWidth("+" + Math.round(absorb) + " absorb"), 6, Theme.POLLEN);
        }
    }

    private void row(DrawContext ctx, int y, String name, long value, float frac, int color) {
        Theme.caption(ctx, name, 6, y + 1, Theme.MUTED);
        String text = String.valueOf(value);
        int bx = 6 + Theme.captionWidth(name) + 6;
        Theme.textStrong(ctx, text, bx, y, Theme.INK);
        int barX = bx + Theme.widthStrong(text) + 6;
        int barW = Math.max(8, W - barX - 7);
        Theme.roundedRect(ctx, barX, y + 3, barW, 3, 2, 0x1AFFFFFF);
        int fill = Math.round(barW * Math.max(0f, Math.min(1f, frac)));
        if (fill > 1) Theme.roundedRect(ctx, barX, y + 3, fill, 3, 2, color);
    }
}
