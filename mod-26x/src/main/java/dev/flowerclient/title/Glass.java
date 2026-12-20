package dev.flowerclient.title;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Flower 2.0 glass for in-game menus. Minecraft can't bend the picture behind a panel the way the
 * launcher does, so in game the glass is a lit, translucent pane: a soft body, a bright rim where the
 * light catches the top edge, a darker lower edge and a shadow underneath.
 */
public final class Glass {
    private Glass() {}

    /** The animated menu scene, shared by every Flower screen so it doesn't restart between them. */
    public static final PixelBg SCENE = new PixelBg();

    /** Look settings the launcher writes into this instance's config/flowerclient.json. */
    public static String background = "aurora";
    public static float clarity = 0.28f; // 0 clear .. 1 frosted
    public static boolean animated = true;
    private static long loadedAt;

    public static void reload() {
        if (System.currentTimeMillis() - loadedAt < 2000) return;
        loadedAt = System.currentTimeMillis();
        try {
            Path p = FabricLoader.getInstance().getConfigDir().resolve("flowerclient.json");
            if (!Files.exists(p)) return;
            JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
            if (o.has("menuBackground")) background = o.get("menuBackground").getAsString();
            if (o.has("glass")) clarity = Math.max(0f, Math.min(1f, o.get("glass").getAsFloat()));
            if (o.has("animatedBackground")) animated = o.get("animatedBackground").getAsBoolean();
        } catch (Exception ignored) { /* keep the defaults */ }
    }

    public static int a(int argb, float mul) {
        int al = (int) (((argb >>> 24) & 255) * Math.max(0f, Math.min(1f, mul)));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    /** Filled rounded rectangle built from horizontal strips. */
    public static void round(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min((x1 - x0) / 2, (y1 - y0) / 2)));
        if (r == 0) { g.fill(x0, y0, x1, y1, color); return; }
        g.fill(x0, y0 + r, x1, y1 - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            g.fill(x0 + inset, y0 + i, x1 - inset, y0 + i + 1, color);
            g.fill(x0 + inset, y1 - i - 1, x1 - inset, y1 - i, color);
        }
    }

    /**
     * A glass pane. tint: 0 = neutral, 1 = the rose accent (primary buttons). hover adds light,
     * alpha fades the whole pane for entrance animations.
     */
    public static void pane(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int r, float hover, float tint, float alpha, boolean deep) {
        if (alpha <= 0.01f) return;
        // shadow
        round(g, x0 + 1, y0 + 3, x1 + 1, y1 + 5, r + 2, a(0x30000818, alpha));
        round(g, x0, y0 + 1, x1, y1 + 2, r + 1, a(0x28000818, alpha));
        // body: darker for content panels, lighter and more see-through when clear
        int bodyA = (int) (deep ? 70 + clarity * 90 : 30 + clarity * 70) + (int) (hover * 26);
        int body = tint > 0 ? mixArgb(0xFF0A1430, 0xFFFF6FA3, 0.55f + 0.25f * tint) : (deep ? 0xFF0A1430 : 0xFF2A3550);
        round(g, x0, y0, x1, y1, r, (Math.min(255, bodyA + (int) (tint * 120)) << 24) | (body & 0xFFFFFF));
        // a sheet of white over the top half, like light on the surface
        int h = y1 - y0;
        for (int i = 0; i < h / 2; i++) {
            float k = 1f - (float) i / (h / 2f);
            int inset = i < r ? (int) Math.round(r - Math.sqrt(Math.max(0, r * r - (r - i - 0.5) * (r - i - 0.5)))) : 0;
            g.fill(x0 + inset, y0 + i, x1 - inset, y0 + i + 1, a(0xFFFFFFFF, alpha * (0.05f + hover * 0.05f + tint * 0.08f) * k));
        }
        // rims: bright top, faint bottom, soft sides
        int rimTop = a(0xFFFFFFFF, alpha * (0.62f + hover * 0.3f));
        g.fill(x0 + r, y0, x1 - r, y0 + 1, rimTop);
        g.fill(x0 + r, y1 - 1, x1 - r, y1, a(0xFFFFFFFF, alpha * 0.22f));
        g.fill(x0, y0 + r, x0 + 1, y1 - r, a(0xFFFFFFFF, alpha * 0.26f));
        g.fill(x1 - 1, y0 + r, x1, y1 - r, a(0xFFFFFFFF, alpha * 0.14f));
        // corner catches
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            float ka = (float) (r - i) / r;
            g.fill(x0 + inset, y0 + i, x0 + inset + 1, y0 + i + 1, a(0xFFFFFFFF, alpha * 0.7f * ka));
            g.fill(x1 - inset - 1, y0 + i, x1 - inset, y0 + i + 1, a(0xFFFFFFFF, alpha * 0.45f * ka));
        }
    }

    public static int mixArgb(int c1, int c2, float t) {
        int r = (int) (((c1 >> 16) & 255) + (((c2 >> 16) & 255) - ((c1 >> 16) & 255)) * t);
        int gg = (int) (((c1 >> 8) & 255) + (((c2 >> 8) & 255) - ((c1 >> 8) & 255)) * t);
        int b = (int) ((c1 & 255) + ((c2 & 255) - (c1 & 255)) * t);
        return 0xFF000000 | (r << 16) | (gg << 8) | b;
    }
}
