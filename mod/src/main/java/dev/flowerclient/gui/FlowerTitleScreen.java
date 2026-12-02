package dev.flowerclient.gui;

import dev.flowerclient.FlowerClient;
import dev.flowerclient.render.FlowerArt;
import dev.flowerclient.render.FlowerTextures;
import dev.flowerclient.render.Fonts;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.util.Identifier;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** Flower's take on the main menu: panorama under a soft dark wash, serif wordmark, glass buttons and the bloom. */
public class FlowerTitleScreen extends Screen {
    private static final int BH = 22;
    private static final int GAP = 6;

    private static long firstShown = -1L;
    private long opened;
    private int menuX, menuTop, menuW;

    public FlowerTitleScreen() { super(Text.translatable("narrator.screen.title")); }

    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        opened = Util.getMeasuringTimeMs();
        if (firstShown < 0) firstShown = opened;

        menuW = Math.min(196, width - 48);
        menuX = Math.max(28, width / 12);
        menuTop = height / 2 - 44;

        addDrawableChild(new FlowerButton(menuX, menuTop, menuW, BH, Text.translatable("menu.singleplayer"),
                b -> client.setScreen(new SelectWorldScreen(this)), FlowerButton.Style.PRIMARY));
        addDrawableChild(new FlowerButton(menuX, menuTop + (BH + GAP), menuW, BH, Text.translatable("menu.multiplayer"),
                b -> client.setScreen(new MultiplayerScreen(this))));
        addDrawableChild(new FlowerButton(menuX, menuTop + (BH + GAP) * 2, menuW, BH, Text.translatable("menu.options"),
                b -> client.setScreen(new OptionsScreen(this, client.options))));
        addDrawableChild(new FlowerButton(menuX, menuTop + (BH + GAP) * 3, menuW, BH, Text.literal("Flower Menu"),
                b -> client.setScreen(new FlowerScreen(this))));

        int half = (menuW - GAP) / 2;
        int rowY = menuTop + (BH + GAP) * 4;
        addDrawableChild(new FlowerButton(menuX, rowY, half, BH, Text.literal("Language"),
                b -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())), FlowerButton.Style.CENTER));
        addDrawableChild(new FlowerButton(menuX + half + GAP, rowY, menuW - half - GAP, BH, Text.literal("Accessibility"),
                b -> client.setScreen(new AccessibilityOptionsScreen(this, client.options)), FlowerButton.Style.CENTER));
        addDrawableChild(new FlowerButton(menuX, menuTop + (BH + GAP) * 5, menuW, BH, Text.translatable("menu.quit"),
                b -> client.scheduleStop()));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Identifier bg = FlowerTextures.menuBackground();
        if (bg != null && FlowerTextures.MENU_BG_W > 0) {
            float scale = Math.max((float) width / FlowerTextures.MENU_BG_W, (float) height / FlowerTextures.MENU_BG_H);
            int dw = Math.round(FlowerTextures.MENU_BG_W * scale), dh = Math.round(FlowerTextures.MENU_BG_H * scale);
            ctx.drawTexture(bg, (width - dw) / 2, (height - dh) / 2, 0, 0, dw, dh, dw, dh);
        } else {
            renderPanoramaBackground(ctx, delta);
        }
        // dark wash, heavier on the left where the menu sits
        int strips = 48;
        for (int i = 0; i < strips; i++) {
            float k = i / (float) (strips - 1);
            int a = Math.round(238 - 118 * k);
            int x1 = width * i / strips, x2 = width * (i + 1) / strips;
            ctx.fill(x1, 0, x2, height, a << 24 | 0x0B090C);
        }
        ctx.fillGradient(0, height - 64, width, height, 0x000B090C, 0xD00B090C);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        float fade = Math.min(1f, (now - opened) / 620f);
        for (var child : children()) if (child instanceof FlowerButton fb) fb.setAlpha(fade);

        super.render(ctx, mouseX, mouseY, delta);

        // the bloom keeps growing from the first time the menu appeared, then idles
        float t = (now - firstShown) / 1000f;
        float r = Math.min(width, height) * 0.2f;
        FlowerArt.draw(ctx, width * 0.7f, height * 0.42f, r, r > 50 ? 2 : 1, t, Math.min(1f, t / 4.5f), fade);

        // Lockup: serif wordmark with a small-caps "client" sitting on its baseline. Only use the
        // typeface when it actually loaded - otherwise fall back to the designed bitmap wordmark,
        // because 9px pixel glyphs stretched to display size do not read as a logo.
        int wx = menuX - 4;
        int wy = menuTop - 84;
        if (Fonts.hasWordmark()) {
            TextRenderer wm = Fonts.wordmark();
            float scale = 0.92f;
            int wmHeight = Math.round(wm.fontHeight * scale);
            Theme.textScaled(ctx, wm, "Flower", wx, wy, Theme.withAlpha(Theme.INK, fade), scale);
            int capX = wx + Math.round(Theme.widthWordmark("Flower") * scale) + 9;
            int capY = wy + wmHeight - Math.round(Theme.line() * 0.78f) - 4;
            Theme.caption(ctx, "client", capX, capY, Theme.withAlpha(Theme.PETAL, fade));
        } else {
            FlowerTextures.wordmarkLeft(ctx, menuX, wy + 20, 148, fade);
        }

        String chips = SharedConstants.getGameVersion().getName() + "  ·  Fabric  ·  PvP";
        Theme.caption(ctx, chips, menuX, menuTop - 18, Theme.withAlpha(Theme.INK_2, fade));

        String left = FlowerClient.NAME + " " + FlowerClient.VERSION;
        Theme.caption(ctx, left, 8, height - 14, Theme.withAlpha(Theme.MUTED, fade));
        String right = "Copyright Mojang AB. Do not distribute!";
        Theme.caption(ctx, right, width - Theme.captionWidth(right) - 8, height - 14, Theme.withAlpha(Theme.MUTED, fade));
    }
}
