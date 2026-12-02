package dev.flowerclient.gui;

import dev.flowerclient.render.Fonts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.IdentityHashMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Flower's design system: the launcher/website palette, the typefaces and the drawing helpers
 * every screen and HUD module uses.
 *
 * The look is intentionally the same as the launcher: near-black warm surfaces, blush petals,
 * a mint leaf accent, hairline borders, soft shadows and generous spacing. Panels are rounded,
 * text is real vector type (see {@link Fonts}), and nothing is drawn as a 1px pixel box.
 *
 * Geometry is cached so a HUD panel costs a handful of fills per frame instead of one per row.
 */
public final class Theme {
    // ---- palette (byte-for-byte the launcher's CSS variables) ---------------
    public static final int BG = 0xFF0B090C;
    public static final int BG_2 = 0xFF141014;
    public static final int BG_3 = 0xFF1C171C;

    public static final int INK = 0xFFF3EBEE;
    public static final int INK_2 = 0xFFB9ADB3;
    public static final int MUTED = 0xFF7D7178;

    public static final int PETAL = 0xFFF4A6C0;
    public static final int ROSE = 0xFFE85D8A;
    public static final int LEAF = 0xFF9FD8B4;
    public static final int POLLEN = 0xFFFFD678;

    // ---- names the rest of the mod already uses -----------------------------
    public static final int ACCENT = PETAL;
    public static final int ACCENT_DEEP = ROSE;
    public static final int ACCENT_SOFT = 0xFFF7C3D4;
    public static final int TEXT = INK;

    /** HUD glass: a barely-there gradient so boxes read as glass, not paint. */
    public static final int HUD_TOP = 0xE61A151F;
    public static final int HUD_BOT = 0xE60B0810;
    public static final int HUD_BG = HUD_TOP;

    public static final int PANEL = 0xF00E0B0F;
    public static final int PANEL_2 = 0xFF161216;
    public static final int PANEL_3 = 0xFF201A20;
    public static final int LINE = 0x16FFECF4;

    public static final int GLASS_TOP = 0x8C17121A;
    public static final int GLASS_BOT = 0x8C0C090F;
    public static final int GLASS = 0x8C120E15;
    public static final int GLASS_EDGE = 0x1EFFECF4;
    public static final int GLASS_SHINE = 0x16FFFFFF;
    public static final int GLASS_TILE_TOP = 0x0EFFFFFF;
    public static final int GLASS_TILE_BOT = 0x06FFFFFF;
    public static final int GLASS_TILE = 0x0AFFFFFF;
    public static final int GLASS_HOVER_TOP = 0x20FFFFFF;
    public static final int GLASS_HOVER_BOT = 0x0CFFFFFF;
    public static final int GLASS_HOVER = 0x16FFFFFF;
    public static final int GLASS_OFF = 0x33FFFFFF;

    /** HUD accent. Biome Tint changes this every tick; otherwise it stays the blush petal. */
    public static int hudAccent = PETAL;

    private Theme() {}

    // ---- type ---------------------------------------------------------------

    public static int line() {
        TextRenderer tr = Fonts.body();
        return tr == null ? 9 : tr.fontHeight;
    }

    public static int width(String s) { return measure(Fonts.body(), s); }
    public static int widthStrong(String s) { return measure(Fonts.strong(), s); }
    public static int widthSerif(String s) { return measure(Fonts.serif(), s); }
    public static int widthWordmark(String s) { return measure(Fonts.wordmark(), s); }

    private static final Map<TextRenderer, Map<String, Integer>> WIDTHS = new IdentityHashMap<>();

    private static int measure(TextRenderer tr, String s) {
        if (tr == null || s == null) return 0;
        Map<String, Integer> cache = WIDTHS.computeIfAbsent(tr, k -> new HashMap<>());
        Integer hit = cache.get(s);
        if (hit != null) return hit;
        int w = tr.getWidth(s);
        if (cache.size() > 600) cache.clear();
        cache.put(s, w);
        return w;
    }

    /** Drops measured widths (called when the typeface set changes). */
    public static void invalidateTextCache() { WIDTHS.clear(); }

    public static Text mono(String s) { return Text.literal(s); }

    public static int text(DrawContext ctx, String s, int x, int y, int color, boolean shadow) {
        TextRenderer tr = Fonts.body();
        return tr == null ? 0 : ctx.drawText(tr, s, x, y, color, shadow);
    }

    public static int text(DrawContext ctx, String s, int x, int y, int color) {
        return text(ctx, s, x, y, color, false);
    }

    public static void textStrong(DrawContext ctx, String s, int x, int y, int color) {
        TextRenderer tr = Fonts.strong();
        if (tr != null) ctx.drawText(tr, s, x, y, color, false);
    }

    public static void textSerif(DrawContext ctx, String s, int x, int y, int color) {
        TextRenderer tr = Fonts.serif();
        if (tr != null) ctx.drawText(tr, s, x, y, color, false);
    }

