package dev.flowerclient.module.impl;

import dev.flowerclient.gui.Theme;
import dev.flowerclient.module.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffectInstance;

import java.util.ArrayList;
import java.util.List;

public class PotionEffectsModule extends HudModule {
    private static final String[] ROMAN = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};
    private static final int REFRESH_TICKS = 10;

    /** Each row: {name, time}. Rebuilt on a timer instead of three times per frame. */
    private List<String[]> rows = List.of();
    private int listWidth = 0;
    private int ticks;

    public PotionEffectsModule() { super("Potion Effects", "Active effects with time left", true, 4, 300); }

    private List<String[]> read(MinecraftClient mc) {
        if (mc.player == null) return List.of();
        List<String[]> out = new ArrayList<>();
        for (StatusEffectInstance e : mc.player.getStatusEffects()) {
            int amp = e.getAmplifier();
            String name = e.getEffectType().value().getName().getString()
                    + (amp >= 0 && amp < ROMAN.length ? ROMAN[amp] : " " + (amp + 1));
            String time;
            if (e.isInfinite()) time = "\u221E";
            else {
                int secs = e.getDuration() / 20;
                time = String.format("%d:%02d", secs / 60, secs % 60);
            }
            out.add(new String[]{name, time});
        }
        return out;
    }

    private void refresh(MinecraftClient mc) {
        rows = read(mc);
        int w = Theme.width("Speed II  0:00");
        for (String[] r : rows) w = Math.max(w, Theme.width(r[0]) + 12 + Theme.widthStrong(r[1]));
        listWidth = w + PAD * 2 + 1;
    }

    @Override public void tick(MinecraftClient mc) {
        if (mc.player == null) { rows = List.of(); return; }
        if (ticks++ % REFRESH_TICKS == 0) refresh(mc);
    }

    @Override public float[] defaultPosition(MinecraftClient mc, int sw, int sh) { return new float[]{sw - width(mc) - 4, 78}; }

    @Override public boolean shouldRender(MinecraftClient mc) {
        return mc.player != null && !mc.player.getStatusEffects().isEmpty();
    }

    @Override public int width(MinecraftClient mc) {
        if (rows.isEmpty() && mc.player != null) refresh(mc);
        return Math.max(48, listWidth);
    }

    private static int rowGap() { return Theme.line() + 2; }

    @Override public int height(MinecraftClient mc) {
        return Math.max(1, rows.size()) * rowGap() + PAD * 2 - 2;
    }

    @Override
    public void render(DrawContext ctx, MinecraftClient mc) {
        if (rows.isEmpty()) { Theme.caption(ctx, "No effects", PAD + 1, PAD, Theme.MUTED); return; }
        int w = width(mc), gap = rowGap();
        for (int i = 0; i < rows.size(); i++) {
            int y = PAD + i * gap;
            Theme.text(ctx, rows.get(i)[0], PAD + 1, y, Theme.INK);
            Theme.textStrong(ctx, rows.get(i)[1], w - PAD - Theme.widthStrong(rows.get(i)[1]), y, Theme.hudAccent);
        }
    }
}
