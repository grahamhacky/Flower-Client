package dev.flowerclient.module.impl;

import dev.flowerclient.gui.Theme;
import dev.flowerclient.module.Category;
import dev.flowerclient.module.Module;
import dev.flowerclient.music.Lyrics;
import dev.flowerclient.music.MusicConfig;
import dev.flowerclient.music.MusicService;
import dev.flowerclient.music.NowPlaying;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Draws a now-playing bar at the top and synced lyrics in the lower third. */
public class MusicModule extends Module {
    public MusicModule() { super("Music", "Now-playing bar and synced lyrics from your music", Category.UTILITY, false); }

    @Override protected void onEnable() { MusicConfig.enabled = true; }
    @Override protected void onDisable() { MusicConfig.enabled = false; }

    public void renderOverlay(DrawContext ctx, MinecraftClient mc) {
        if (!isEnabled()) return;
        NowPlaying np = MusicService.now();
        if (np == null) return;
        int sw = mc.getWindow().getScaledWidth();
        drawBar(ctx, np, sw);
        if (MusicConfig.showLyrics) drawLyrics(ctx, mc, np, sw);
    }

    private void drawBar(DrawContext ctx, NowPlaying np, int sw) {
        String title = np.title.isEmpty() ? "—" : np.title;
        String artist = np.artist;
        int h = 34;
        int inner = 150;
        int w = Math.min(280, Math.max(160, 34 + Math.max(Theme.width(title), Theme.width(artist)) + 16));
        int x = (sw - w) / 2, y = 6;
        Theme.shadow(ctx, x, y, w, h, 10);
        Theme.roundedGradient(ctx, x, y, w, h, 10, Theme.HUD_TOP, Theme.HUD_BOT);
        Theme.roundedOutline(ctx, x, y, w, h, 10, 0x22FFFFFF);

        // animated equaliser
        int ex = x + 12, eBase = y + h / 2 + 6;
        long t = System.currentTimeMillis();
        for (int i = 0; i < 4; i++) {
            double ph = t / 180.0 + i * 1.3;
            int bh = np.playing ? (int) (3 + 6 * (0.5 + 0.5 * Math.sin(ph))) : 3;
            ctx.fill(ex + i * 4, eBase - bh, ex + i * 4 + 2, eBase, Theme.hudAccent);
        }

        int tx = x + 34, maxW = w - 44;
        Theme.text(ctx, trim(title, maxW), tx, y + 7, Theme.TEXT, true);
        Theme.text(ctx, trim(artist, maxW), tx, y + 19, Theme.MUTED, true);

        if (np.durationMs > 0 && np.hasPosition()) {
            float p = Math.min(1f, np.position() / (float) np.durationMs);
            int px = x + 10, pw = w - 20, py = y + h - 5;
            ctx.fill(px, py, px + pw, py + 1, 0x33FFFFFF);
            ctx.fill(px, py, px + Math.round(pw * p), py + 1, Theme.ACCENT_DEEP);
        }
    }

    private void drawLyrics(DrawContext ctx, MinecraftClient mc, NowPlaying np, int sw) {
        Lyrics ly = MusicService.lyrics();
        if (ly == null || !ly.synced || !np.hasPosition()) return;
        int idx = ly.indexAt(np.position());
        if (idx < 0) return;
        int cy = (int) (mc.getWindow().getScaledHeight() * 0.62);
        drawCentered(ctx, ly.line(idx), sw / 2f, cy, Theme.TEXT, 1.15f);
        String nxt = ly.line(idx + 1);
        if (!nxt.isEmpty()) drawCentered(ctx, nxt, sw / 2f, cy + 18, 0x80F5EEF1, 0.9f);
    }

    private void drawCentered(DrawContext ctx, String s, float cx, float y, int color, float scale) {
        if (s == null || s.isEmpty()) return;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(cx, y, 0);
        ctx.getMatrices().scale(scale, scale, 1f);
        Theme.text(ctx, s, -Theme.width(s) / 2, 0, color, true);
        ctx.getMatrices().pop();
    }

    private static String trim(String s, int maxW) {
        if (s.isEmpty() || Theme.width(s) <= maxW) return s;
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (Theme.width(b.toString() + c + "…") > maxW) break;
            b.append(c);
        }
        return b.append("…").toString();
    }
}
