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

/** The title screen: a snowy village at night, the Flower logo and a glass menu that also works from the keyboard. */
public class FlowerTitleScreen extends FlowerScreen {
    /** Set to open the vanilla title screen once (the swap mixin respects it). */
    public static boolean bypassOnce;
    private static boolean told;

    private record Item(String label, String hint, Runnable run) {}
    private final Item[] items;
    private int sel;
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
        if (minecraft.getOverlay() != null) openedAt = now; // hold the entrance until Minecraft has finished loading
        float a = in(150, 700);
        Art.lights(g, W, now, a);
        int x = 38, rh = 24, w = 200, ph = items.length * rh + 14, lw = 232, lh = Math.round(lw * Art.LOGO_RATIO), y0 = Math.max(40 + lh + 26, (H - ph) / 2 + 36);
        float drop = A.spring((now - openedAt - 200) / 750f);
        Art.logo(g, 28, y0 - 26 - lh - (1 - drop) * 70 + (float) Math.sin(now / 1800.0) * .8f, lw, a);
        slide(g, -(x + w + 30), 0, 250);
        glass(g, x - 8, y0 - 11, x + w + 8, y0 - 10 + ph, true);
        boolean moved = mx != lastMx || my != lastMy;
        lastMx = mx; lastMy = my;
        for (int i = 0; i < items.length; i++) {
            int y = y0 + i * rh;
            if (moved && over(mx, my, x, y, w, 20)) sel = i;
            final int k = i;
            hit(x, y, w, 20, () -> { puff(x, y0 + k * rh, w, 24); items[k].run.run(); });
        }
        float selY = A.to("title-sel", y0 + sel * rh, 20);
        g.pose().pushMatrix(); g.pose().translate(0, selY); A.red(g, x, 0, w, 20, false, 1); g.pose().popMatrix();
        for (int i = 0; i < items.length; i++) {
            float on = A.to("title-" + i, i == sel ? 1 : 0, 16), k = in(420 + i * 55L, 380);
            A.big(g, items[i].label, x + 8 + on * 5 - (1 - k) * 26, y0 + i * rh + 5, 1.15f, A.a(A.WHITE, k));
            A.tr(g, items[i].hint, x + w - 8, y0 + i * rh + 6, A.a(A.mix(A.SOFT, A.WHITE, on), k));
        }
        still(g);
        A.t(g, "Playing as " + minecraft.getUser().getName() + ". Press V for the vanilla menu.", x - 8, H - 26, A.a(A.WHITE, in(900, 500)));
        A.t(g, "Flower " + version() + ", Minecraft 1.21.11", x - 8, H - 14, A.a(A.WHITE, in(900, 500)));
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