    /** Text drawn at a fraction of its size - used for captions under labels. */
    public static void textScaled(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color, float scale) {
        if (tr == null) return;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(scale, scale, 1f);
        ctx.drawText(tr, s, 0, 0, color, false);
        ctx.getMatrices().pop();
    }

    public static void caption(DrawContext ctx, String s, int x, int y, int color) {
        textScaled(ctx, Fonts.body(), s, x, y, color, 0.78f);
    }

    public static int captionWidth(String s) { return Math.round(width(s) * 0.78f); }

    public static void textStrongScaled(DrawContext ctx, String s, int x, int y, int color, float scale) {
        textScaled(ctx, Fonts.strong(), s, x, y, color, scale);
    }

    public static void textCentered(DrawContext ctx, String s, int cx, int y, int color) {
        text(ctx, s, cx - width(s) / 2, y, color);
    }

    public static void textRight(DrawContext ctx, String s, int right, int y, int color) {
        text(ctx, s, right - width(s), y, color);
    }

    /** The launcher wordmark: "Flower" in Instrument Serif Italic. */
    public static void wordmark(DrawContext ctx, int x, int y, int color) {
        TextRenderer tr = Fonts.wordmark();
        if (tr != null) ctx.drawText(tr, "Flower", x, y, color, false);
    }

    public static int wordmarkWidth() { return widthWordmark("Flower"); }

    public static int wordmarkHeight() {
        TextRenderer tr = Fonts.wordmark();
        return tr == null ? 16 : tr.fontHeight;
    }

    // ---- rounded primitives -------------------------------------------------

    private static final int MAX_RADIUS = 16;
    /** INSETS[r][d] = how far the row `d` pixels from an edge is inset for corner radius r. */
    private static final int[][] INSETS = new int[MAX_RADIUS + 1][];

    static {
        for (int r = 0; r <= MAX_RADIUS; r++) {
            INSETS[r] = new int[Math.max(1, r)];
            for (int d = 0; d < r; d++) {
                int e = r - d - 1;
                INSETS[r][d] = (int) Math.ceil(r - Math.sqrt(Math.max(0, (double) r * r - (double) e * e)));
            }
        }
    }

    private static int clampRadius(int r, int w, int h) {
        return Math.max(0, Math.min(r, Math.min(w, h) / 2));
    }

    private static int inset(int r, int row, int h) {
        int d = Math.min(row, h - 1 - row);
        if (d < 0 || r <= 0 || d >= r) return 0;
        return INSETS[r][d];
    }

