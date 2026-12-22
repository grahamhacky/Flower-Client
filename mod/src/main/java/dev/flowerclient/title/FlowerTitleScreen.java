package dev.flowerclient.title;

import dev.flowerclient.Places;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.screen.FlowerMenuScreen;
import dev.flowerclient.screen.FlowerScreen;
import dev.flowerclient.ui.A;
import dev.flowerclient.ui.Bloom;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.level.storage.LevelSummary;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.Supplier;

/**
 * The title screen: the flower that opened while Minecraft loaded, and a plain list. The big pink block goes straight
 * back to the last world or server you played. Works from the keyboard too.
 */
public class FlowerTitleScreen extends FlowerScreen {
    /** Set to open the vanilla title screen once (the swap mixin respects it). */
    public static boolean bypassOnce;
    private static boolean told;

    /** Where Continue goes. */
    private record Last(String name, String kind, long at, Runnable go) {}
    private record Item(String label, String hint, Runnable run) {}

    private Last last;
    private int worlds = -1, servers;
    private int visit; // answers that arrive after this screen was left are ignored
    private boolean drawn;
    private int sel, lastMx = -1, lastMy = -1;

    public FlowerTitleScreen() { super("Flower", null); }

    private void open(Supplier<Screen> s) { minecraft.setScreen(s.get()); }
    @Override public boolean shouldCloseOnEsc() { return false; }

    // ================================================================ what you played last

