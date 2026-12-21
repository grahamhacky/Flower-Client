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

/** The title screen: one big text-art rose that sways, the Flower logo and a keyboard-friendly menu. */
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
        float a = in(0, 900), rise = (1 - a) * 14;
        for (int i = 0; i < 12; i++) { // drifting petals
            double t = now / 1000.0 * (4 + i % 5) + i * 97;
            int x = (int) (W * .45 + (i * 73.3 + Math.sin(now / 2600.0 + i) * 9) % (W * .55)), y = (int) (t % (H + 20)) - 10;
            A.t(g, "*.'`,~".substring(i % 6, i % 6 + 1), x, y, 0x70FF7AA6);
        }
        float u = H / 520f; // the rose fills the right side and runs off the bottom
        Art.flower(g, Art.Flower.ROSE, W - 255 * u, H * .46f + rise, u * 1.35f, 0, now, a);

        Art.logo(g, 24, Math.max(18, H / 2f - 141) - rise, .44f, a);

        int x = 30, y0 = Math.max(150, H / 2 - 21), rh = 23, w = 200;
        boolean moved = mx != lastMx || my != lastMy;
        lastMx = mx; lastMy = my;
        for (int i = 0; i < items.length; i++) {
            int y = y0 + i * rh;
            if (moved && over(mx, my, x, y, w, 20)) sel = i;
            hit(x, y, w, 20, items[i].run);
        }
        float to = y0 + sel * rh;
        selY = selY < 0 ? to : selY + (to - selY) * 0.45f;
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
