package dev.flowerclient.title;

import com.mojang.blaze3d.platform.NativeImage;
import dev.flowerclient.Places;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.screen.FlowerMenuScreen;
import dev.flowerclient.screen.FlowerScreen;
import dev.flowerclient.ui.A;
import dev.flowerclient.ui.Art;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.level.storage.LevelSummary;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Supplier;

/**
 * The title screen: you, standing in the snowy village, above a glass dock. The big red card goes straight back to the
 * last world or server you played, and everything else is one tile each. Works from the keyboard too.
 */
public class FlowerTitleScreen extends FlowerScreen {
    /** Set to open the vanilla title screen once (the swap mixin respects it). */
    public static boolean bypassOnce;
    private static boolean told;

    /** Where Continue goes. */
    private record Last(String name, String kind, long at, String icon, Runnable go) {}
    private record Item(String icon, String label, String hint, Runnable run) {}

    private Last last;
    private FaviconTexture picture;
    private int worlds = -1, servers;
    private int visit; // answers that arrive after this screen was left are ignored
    private Hero hero;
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
            last = new Last(d.name, "Server", p.at(), "server", () -> ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(d.ip), d, false, null));
            if (d.getIconBytes() != null) try { show(NativeImage.read(d.getIconBytes()), "last-server"); } catch (Exception e) { /* the plain icon stays */ }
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
        last = new Last(w.getLevelName(), "World", w.getLastPlayed(), "world", () -> minecraft.createWorldOpenFlows().openWorld(id, () -> minecraft.setScreen(new FlowerTitleScreen())));
        forget();
        Path icon = w.getIcon();
        if (icon != null && Files.isRegularFile(icon)) try (var in = Files.newInputStream(icon)) { show(NativeImage.read(in), "last-world"); } catch (Exception e) { /* the plain icon stays */ }
    }

    private void show(NativeImage img, String key) {
        forget();
        if (img.getWidth() != 64 || img.getHeight() != 64) { img.close(); return; }
        picture = FaviconTexture.forServer(minecraft.getTextureManager(), "flower-" + key);
        picture.upload(img);
    }
    private void forget() { if (picture != null) { picture.close(); picture = null; } }
    @Override public void removed() { visit++; forget(); super.removed(); }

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
            new Item("play", "Continue", "", this::play),
            new Item("world", "Singleplayer", count(worlds, "world"), () -> open(() -> new SelectWorldScreen(this))),
            new Item("people", "Multiplayer", count(servers, "server"), () -> open(() -> new JoinMultiplayerScreen(this))),
            new Item("features", "Flower menu", "Right Shift", () -> open(() -> new FlowerMenuScreen(this))),
            new Item("wardrobe", "Wardrobe", "K", () -> open(() -> new CosmeticsScreen(this))),
            new Item("options", "Options", "", () -> open(() -> new OptionsScreen(this, minecraft.options))),
            new Item("quit", "Quit", "", () -> minecraft.stop())
        };
    }

    // ================================================================ drawing

    private static void grow(GuiGraphics g, float cx, float cy, float k) { g.pose().pushMatrix(); g.pose().translate(cx, cy); g.pose().scale(k, k); g.pose().translate(-cx, -cy); }
    private static String fit(String s, int w) { if (A.wb(s) <= w) return s; while (s.length() > 1 && A.wb(s + "...") > w) s = s.substring(0, s.length() - 1); return s.trim() + "..."; }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, long now) {
        if (!told) { told = true; LoggerFactory.getLogger("FlowerClient").info("[flower] title ready"); } // the launcher times the launch with this
        if (minecraft.getOverlay() != null) openedAt = now; // hold the entrance until Minecraft has finished loading
        long since = now - openedAt;
        float a = in(150, 700);
        Art.lights(g, W, now, a);

        // logo and countdown, in the empty sky on the left
        int S = left(), D = H - 108, lw = 252, ly = Math.max(44, Math.round(H * .135f));
        float drop = A.spring((since - 200) / 750f);
        Art.logo(g, S + 6, ly - (1 - drop) * 90 + (float) Math.sin(now / 1800.0) * .8f, lw, a);
        String days = countdown();
        if (days != null) A.b(g, days, S + 12, ly + Math.round(lw * Art.LOGO_RATIO) + 9, A.a(A.GOLD, in(1100, 600)));

        // the dock
        Item[] items = items();
        int[][] r = new int[7][];
        int x = S + 12, y = D + 13, h = 62, tw = 79;
        r[0] = new int[]{x, y, 214, h};
        for (int i = 1; i < 5; i++) r[i] = new int[]{x + 222 + (i - 1) * (tw + 7), y, tw, h};
        r[5] = new int[]{S + WIDE - 40, y, 28, 28}; r[6] = new int[]{S + WIDE - 40, y + 34, 28, 28};
        boolean moved = mx != lastMx || my != lastMy;
        lastMx = mx; lastMy = my;
        slide(g, 0, 130, 100);
        glass(g, S, D, S + WIDE, D + 88, true);
        String tip = null;
        for (int i = 0; i < 7; i++) {
            int[] b = r[i];
            boolean o = over(mx, my, b[0], b[1], b[2], b[3]);
            if (moved && o) sel = i;
            if (o && i > 4) tip = items[i].label;
            final int k = i;
            hit(b[0], b[1], b[2], b[3], () -> { puff(b[0], D, b[2], 20); items[k].run.run(); });
            float on = A.to("dock-" + i, i == sel ? 1 : 0, 16), in = A.spring((since - 320 - i * 60L) / 420f);
            if (in <= .01f) continue;
            grow(g, b[0] + b[2] / 2f, b[1] + b[3] / 2f, (.7f + .3f * in) * (1 + on * (i > 4 ? .06f : .018f)));
            if (i == 0) card(g, b, on, now);
            else {
                A.shade(g, b[0], b[1] + 2, b[0] + b[2], b[1] + b[3] + 2, 8, A.a(0x70020518, on));
                A.px(g, b[0], b[1], b[0] + b[2], b[1] + b[3], A.mix(0x22FFFFFF, 0x4CFFFFFF, on));
                A.edge(g, b[0], b[1], b[0] + b[2], b[1] + b[3], A.mix(0x40FFFFFF, 0xC0FFFFFF, on));
                int c = A.mix(A.SOFT, A.WHITE, on), cx = b[0] + b[2] / 2;
                if (i > 4) A.icon(g, items[i].icon, b[0] + 7, b[1] + 7, 14, c);
                else {
                    A.icon(g, items[i].icon, cx - 10, b[1] + 8 - on * 1.5f, 20, A.mix(A.WHITE, A.GOLD, on));
                    A.b(g, items[i].label, cx - A.wb(items[i].label) / 2, b[1] + 34, A.WHITE);
                    A.t(g, items[i].hint, cx - A.w(items[i].hint) / 2, b[1] + 47, A.SOFT);
                }
            }
            still(g);
        }
        still(g);

        // you, on the snow along the top of the dock
        if (hero == null) hero = new Hero(minecraft);
        float cx = W * .572f, foot = D - 3.5f, tall = Math.min(116, H * .322f);
        if (hero.draw(g, cx, foot, tall, f, mx, my, now, since)) puff(cx - 16, foot, 32, 34);
        boolean me = over(mx, my, Math.round(cx - tall * .24f), Math.round(foot - tall), Math.round(tall * .48f), Math.round(tall - 4));
        hit(Math.round(cx - tall * .24f), Math.round(foot - tall), Math.round(tall * .48f), Math.round(tall - 6), () -> { hero.hop(System.currentTimeMillis()); puff(cx - 14, foot, 28, 12); });
        String who = minecraft.getUser().getName();
        float tag = in(1900, 500), hv = A.to("hero-tag", me ? 1 : 0, 14);
        int nw = A.wb(who) + 16, nx = Math.round(cx - nw / 2f), ny = Math.round(foot - tall - 17 - hv * 3);
        if (tag > .02f) { A.px(g, nx, ny, nx + nw, ny + 16, A.a(0xB00E173C, tag)); A.edge(g, nx, ny, nx + nw, ny + 16, A.a(A.mix(0x60FFFFFF, 0xE0FFD27A, hv), tag)); A.b(g, who, nx + 8, ny + 4, A.a(A.WHITE, tag)); }

        if (tip != null) { int w = A.wb(tip) + 12, tx = S + WIDE - 26 - w / 2, ty = D - 22; A.px(g, tx, ty, tx + w, ty + 16, 0xE0E0283F); A.b(g, tip, tx + 6, ty + 4, A.WHITE); }
        float low = in(900, 500);
        A.t(g, "Flower " + version() + " for Minecraft 1.21.11", S + 4, H - 14, A.a(A.WHITE, low));
        A.tr(g, "Press V for Minecraft's own menu", S + WIDE - 4, H - 14, A.a(A.WHITE, low));
    }

    /** The red card: back to where you were. */
    private void card(GuiGraphics g, int[] b, float on, long now) {
        int x = b[0], y = b[1], w = b[2], h = b[3];
        A.shade(g, x, y + 3, x + w, y + h + 3, 10, A.a(0x90E0283F, .35f + on * .5f));
        A.px(g, x, y, x + w, y + h, A.mix(A.GO, 0xFFF0465A, on)); g.fillGradient(x + 3, y + 1, x + w - 3, y + h - 8, 0x2CFFFFFF, 0x00FFFFFF); A.edge(g, x, y, x + w, y + h, A.mix(0x90FFFFFF, 0xFFFFFFFF, on));
        int s = 46, px = x + 8, py = y + 8;
        A.px(g, px - 1, py - 1, px + s + 1, py + s + 1, 0x60300008);
        if (picture != null) g.blit(RenderPipelines.GUI_TEXTURED, picture.textureLocation(), px + 1, py + 1, 0f, 0f, s - 2, s - 2, 64, 64, 64, 64, 0xFFFFFFFF);
        else A.icon(g, last == null ? "play" : last.icon, px + 11, py + 11, 24, A.WHITE);
        int tx = px + s + 11, tw = x + w - tx - 26;
        if (last == null) { A.big(g, "Play", tx, y + 15, 1.9f, A.WHITE); A.t(g, "Pick or make a world", tx, y + 39, 0xFFFFDDE1); }
        else {
            A.t(g, "Continue", tx, y + 11, 0xFFFFDDE1);
            A.big(g, fit(last.name, Math.round(tw / 1.35f)), tx, y + 23, 1.35f, A.WHITE);
            A.t(g, last.kind + ", " + ago(last.at), tx, y + 41, 0xFFFFDDE1);
        }
        float n = on * (1 + (float) Math.sin(now / 260.0)) * 1.4f; // a nudge while it's the one you'd press
        if (last != null) A.icon(g, "play", x + w - 24 + n, y + h / 2f - 8, 16, A.WHITE);
    }

    private static String countdown() {
        LocalDate t = LocalDate.now(), c = LocalDate.of(t.getYear(), 12, 25);
        long d = ChronoUnit.DAYS.between(t, c);
        return d == 0 ? "Merry Christmas" : d == 1 ? "Christmas is tomorrow" : d > 1 && d < 40 ? d + " days until Christmas" : null;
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
    public void nothingPlayedForTest() { last = null; worlds = 0; servers = 0; forget(); hero.hop(System.currentTimeMillis()); }
}