    /** Solid rounded rectangle: one fill for the body, one per cap row. */
    public static void roundedRect(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = clampRadius(r, w, h);
        if (r == 0) { ctx.fill(x, y, x + w, y + h, color); return; }
        if (h > 2 * r) ctx.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            int k = inset(r, i, h);
            ctx.fill(x + k, y + i, x + w - k, y + i + 1, color);
            int bottom = y + h - 1 - i;
            if (bottom > y + i) ctx.fill(x + k, bottom, x + w - k, bottom + 1, color);
        }
    }

    /** Rounded rectangle with a vertical gradient: one gradient fill for the body. */
    public static void roundedGradient(DrawContext ctx, int x, int y, int w, int h, int r, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        r = clampRadius(r, w, h);
        if (r == 0) { ctx.fillGradient(x, y, x + w, y + h, top, bottom); return; }
        if (h > 2 * r) {
            float t0 = r / (float) (h - 1);
            float t1 = (h - 1 - r) / (float) (h - 1);
            ctx.fillGradient(x, y + r, x + w, y + h - r, lerpColor(top, bottom, t0), lerpColor(top, bottom, t1));
        }
        for (int i = 0; i < r; i++) {
            int k = inset(r, i, h);
            int cTop = lerpColor(top, bottom, h <= 1 ? 0 : i / (float) (h - 1));
            ctx.fill(x + k, y + i, x + w - k, y + i + 1, cTop);
            int row = h - 1 - i;
            if (row > i) {
                int cBot = lerpColor(top, bottom, row / (float) (h - 1));
                ctx.fill(x + k, y + row, x + w - k, y + row + 1, cBot);
            }
        }
    }

    /**
     * 1px rounded ring, drawn over whatever is already there. The four straight edges are single
     * fills and only the corner arcs are drawn row by row, so a panel border costs ~4r fills
     * instead of 2 per row.
     */
    public static void roundedOutline(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = clampRadius(r, w, h);
        ctx.fill(x + r, y, x + w - r, y + 1, color);
        ctx.fill(x + r, y + h - 1, x + w - r, y + h, color);
        if (h > 2) {
            ctx.fill(x, y + r, x + 1, y + h - r, color);
            ctx.fill(x + w - 1, y + r, x + w, y + h - r, color);
        }
        for (int i = 0; i < r; i++) {
            int k = inset(r, i, h);
            ctx.fill(x + k, y + i, x + k + 1, y + i + 1, color);
            ctx.fill(x + w - k - 1, y + i, x + w - k, y + i + 1, color);
            int row = h - 1 - i;
            if (row > i) {
                ctx.fill(x + k, y + row, x + k + 1, y + row + 1, color);
                ctx.fill(x + w - k - 1, y + row, x + w - k, y + row + 1, color);
            }
        }
    }

    /** Soft drop shadow behind a rounded box. */
    public static void shadow(DrawContext ctx, int x, int y, int w, int h, int r) {
        roundedRect(ctx, x - 1, y + 1, w + 2, h + 2, r + 1, 0x24000000);
        roundedRect(ctx, x - 2, y + 2, w + 4, h + 3, r + 2, 0x14000000);
    }

    /** Thin top sheen line that follows the top rounded edge. */
    public static void sheen(DrawContext ctx, int x, int y, int w, int r, int color) {
        int k = r <= 0 ? 0 : inset(r, 0, 1);
        ctx.fill(x + k, y, x + w - k, y + 1, color);
    }

    // ---- composed surfaces --------------------------------------------------

    /** A launcher-style glass card: shadow, gradient, hairline border and sheen. */
    public static void card(DrawContext ctx, int x, int y, int w, int h, int r) {
        shadow(ctx, x, y, w, h, r);
        roundedGradient(ctx, x, y, w, h, r, GLASS_TOP, GLASS_BOT);
        roundedOutline(ctx, x, y, w, h, r, GLASS_EDGE);
        sheen(ctx, x, y, w, r, GLASS_SHINE);
    }

    /** HUD box: soft shadow, glass gradient, hairline and a small accent dot. */
    public static void hudPanel(DrawContext ctx, int x, int y, int w, int h) {
        int r = 4;
        roundedRect(ctx, x, y + 1, w, h, r, 0x33000000);
        roundedGradient(ctx, x, y, w, h, r, HUD_TOP, HUD_BOT);
        roundedOutline(ctx, x, y, w, h, r, 0x18FFECF4);
        sheen(ctx, x, y, w, r, 0x12FFFFFF);
        int dotY = y + h / 2 - 1;
        roundedRect(ctx, x + 4, dotY, 2, 2, 1, withAlpha(hudAccent, 0.95f));
    }

    /** A pill: fully rounded rectangle. */
    public static void pill(DrawContext ctx, int x, int y, int w, int h, int color) {
        roundedRect(ctx, x, y, w, h, Math.max(1, h / 2), color);
    }

    /** iOS-style switch. `on` is 0..1 so it can animate. */
    public static void toggle(DrawContext ctx, int x, int y, int w, int h, float on, int onColor) {
        int r = Math.max(1, h / 2);
        float t = Math.max(0, Math.min(1, on));
        roundedRect(ctx, x, y, w, h, r, lerpColor(0x2EFFFFFF, withAlpha(onColor, 0.95f), t));
        if (t > 0.55f) sheen(ctx, x, y, w, r, withAlpha(0x33FFFFFF, (t - 0.55f) / 0.45f));
        int knob = h - 4;
        int kx = x + 2 + Math.round(t * (w - knob - 4));
        roundedRect(ctx, kx, y + 2, knob, knob, knob / 2, lerpColor(0xFFB6ABB2, 0xFFFFFFFF, t));
    }

    /** Small keyboard chip, like the launcher's <kbd>. */
    public static int kbd(DrawContext ctx, String label, int x, int y, int color) {
        int w = width(label) + 8;
        pill(ctx, x, y, w, 12, 0x14FFFFFF);
        roundedOutline(ctx, x, y, w, 12, 6, 0x1EFFECF4);
        text(ctx, label, x + 4, y + (12 - line()) / 2, color, false);
        return w;
    }

    public static void hairline(DrawContext ctx, int x1, int x2, int y, int color) {
        ctx.fill(x1, y, x2, y + 1, color);
    }

    // ---- legacy helpers -----------------------------------------------------

    public static void panel(DrawContext ctx, int x, int y, int w, int h, int color) {
        roundedRect(ctx, x, y, w, h, 4, color);
    }

    public static void round(DrawContext ctx, int x, int y, int w, int h, int color) {
        roundedRect(ctx, x, y, w, h, 3, color);
    }

    public static void outline(DrawContext ctx, int x, int y, int w, int h, int color) {
        roundedOutline(ctx, x, y, w, h, 4, color);
    }

    // ---- colour maths -------------------------------------------------------

    public static int lerpColor(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return (int) (aa + (ba - aa) * t) << 24 | (int) (ar + (br - ar) * t) << 16
                | (int) (ag + (bg - ag) * t) << 8 | (int) (ab + (bb - ab) * t);
    }

    public static int withAlpha(int color, float alpha) {
        int a = (int) ((color >>> 24) * Math.max(0, Math.min(1, alpha)));
        return a << 24 | (color & 0xFFFFFF);
    }

    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }
}
