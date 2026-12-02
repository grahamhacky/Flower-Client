package dev.flowerclient.module;

import dev.flowerclient.gui.Theme;
import dev.flowerclient.render.Fonts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.Locale;

/**
 * One HUD line: a small uppercase caption in the accent colour, then the value in the UI
 * typeface. The measured width is cached until the text actually changes, so a module that
 * redraws every frame costs nothing beyond the two draw calls.
 */
public abstract class TextHudModule extends HudModule {
    private static final float LABEL_SCALE = 0.78f;
    private static final int PAD_X = 6;
    private static final int PAD_Y = 3;

    private String cachedLabel;
    private String cachedValue;
    private int cachedWidth = 24;

    protected TextHudModule(String name, String description, boolean on, float x, float y) {
        super(name, description, on, x, y);
    }

    protected abstract String label();
    protected abstract String value(MinecraftClient mc);

    private String caption(MinecraftClient mc) {
        String l = label();
        return l.isEmpty() ? "" : l.toUpperCase(Locale.ROOT);
    }

    private int textX(MinecraftClient mc) {
        String l = caption(mc);
        return PAD_X + (l.isEmpty() ? 0 : Math.round(Theme.width(l) * LABEL_SCALE) + 5);
    }

    @Override
    public int width(MinecraftClient mc) {
        String l = caption(mc), v = value(mc);
        if (!l.equals(cachedLabel) || !v.equals(cachedValue)) {
            cachedLabel = l;
            cachedValue = v;
            int w = Theme.widthStrong(v) + PAD_X * 2;
            if (!l.isEmpty()) w += Math.round(Theme.width(l) * LABEL_SCALE) + 5;
            cachedWidth = Math.max(24, w);
        }
        return cachedWidth;
    }

    @Override public int height(MinecraftClient mc) { return Theme.line() + PAD_Y * 2 + 1; }

    @Override
    public void render(DrawContext ctx, MinecraftClient mc) {
        String l = caption(mc);
        if (!l.isEmpty()) {
            Theme.textScaled(ctx, Fonts.body(), l, PAD_X, PAD_Y + 2, Theme.hudAccent, LABEL_SCALE);
        }
        Theme.textStrong(ctx, value(mc), textX(mc), PAD_Y, Theme.INK);
    }
}
