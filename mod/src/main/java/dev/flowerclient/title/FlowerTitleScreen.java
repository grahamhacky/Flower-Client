package dev.flowerclient.title;

import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.screen.FlowerMenuScreen;
import dev.flowerclient.screen.FlowerScreen;
import dev.flowerclient.ui.A;
import dev.flowerclient.ui.Art;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

/** The title screen: a garden of text-art flowers that sway, the Flower logo and a keyboard-friendly menu. */
public class FlowerTitleScreen extends FlowerScreen {
    /** Set to open the vanilla title screen once (the swap mixin respects it). */
    public static boolean bypassOnce;
    private static boolean told;

    private record Item(String label, String hint, Runnable run) {}
    private final Item[] items;
    private int sel;
    private float selY = -1;
    private int lastMx = -1, lastMy = -1;

    public FlowerTitleScreen() {
        super("Flower", null);
        items = new Item[]{
            new Item("Singleplayer", "", () -> open(() -> new SelectWorldScreen(this))),
            new Item("Multiplayer", "", () -> open(() -> new JoinMultiplayerScreen(this))),
            new Item("Flower menu", "Right Shift", () -> open(() -> new FlowerMenuScreen(this))),
            new Item("Wardrobe", "K", () -> open(() -> new CosmeticsScreen(this))),
            new Item("Options", "", () -> open(() -> new OptionsScreen(this, minecraft.options))),
            new Item("Quit", "", () -> minecraft.stop())
        };
    }

    private void open(Supplier<Screen> s) { minecraft.setScreen(s.get()); }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, long now) {
        if (!told) { told = true; LoggerFactory.getLogger("FlowerClient").info("[flower] title ready"); } // the launcher times the launch with this
        // the garden hangs from the bottom right; u = canvas units per design unit
        float u = 0.5f, R = W, B = H, a = in(0, 900), rise = (1 - a) * 14;
        for (int i = 0; i < 26; i++) { // drifting petals
            double t = now / 1000.0 * (4 + i % 5) + i * 97;
            int x = (int) (((i * 173.3 + Math.sin(now / 2600.0 + i) * 9) % W + W) % W), y = (int) (t % (H + 20)) - 10;
            A.t(g, "*.'`,~".substring(i % 6, i % 6 + 1), x, y, i % 3 == 0 ? 0x90FFFFFF : i % 3 == 1 ? 0xB0FFD43B : 0x50000000);
        }
        Art.grass(g, R, B, u);
        Art.flower(g, Art.Flower.CORNFLOWER, R - 575 * u, B - 240 * u + rise, u, 1.1f, now, a);
        Art.flower(g, Art.Flower.SUNFLOWER, R - 160 * u, B - 290 * u + rise, u, 2.3f, now, a);
        Art.flower(g, Art.Flower.TULIP, R - 655 * u, B - 135 * u + rise, u * .75f, .4f, now, a);
        Art.flower(g, Art.Flower.ROSE, R - 375 * u, B - 420 * u + rise, u, 0, now, a);
        Art.flower(g, Art.Flower.TULIP, R - 245 * u, B - 160 * u + rise, u, 1.9f, now, a);
        Art.flower(g, Art.Flower.POPPY, R - 480 * u, B - 145 * u + rise, u, 3f, now, a);
        Art.flower(g, Art.Flower.POPPY, R - 65 * u, B - 150 * u + rise, u * .95f, .8f, now, a);

        Art.logo(g, 21, Math.max(16, H / 2f - 141) - rise, u, a);

        int x = 32, y0 = Math.max(150, H / 2 - 21), rh = 23, w = 200;
        boolean moved = mx != lastMx || my != lastMy;
        lastMx = mx; lastMy = my;
        for (int i = 0; i < items.length; i++) {
            int y = y0 + i * rh;
            if (moved && over(mx, my, x, y, w, 20)) sel = i;
            hit(x, y, w, 20, items[i].run);
        }
        float to = y0 + sel * rh;
        selY = selY < 0 ? to : selY + (to - selY) * 0.45f;
        for (int i = 0; i < items.length; i++) A.px(g, x, y0 + i * rh, x + w, y0 + i * rh + 20, A.a(A.DEEP, a));
        A.px(g, x, Math.round(selY), x + w, Math.round(selY) + 20, A.a(A.GO, a));
        for (int i = 0; i < items.length; i++) {
            boolean on = i == sel;
            float k = in(120 + i * 45L, 350);
            A.big(g, items[i].label, x + 8, y0 + i * rh + 5, 1.15f, A.a(on ? A.OINK : A.WHITE, k));
            A.tr(g, items[i].hint, x + w - 8, y0 + i * rh + 6, A.a(on ? A.OINK : A.SOFT, k));
        }
        A.t(g, "Flower " + version() + ", Minecraft 1.21.11", x, H - 16, A.SOFT);
        A.tr(g, minecraft.getUser().getName(), W - 20, 13, A.WHITE);
        A.tr(g, "V for the vanilla menu", W - 20, 25, A.SOFT);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        switch (e.key()) {
            case 264, 258 -> { sel = (sel + 1) % items.length; return true; }
            case 265 -> { sel = Math.floorMod(sel - 1, items.length); return true; }
            case 257, 335, 32 -> { click(); items[sel].run.run(); return true; }
            case 86 -> { bypassOnce = true; minecraft.setScreen(new TitleScreen()); return true; }
            case 75 -> { items[3].run.run(); return true; }
            case 344 -> { items[2].run.run(); return true; }
            default -> { return super.keyPressed(e); }
        }
    }

    private static String version() {
        return FabricLoader.getInstance().getModContainer("flowerclient").map(c -> c.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse("");
    }
}
