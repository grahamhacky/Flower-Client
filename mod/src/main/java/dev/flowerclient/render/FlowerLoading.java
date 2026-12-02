package dev.flowerclient.render;

import dev.flowerclient.FlowerClient;
import dev.flowerclient.gui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * The full-screen Flower loading screen: bloom, wordmark, a slim gradient progress line and an
 * optional label.
 *
 * This screen also paints the very first splash, before the client has started. Text is only
 * used once the bundled typefaces are up, and every text draw is guarded: if the game's text
 * pipeline is not ready it falls back to the bitmap wordmark instead of taking the client down.
 */
public final class FlowerLoading {
    public static final int BG = 0x0B090C;

    /** Set for good the first time drawing text here throws, so we never retry it. */
    private static boolean textFailed;

    private FlowerLoading() {}

    /**
     * @param progress 0..1, or negative for an indeterminate bar
     * @param label    text under the bar, or null (keep it null during the splash)
     * @param elapsedMs time since this loading screen appeared
     */
    public static void render(DrawContext ctx, int w, int h, float progress, String label, float alpha, long elapsedMs) {
        if (alpha <= 0.003f) return;
        int a = Math.round(alpha * 255);
        ctx.fillGradient(0, 0, w, h, a << 24 | 0x130D16, a << 24 | BG);

        // soft glow behind the flower
        int cx = w / 2, cy = Math.round(h * 0.40f);
        float radius = Math.min(w, h) * 0.15f;
        for (int i = 6; i >= 1; i--) disc(ctx, cx, cy, Math.round(radius * (0.6f + i * 0.3f)), Math.round(alpha * 6) << 24 | 0xE85D8A);

        float t = elapsedMs / 1000f;
        float grow = Math.min(1f, t / 4.2f);
        FlowerArt.draw(ctx, cx, cy, radius, radius > 40 ? 2 : 1, t, grow, alpha);

        int wy = Math.round(cy + radius * 2.3f);
        float wordAlpha = alpha * Math.min(1f, Math.max(0f, (t - 0.6f) / 1.2f));
        int barTop = -1;

        // Text is only safe once the startup overlay is gone: during the splash the game is still
        // building its render pipeline and a text layer resolves to a shader that does not exist.
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean textOk = !textFailed && mc != null && mc.getOverlay() == null;
        TextRenderer serif = textOk && Fonts.isLoaded() ? Fonts.serif() : null;
        if (serif != null && wordAlpha > 0.01f) {
            try {
                String mark = "Flower";
                int scaled = Math.round(serif.getWidth(mark) * 1.35f);
                int mx = cx - scaled / 2, my = wy - Math.round(serif.fontHeight * 1.35f / 2f);
                ctx.getMatrices().push();
                try {
                    ctx.getMatrices().translate(mx, my, 0);
                    ctx.getMatrices().scale(1.35f, 1.35f, 1f);
                    ctx.drawText(serif, mark, 0, 0, Math.round(255 * wordAlpha) << 24 | (Theme.INK & 0xFFFFFF), false);
                } finally {
                    ctx.getMatrices().pop();
                }
                barTop = wy + Math.round(serif.fontHeight * 1.35f / 2f) + 6;
            } catch (Throwable err) {
                textFailed = true;
                barTop = -1;
                FlowerClient.LOG.warn("Flower loading text disabled, using the bitmap wordmark", err);
            }
        }

        if (barTop < 0) {
            int ww = Math.max(90, Math.min(170, w / 4));
            FlowerTextures.wordmark(ctx, cx, wy, ww, wordAlpha);
            barTop = wy + Math.round(ww * 0.24f) + 8;
        }

        // progress line: rose → pollen → mint, on a hairline track
        int bw = Math.min(180, w / 3), bx = cx - bw / 2, by = barTop;
        Theme.roundedRect(ctx, bx, by, bw, 3, 2, Math.round(alpha * 38) << 24 | 0xFFFFFF);
        if (progress >= 0) {
            int fw = Math.round(bw * Math.min(1f, progress));
            if (fw > 2) Theme.roundedGradient(ctx, bx, by, fw, 3, 2,
                    Math.round(alpha * 255) << 24 | 0xE85D8A, Math.round(alpha * 255) << 24 | 0x9FD8B4);
        } else {
            float p = (t * 0.6f) % 1f;
            int seg = Math.max(20, bw / 3), start = Math.round((bw + seg) * p) - seg;
            int s = Math.max(0, start), e = Math.min(bw, start + seg);
            if (e > s + 2) Theme.roundedGradient(ctx, bx + s, by, e - s, 3, 2,
                    Math.round(alpha * 255) << 24 | 0xE85D8A, Math.round(alpha * 255) << 24 | 0x9FD8B4);
        }

        TextRenderer tr = textOk ? font(mc) : null;
        if (label != null && !label.isEmpty() && tr != null) {
            try {
                int tw = tr.getWidth(label);
                ctx.drawText(tr, label, cx - tw / 2, by + 9,
                        Math.round(alpha * 255) << 24 | (Theme.MUTED & 0xFFFFFF), false);
            } catch (Throwable err) {
                textFailed = true;
                FlowerClient.LOG.warn("Flower loading label disabled", err);
            }
        }
    }

    private static TextRenderer font(MinecraftClient mc) {
        TextRenderer body = Fonts.body();
        return body != null ? body : mc.textRenderer;
    }

    /** Filled circle from horizontal strips (2px tall to keep the fill count low). */
    static void disc(DrawContext ctx, int cx, int cy, int r, int argb) {
        for (int dy = -r; dy < r; dy += 2) {
            int half = (int) Math.sqrt(Math.max(0, r * r - (dy + 1) * (dy + 1)));
            ctx.fill(cx - half, cy + dy, cx + half, cy + dy + 2, argb);
        }
    }
}
