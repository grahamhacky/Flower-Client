package dev.flowerclient.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.flowerclient.FlowerClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.Font;
import net.minecraft.client.font.FontFilterType;
import net.minecraft.client.font.FontLoader;
import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.font.TrueTypeFontLoader;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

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
 * Two rules keep this safe:
 *
 * <ul>
 *   <li>Nothing is loaded before the client has started. The splash overlay renders while the
 *       game is still bringing up its render pipeline, and drawing text there is not safe - the
 *       text layer resolves to a shader that does not exist yet and the game dies.</li>
 *   <li>Loading ends with a hidden probe run that draws a real glyph and flushes it, which is
 *       the exact operation that can fail. If that throws, every typeface is discarded and the
 *       vanilla font is used from then on.</li>
 * </ul>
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

    /** False until the client has started; gates all loading and all custom text. */
    private static boolean ready;
    private static boolean loading;
    private static int attempts;
    private static final int MAX_ATTEMPTS = 3;

    private Fonts() {}

    /** Called once the client has finished starting. Loading waits for a real frame (see below). */
    public static void init() {
        ready = true;
    }

    /**
     * Loads the typefaces from inside an actual render pass, which is the only place where the
     * probe draw has a bound framebuffer and program. Called from the screen and HUD render hooks.
     */
    public static void ensureInFrame() {
        if (ready && body == null && attempts < MAX_ATTEMPTS) ensure();
    }

    public static TextRenderer body() { return ready && body != null ? body : vanilla(); }
    public static TextRenderer strong() { return ready && strong != null ? strong : body(); }
    public static TextRenderer serif() { return ready && serif != null ? serif : body(); }
    public static TextRenderer wordmark() { return ready && wordmark != null ? wordmark : body(); }

    /** True once the bundled typefaces are in use. */
    public static boolean loaded() { return body != null; }

    /** True when the display face is available, so the serif wordmark can be drawn as text. */
    public static boolean hasWordmark() { return ready && wordmark != null; }

    /** Whether the typefaces are loaded, without trying to load them (splash-safe). */
    public static boolean isLoaded() { return body != null; }

    private static TextRenderer vanilla() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc == null ? null : mc.textRenderer;
    }

    private static void ensure() {
        if (!ready || body != null || loading || attempts >= MAX_ATTEMPTS) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getResourceManager() == null || mc.getTextureManager() == null) return;

        loading = true;
        attempts++;
        try {
            TextRenderer ui = build(mc, "ui", "inter.ttf", 9f, 2f);
            TextRenderer uiStrong = build(mc, "ui_strong", "inter-semibold.ttf", 9f, 2f);
            TextRenderer display = build(mc, "display", "instrument-serif.ttf", 24f, 2f);
            TextRenderer mark = build(mc, "wordmark", "instrument-serif-italic.ttf", 42f, 2f);
            // Draw and flush one transparent glyph run: if the text pipeline cannot render these
            // atlases, this is where it shows, while we can still fall back cleanly.
            probe(mc, ui);
            body = ui;
            strong = uiStrong;
            serif = display;
            wordmark = mark;
            FlowerClient.LOG.info("Flower typefaces loaded (Inter + Instrument Serif)");
        } catch (Throwable t) {
            body = strong = serif = wordmark = null;
            FlowerClient.LOG.warn("Flower typefaces unavailable (attempt {}/{}), keeping the vanilla font",
                    attempts, MAX_ATTEMPTS, t);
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

    /** Renders one fully transparent glyph run through the real draw path and flushes it. */
    private static void probe(MinecraftClient mc, TextRenderer tr) {
        VertexConsumerProvider.Immediate buffers = mc.getBufferBuilders().getEntityVertexConsumers();
        RenderSystem.disableDepthTest();
        try {
            tr.draw("Flower", 0f, 0f, 0x00FFFFFF, false, new Matrix4f(), buffers,
                    TextRenderer.TextLayerType.NORMAL, 0, 15728880, false);
            buffers.draw();
        } finally {
            RenderSystem.enableDepthTest();
        }
    }
}