    @Override
    public void added() {
        super.added();
        int me = ++visit;
        last = null;
        ServerList list = new ServerList(minecraft);
        list.load();
        servers = list.size();
        Places.Last p = Places.lastServer(ip -> list.get(ip) != null);
        if (p != null) {
            ServerData saved = list.get(p.ip()), d = saved != null ? saved : new ServerData(p.ip(), p.ip(), ServerData.Type.OTHER);
            last = new Last(d.name, "Server", p.at(), () -> ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(d.ip), d, false, null));
        }
        try {
            var source = minecraft.getLevelSource();
            source.loadLevelSummaries(source.findLevelCandidates()).thenAcceptAsync(all -> { if (me == visit) worlds(all); }, minecraft);
        } catch (Exception e) { worlds = 0; }
    }

    private void worlds(List<LevelSummary> all) {
        worlds = all.size();
        LevelSummary w = null;
        for (LevelSummary s : all) if (s.primaryActionActive() && !s.isLocked() && (w == null || s.getLastPlayed() > w.getLastPlayed())) w = s;
        if (w == null || last != null && last.at > w.getLastPlayed()) return;
        String id = w.getLevelId();
        last = new Last(w.getLevelName(), "World", w.getLastPlayed(), () -> minecraft.createWorldOpenFlows().openWorld(id, () -> minecraft.setScreen(new FlowerTitleScreen())));
    }

    @Override public void removed() { visit++; super.removed(); }

    private static String ago(long at) {
        long m = Math.max(0, System.currentTimeMillis() - at) / 60000;
        if (m < 2) return "just now";
        if (m < 60) return m + " minutes ago";
        if (m < 120) return "an hour ago";
        if (m < 60 * 24) return m / 60 + " hours ago";
        long d = m / 1440;
        return d == 1 ? "yesterday" : d < 60 ? d + " days ago" : d / 30 + " months ago";
    }
    private static String count(int n, String one) { return n < 0 ? "" : n == 0 ? "None yet" : n == 1 ? "1 " + one : n + " " + one + "s"; }

    private void play() { if (last != null) last.go.run(); else open(() -> new SelectWorldScreen(this)); }

    private Item[] items() {
        return new Item[]{
            new Item("Continue", "", this::play),
            new Item("Singleplayer", count(worlds, "world"), () -> open(() -> new SelectWorldScreen(this))),
            new Item("Multiplayer", count(servers, "server"), () -> open(() -> new JoinMultiplayerScreen(this))),
            new Item("Flower menu", "Right Shift", () -> open(() -> new FlowerMenuScreen(this))),
            new Item("Wardrobe", "K", () -> open(() -> new CosmeticsScreen(this))),
            new Item("Options", "", () -> open(() -> new OptionsScreen(this, minecraft.options))),
            new Item("Quit", "", () -> minecraft.stop())
        };
    }

    // ================================================================ drawing

    private static String fit(String s, int w) { if (A.wb(s) <= w) return s; while (s.length() > 1 && A.wb(s + "...") > w) s = s.substring(0, s.length() - 1); return s.trim() + "..."; }

    @Override protected void flower(GuiGraphics g) { Bloom.grow(1); Bloom.front(g, true, 1); }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, long now) {
        if (!told) { told = true; LoggerFactory.getLogger("FlowerClient").info("[flower] title ready"); } // the launcher times the launch with this
        if (!drawn) { drawn = true; openedAt = now; } // it is made long before Minecraft has finished loading
        Item[] items = items();
        int X = 22, y = Math.max(Math.round(H * Bloom.wordEnds()) + 20, H - 232), bw = 214;
        boolean moved = mx != lastMx || my != lastMy;
        lastMx = mx; lastMy = my;
        for (int i = 0; i < 7; i++) {
            int h = i == 0 ? 58 : 18, w = i == 0 ? bw : 250;
            boolean o = over(mx, my, X, y, w, h);
            if (moved && o) sel = i;
            final int k = i, top = y;
            hit(X, y, w, h, () -> { sel = k; puff(X, top, w, 30); items[k].run.run(); });
            float in = in(150 + i * 45L, 380), on = A.to("title-" + i, i == sel ? 1 : 0, 20);
            if (in > .01f) {
                g.pose().pushMatrix(); g.pose().translate((in - 1) * 18, 0);
                if (i == 0) {
                    A.px(g, X, y, X + w + Math.round(on * 10), y + h, A.a(A.mix(A.GO, A.GO2, on), in));
                    A.big(g, last == null ? "Play" : "Continue", X + 12, y + 9, 2.7f, A.a(A.ON, in));
                    A.b(g, fit(last == null ? "Pick or make a world" : last.name + ", " + ago(last.at), w - 24), X + 13, y + 41, A.a(A.ON, in));
                } else {
                    A.px(g, X, y, X + w, y + h, A.a(A.GO, on * in));
                    A.b(g, items[i].label, X + 6 + Math.round(on * 4), y + 5, A.a(A.mix(A.WHITE, A.ON, on), in));
                    A.t(g, items[i].hint, X + 112, y + 5, A.a(A.mix(A.SOFT, A.ON, on), in));
                }
                g.pose().popMatrix();
            }
            y += h + (i == 0 ? 10 : 0);
        }
        float low = in(700, 500);
        A.t(g, "Flower " + version() + " for Minecraft 1.21.11. Press V for the normal menu.", X + 6, H - 17, A.a(A.SOFT, low));
    }

    // ================================================================ input

    @Override
    public boolean keyPressed(KeyEvent e) {
        switch (e.key()) {
            case 262, 264, 258 -> { sel = (sel + 1) % 7; return true; }
            case 263, 265 -> { sel = Math.floorMod(sel - 1, 7); return true; }
            case 257, 335, 32 -> { click(); items()[sel].run.run(); return true; }
            case 86 -> { bypassOnce = true; minecraft.setScreen(new TitleScreen()); return true; }
            case 75 -> { items()[4].run.run(); return true; }
            case 344 -> { items()[3].run.run(); return true; }
            default -> { return super.keyPressed(e); }
        }
    }

    private static String version() {
        return FabricLoader.getInstance().getModContainer("flowerclient").map(c -> c.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse("");
    }

    /** For the CI game test. */
    public String lastForTest() { return last == null ? "" : last.kind + ":" + last.name; }
    public void nothingPlayedForTest() { last = null; worlds = 0; servers = 0; }
}
