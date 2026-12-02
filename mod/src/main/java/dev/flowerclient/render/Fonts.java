package dev.flowerclient.render;

import dev.flowerclient.FlowerClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.Font;
import net.minecraft.client.font.FontFilterType;
import net.minecraft.client.font.FontLoader;
import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.font.TrueTypeFontLoader;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Set;

/**
 * Real typefaces for Flower's interface.
 *
 * Minecraft renders its own font from a pixel atlas, which is what makes modded UIs read as
 * "8-bit". Flower instead loads the launcher/website typefaces (Inter for UI text, Instrument
 * Serif for display text) through the game's own TrueType pipeline and hands them out as
 * ordinary {@link TextRenderer}s, so every draw call stays native: atlas building, shadow
 * rendering, clipping and GUI scale all behave exactly like vanilla text.
 *
 * If anything here fails (a broken resource pack, an unexpected game version) every accessor
 * falls back to the vanilla font, so the interface keeps working - just in the old typeface.
 */
public final class Fonts {
    /** UI text: 9px Inter. */
    private static TextRenderer body;
    /** Labels and headings: 9px Inter SemiBold. */
    private static TextRenderer strong;
    /** Menu headings: 24px Instrument Serif. */
    private static TextRenderer serif;
    /** The wordmark: 42px Instrument Serif Italic. */
    private static TextRenderer wordmark;

    private static boolean loading;
    private static int attempts;

    private Fonts() {}

    /** Called once the client has finished starting so the first menu doesn't hitch. */
    public static void init() { ensure(); }

    public static TextRenderer body() { ensure(); return body != null ? body : vanilla(); }
    public static TextRenderer strong() { ensure(); return strong != null ? strong : body(); }
    public static TextRenderer serif() { ensure(); return serif != null ? serif : body(); }
    public static TextRenderer wordmark() { ensure(); return wordmark != null ? wordmark : body(); }

    /** True once the bundled typefaces are in use. */
    public static boolean loaded() { ensure(); return body != null; }

    /** Whether the typefaces are already loaded, without trying to load them (splash-safe). */
    public static boolean isLoaded() { return body != null; }

    private static TextRenderer vanilla() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc == null ? null : mc.textRenderer;
    }

    private static void ensure() {
        if (body != null || loading) return;
        if (attempts >= 4) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getResourceManager() == null || mc.getTextureManager() == null) return;

        loading = true;
        attempts++;
        try {
            body = build(mc, "ui", "inter.ttf", 9f, 2f);
            strong = build(mc, "ui_strong", "inter-semibold.ttf", 9f, 2f);
            serif = build(mc, "display", "instrument-serif.ttf", 24f, 2f);
            wordmark = build(mc, "wordmark", "instrument-serif-italic.ttf", 42f, 2f);
            FlowerClient.LOG.info("Flower typefaces loaded (Inter + Instrument Serif)");
        } catch (Throwable t) {
            body = strong = serif = wordmark = null;
            FlowerClient.LOG.warn("Could not load the Flower typefaces, falling back to the vanilla font", t);
        } finally {
            loading = false;
        }
    }

    private static TextRenderer build(MinecraftClient mc, String storageId, String file, float size, float oversample) throws Exception {
        TrueTypeFontLoader loader = new TrueTypeFontLoader(
                Identifier.of(FlowerClient.MOD_ID, file), size, oversample, TrueTypeFontLoader.Shift.NONE, "");
        FontLoader.Loadable loadable = loader.build().left()
                .orElseThrow(() -> new IllegalStateException("font " + file + " is not loadable"));
        Font font = loadable.load(mc.getResourceManager());

        FontStorage storage = new FontStorage(mc.getTextureManager(), Identifier.of(FlowerClient.MOD_ID, storageId));
        storage.setFonts(List.of(new Font.FontFilterPair(font, FontFilterType.FilterMap.NO_FILTER)), Set.of());
        return new TextRenderer(id -> storage, false);
    }
}
