package dev.nightshade.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nightshade.Nightshade;
import dev.nightshade.core.Client;
import dev.nightshade.core.Config;
import dev.nightshade.core.Module;
import dev.nightshade.core.Setting;
import dev.nightshade.modules.Friends;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The menu. Every module is a tile that fills with colour while it's on: click it to switch it. The sliders on a
 * tile (or a right click) bring its settings in from the side. Drawn on a canvas of at least 640x360, so it fits at every GUI scale.
 */
public final class ClickGui extends Screen {
    private static final int W = 580, H = 328, RAIL = 134, PAD = 16, GAP = 8, TW = (W - RAIL - PAD - 4 - GAP) / 2, TH = 44, HEAD = 58, SHEET = 244, CELL = 26;
    /** Remembered while the game runs. Null is "Active". */
    private static Module.Category tab = Module.Category.COMBAT;

    private record Hit(float x, float y, float w, float h, Click click) {}
    private interface Click { void at(int button, float mx, float my); }
    private final List<Hit> hits = new ArrayList<>();
    private final Map<Object, Float> anim = new HashMap<>();
    private final long opened = System.currentTimeMillis();
    private float f = 1, dt; private int cw = 640, ch = 360, mx, my; private long last;
    private String search = "", find = "";
    private float scroll, maxScroll, gridScroll, maxGrid;
    /** The module whose settings are out; it stays set while the sheet slides away. */
    private Module sheet; private boolean sheetOpen;
    private Module binding;
    private Setting.Num sliding; private int slideX, slideW;
    private boolean moving, released, reachable = true; private float grabX, grabY;
    private Setting.Blocks picker; private List<Map.Entry<String, Block>> order = List.of();
    private Object pressed;
    /** Where the last tile was clicked, for the ripple, and when these tiles first showed, for their entrance. */
    private Module rippled; private float rippleX, rippleY; private long rippleAt, tilesAt = System.currentTimeMillis() + 60; private Object tilesOf = tab;
    private String tip; private final Map<Block, ItemStack> icons = new HashMap<>();

    public ClickGui() { super(Component.literal("Nightshade")); }

    @Override protected void init() { f = Math.min(width / 640f, height / 360f); cw = Math.round(width / f); ch = Math.round(height / f); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { Config.save(); super.onClose(); }
    private static float ease(float t) { t = Math.max(0, Math.min(1, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }
    private float in() { return ease((System.currentTimeMillis() - opened) / 220f); }
    @Override public void renderBackground(GuiGraphics g, int a, int b, float d) { renderBlurredBackground(g); g.fill(0, 0, width, height, Ui.alpha(0x59000000, in())); }

    private float glide(Object key, float want, float speed) {
        float v = anim.getOrDefault(key, want); v += (want - v) * (1 - (float) Math.exp(-speed * dt));
        if (Math.abs(want - v) < .004f) v = want;
        anim.put(key, v); return v;
    }
    private int left() { return Math.round(Math.max(0, Math.min(cw - W, (cw - W) / 2f + Config.menuX))); }
    private int top() { return Math.round(Math.max(0, Math.min(ch - H, (ch - H) / 2f + Config.menuY))); }
    /** What's behind the open sheet doesn't react to the mouse. */
    private boolean over(float x, float y, float w, float h) { return reachable && !moving && mx >= x && mx < x + w && my >= y && my < y + h; }
    private void hit(float x, float y, float w, float h, Click c) { hits.add(new Hit(x, y, w, h, c)); }
    /** Only the part between two lines can be clicked. */
    private void hit(float x, float y, float w, float h, int from, int to, Click c) { float a = Math.max(y, from), b = Math.min(y + h, to); if (b > a) hit(x, a, w, b - a, c); }

    private static List<Module> in(Module.Category c) { List<Module> l = new ArrayList<>(); for (Module m : Client.ALL) if (c == null ? m.on() : m.category == c) l.add(m); return l; }
    private static String plain(String s) { return s.toLowerCase(Locale.ROOT).replace(" ", "").replace("-", ""); }
    private List<Module> shown() {
        if (search.isEmpty()) return in(tab);
        List<Module> l = new ArrayList<>(); for (Module m : Client.ALL) if (plain(m.name).contains(plain(search))) l.add(m);
        return l;
    }

    // ================================================================ drawing

    @Override public void render(GuiGraphics g, int rawX, int rawY, float delta) {
        super.render(g, rawX, rawY, delta);
        long now = System.nanoTime(); dt = Math.min(.1f, (now - last) / 1e9f); last = now;
        mx = (int) (rawX / f); my = (int) (rawY / f); hits.clear(); tip = null;
        int x = left(), y = top(); float k = in(), s = .96f + .04f * k;
        g.pose().pushMatrix(); g.pose().scale(f, f);
        g.pose().translate(x + W / 2f, y + H / 2f); g.pose().scale(s, s); g.pose().translate(-x - W / 2f, -y - H / 2f); // grows into place
        Ui.shadow(g, x, y + 6, W, H, 26, Ui.alpha(0xA0000000, k));
        Ui.glow(g, x, y, W, H, 20, .34f * k * Ui.breath());
        for (int i = 0; i < 2; i++) { float[] p = edge(i * .5f); Ui.halo(g, x + (int) p[0], y + (int) p[1], 84, 84, .95f * k); }
        Ui.round(g, x, y, W, H, 14, Ui.alpha(Ui.WINDOW, k)); Ui.outline(g, x, y, W, H, 14, Ui.alpha(Ui.ACCENT, .42f * k));
        for (int i = 0; i < 2; i++) light(g, x, y, edge(i * .5f), k);
        hit(x, y, W, H, (b, cx, cy) -> {}); // the window swallows clicks
        hit(x, y, W, HEAD - 6, (b, cx, cy) -> { if (b == 0) { moving = true; grabX = cx - x; grabY = cy - y; } });

        float out = glide("sheet", sheetOpen && picker == null ? 1 : 0, 16);
        reachable = !sheetOpen || picker != null;
        rail(g, x, y);
        if (picker != null) blocks(g, x + RAIL, y); else tiles(g, x + RAIL, y);
        reachable = true;
        if (sheet != null && out > 0 && picker == null) {
            Ui.round(g, x, y, W, H, 14, Ui.alpha(0x8C0C0C0F, out));
            if (sheetOpen) hit(x, y, W, H, (b, cx, cy) -> closeSheet());
            g.enableScissor(x, y, x + W, y + H);
            side(g, x + W - 8 - SHEET + Math.round((1 - out) * (SHEET + 12)), y + 8);
            g.disableScissor();
        }
        if (tip != null) {
            int w = Ui.ws(tip) + 14, tx = Math.min(mx + 8, cw - w - 2), ty = Math.max(2, my - 20);
            Ui.round(g, tx, ty, w, 16, 5, 0xFFF7F7F8); Ui.small(g, tip, tx + 7, ty + 4, 0xFF1A1A1E);
        }
        g.pose().popMatrix();
    }

    /** A place on the window's edge that goes all the way round every nine seconds. */
    private static float[] edge(float start) {
        float p = (System.currentTimeMillis() % 9000 / 9000f + start) % 1 * 2 * (W + H);
        return p < W ? new float[]{p, 0} : p < W + H ? new float[]{W, p - W} : p < 2 * W + H ? new float[]{2 * W + H - p, H} : new float[]{0, 2 * (W + H) - p};
    }
    /** Brightens the edge near that place, most in the middle. */
    private static void light(GuiGraphics g, int x, int y, float[] p, float k) {
        for (int r = 72; r >= 8; r -= 8) {
            g.enableScissor(x + (int) p[0] - r, y + (int) p[1] - r, x + (int) p[0] + r, y + (int) p[1] + r);
            Ui.outline(g, x, y, W, H, 14, Ui.alpha(0xFFFF9BD0, .2f * k)); g.disableScissor();
        }
    }
    /** A button: lights up under the mouse and gives a little when pressed. */
    private void button(GuiGraphics g, Object key, String s, int x, int y, int w, int h, float on, int col, Click c) {
        boolean o = over(x, y, w, h); float lift = glide(key + "-over", o ? 1 : 0, 16), in = glide(key + "-in", key.equals(pressed) ? 1 : 0, 30);
        g.pose().pushMatrix(); shrink(g, x, y, w, h, 1 - .04f * in);
        Ui.glow(g, x, y, w, h, 10, Math.max(.75f * on * Ui.breath(), .45f * lift));
        Ui.round(g, x, y, w, h, 9, Ui.TILE); Ui.round(g, x, y, w, h, 9, Ui.mix(Ui.mix(Ui.FIELD, Ui.OVER, lift), Ui.mix(Ui.ACCENT, Ui.ACCENT2, lift), on));
        Ui.outline(g, x, y, w, h, 9, Ui.mix(Ui.mix(Ui.LINE, Ui.ACCENT, lift), 0xFFFF9BD0, on));
        Ui.bold(g, s, x + (w - Ui.wb(s)) / 2, y + (h - 8) / 2, col); g.pose().popMatrix();
        hit(x, y, w, h, (b, cx, cy) -> { pressed = key; c.at(b, cx, cy); });
    }
    private static void shrink(GuiGraphics g, int x, int y, int w, int h, float k) { g.pose().translate(x + w / 2f, y + h / 2f); g.pose().scale(k, k); g.pose().translate(-x - w / 2f, -y - h / 2f); }

    private void rail(GuiGraphics g, int x, int y) {
        Ui.halo(g, x + PAD + 42, y + 27, 74, 26, .6f * Ui.breath());
        Ui.title(g, "Nightshade", x + PAD, y + 22, Ui.WHITE);
        int ry = y + HEAD, h = 30; Module.Category[] all = Module.Category.values();
        int at = !search.isEmpty() && picker == null ? -1 : picker != null ? Module.Category.VISUAL.ordinal() : tab == null ? all.length : tab.ordinal();
        if (at >= 0) {
            int ty = ry + Math.round(glide("tab", at * h + (at == all.length ? 8 : 0), 18));
            Ui.glow(g, x + 8, ty, RAIL - 20, h - 3, 9, .5f * Ui.breath()); Ui.round(g, x + 8, ty, RAIL - 20, h - 3, 9, Ui.LIT); Ui.outline(g, x + 8, ty, RAIL - 20, h - 3, 9, Ui.ACCENT);
        }
        for (int i = 0; i <= all.length; i++) {
            Module.Category c = i < all.length ? all[i] : null; int cy = ry + i * h + (c == null ? 8 : 0), on = 0;
            for (Module m : Client.ALL) if (m.on() && (c == null || m.category == c)) on++;
            boolean here = i == at, o = over(x + 8, cy, RAIL - 20, h - 3); int col = here || o ? Ui.WHITE : Ui.SOFT;
            Ui.icon(g, c == null ? "active" : c.title.toLowerCase(Locale.ROOT), x + 17, cy + 7, 13, here ? Ui.ACCENT2 : col);
            if (here) Ui.bold(g, c == null ? "Active" : c.title, x + 38, cy + 10, col); else Ui.text(g, c == null ? "Active" : c.title, x + 38, cy + 10, col);
            if (on > 0) Ui.small(g, String.valueOf(on), x + RAIL - 21 - Ui.ws(String.valueOf(on)), cy + 10, Ui.ACCENT2);
            hit(x + 8, cy, RAIL - 20, h, (b, cx, yy) -> { tab = c; search = ""; scroll = 0; picker = null; sheetOpen = false; });
        }
        boolean ok = Client.allowed();
        Ui.round(g, x + 18, y + H - 23, 6, 6, 3, ok ? Ui.ACCENT : Ui.SOFT); if (ok) Ui.halo(g, x + 21, y + H - 20, 13, 13, Ui.breath()); Ui.small(g, ok ? "Ready" : "Locked here", x + 30, y + H - 24, Ui.SOFT);
        if (over(x, y + H - 34, RAIL, 34)) tip = ok ? "This is your world" : "Works in worlds you host, never on other servers";
    }

    private void field(GuiGraphics g, String text, String hint, int x, int y, int w) {
        float k = glide(hint, text.isEmpty() && !over(x, y, w, 22) ? 0 : 1, 16);
        Ui.glow(g, x, y, w, 22, 8, .4f * k); Ui.round(g, x, y, w, 22, 11, Ui.TILE); Ui.outline(g, x, y, w, 22, 11, Ui.mix(Ui.LINE, Ui.ACCENT, k)); Ui.icon(g, "search", x + 8, y + 6, 10, Ui.SOFT);
        Ui.text(g, text.isEmpty() ? hint : text, x + 23, y + 7, text.isEmpty() ? Ui.SOFT : Ui.WHITE);
        if (!text.isEmpty() && System.currentTimeMillis() / 500 % 2 == 0) Ui.fill(g, x + 24 + Ui.w(text), y + 6, x + 25 + Ui.w(text), y + 16, Ui.ACCENT);
    }

    private void tiles(GuiGraphics g, int x, int y) {
        Ui.title(g, !search.isEmpty() ? "Results" : tab == null ? "Active" : tab.title, x + 4, y + 22, Ui.WHITE);
        field(g, search, "Search", x + W - RAIL - PAD - 150, y + 15, 150);
        List<Module> l = shown(); int from = y + HEAD - 2, to = y + H - 10;
        if (search.isEmpty() && tab == Module.Category.TROLL) from = who(g, x + 4, y + HEAD - 6) + 6;
        int h = to - from;
        if (l.isEmpty()) { Ui.text(g, search.isEmpty() ? "Nothing is on yet." : "Nothing by that name.", x + 4, from + 8, Ui.SOFT); maxScroll = 0; return; }
        maxScroll = Math.max(0, (l.size() + 1) / 2 * (TH + GAP) - GAP + 2 - h); scroll = Math.max(0, Math.min(maxScroll, scroll));
        int off = Math.round(glide("scroll", scroll, 20));
        Object of = search.isEmpty() ? tab : "search"; if (of != tilesOf) { tilesOf = of; tilesAt = System.currentTimeMillis(); }
        long now = System.currentTimeMillis();
        g.enableScissor(x - 8, from - 8, x + W - RAIL, to + 8);
        for (int i = 0; i < l.size(); i++) {
            Module m = l.get(i); int tx = x + 4 + i % 2 * (TW + GAP), ty = from + 2 + i / 2 * (TH + GAP) - off;
            if (ty + TH < from || ty > to) continue;
            boolean seen = my >= from && my < to, gear = seen && over(tx + TW - 32, ty, 32, TH), o = seen && !gear && over(tx, ty, TW, TH);
            float a = ease((now - tilesAt - i * 32) / 300f); // one after another
            if (a <= 0) continue;
            float k = glide(m, m.on() ? 1 : 0, 12), lift = glide(m.id, o || gear ? 1 : 0, 16), in = glide(m.name, m == pressed ? 1 : 0, 30);
            g.pose().pushMatrix(); g.pose().translate(0, (1 - a) * 14); shrink(g, tx, ty, TW, TH, 1 - .035f * in);
            Ui.glow(g, tx, ty, TW, TH, 9, a * Math.max(.8f * k * Ui.breath(), .32f * lift));
            Ui.round(g, tx, ty, TW, TH, 11, Ui.alpha(Ui.mix(Ui.mix(Ui.TILE, 0xFF1A131B, lift), Ui.mix(Ui.LIT, 0xFF3D0924, lift), k), a));
            long age = now - rippleAt;
            if (m == rippled && age < 520) {
                float t = age / 520f; int rad = Math.round(ease(t) * TW * .9f);
                for (int[] c : new int[][]{{4, 1, TW - 4, TH - 1}, {1, 5, 4, TH - 5}, {TW - 4, 5, TW - 1, TH - 5}}) { // three strips, so it stays inside the round corners
                    g.enableScissor(tx + c[0], ty + c[1], tx + c[2], ty + c[3]); Ui.halo(g, Math.round(tx + rippleX), Math.round(ty + rippleY), rad, rad, .9f * (1 - t)); g.disableScissor();
                }
            }
            Ui.outline(g, tx, ty, TW, TH, 11, Ui.alpha(Ui.mix(Ui.mix(Ui.LINE, 0xA0FF1F8F, lift), Ui.ACCENT, k), a));
            int main = Ui.alpha(Ui.WHITE, a), sub = Ui.alpha(Ui.mix(Ui.SOFT, 0xFFE5A9C7, k), a);
            Ui.halo(g, tx + 21, ty + 22, 21, 21, .85f * k * a);
            Ui.icon(g, m.id, tx + 13, ty + 14, 16, Ui.alpha(Ui.mix(0xFFD8CBD4, 0xFFFF86C2, k), a));
            Ui.bold(g, m.name, tx + 40, ty + 12, main); Ui.small(g, m.desc, tx + 40, ty + 25, sub);
            if (m.key > 0) { String n = keyName(m.key); int kx = tx + 46 + Ui.wb(m.name); Ui.round(g, kx, ty + 10, Ui.ws(n) + 8, 12, 4, Ui.alpha(0x24FFFFFF, a)); Ui.small(g, n, kx + 4, ty + 12, sub); }
            if (gear) Ui.round(g, tx + TW - 30, ty + 11, 22, 22, 7, Ui.OVER);
            Ui.icon(g, "settings", tx + TW - 25, ty + 16, 12, gear ? main : sub);
            g.pose().popMatrix();
            hit(tx, ty, TW, TH, from, to, (b, cx, cy) -> { if (b == 2) { open(m); binding = m; } else if (b == 1 || cx >= tx + TW - 32) open(m); else if (b == 0) { pressed = m; rippled = m; rippleX = cx - tx; rippleY = cy - ty; rippleAt = System.currentTimeMillis(); flip(m); } });
        }
        g.disableScissor();
        bar(g, x + W - RAIL - 7, from, h, off, maxScroll);
    }
    /** Who the pranks go to. Returns where it ends. */
    private int who(GuiGraphics g, int x, int y) {
        List<Friends.Friend> l = Friends.here;
        var server = minecraft.getSingleplayerServer();
        if (server != null && !server.isPublished()) { int end = chip(g, "Open to friends", x, y, true, () -> Friends.open(minecraft)); Ui.small(g, "Lets friends join this world, on port " + Friends.PORT + ".", end + 4, y + 6, Ui.SOFT); return y + 19; }
        if (l.isEmpty()) { Ui.small(g, server == null ? "Open a world of your own to use these." : "Open on port " + server.getPort() + ". Friends show up here when they join.", x, y + 6, Ui.SOFT); return y + 19; }
        int at = chip(g, "Everyone", x, y, Friends.everyone, () -> { Friends.everyone = !Friends.everyone; Friends.PICKED.clear(); });
        for (Friends.Friend f : l) {
            if (at + Ui.w(f.name()) + 20 > x + W - RAIL - PAD) { at = x; y += 23; }
            at = chip(g, f.name(), at, y, !Friends.everyone && Friends.picked(f.id()), () -> Friends.pick(f.id()));
        }
        boolean any = false; for (Module m : in(Module.Category.TROLL)) any |= m.on();
        if (any) { int w = Ui.w("Stop all") + 20; if (at + w > x + W - RAIL - PAD) { at = x; y += 23; } chip(g, "Stop all", at, y, false, () -> { for (Module m : in(Module.Category.TROLL)) m.set(false); }); }
        return y + 19;
    }
    private void bar(GuiGraphics g, int x, int y, int h, float off, float max) { if (max <= 0) return; int t = Math.max(18, Math.round(h * h / (h + max))); Ui.round(g, x, y + Math.round((h - t) * off / max), 3, t, 1, Ui.ACCENT); }
    private static void flip(Module m) { m.set(!m.on()); Config.save(); }
    private void open(Module m) { sheet = m; sheetOpen = true; }
    private void closeSheet() { sheetOpen = false; binding = null; Config.save(); }

    /** For the offline check that every module's settings fit. */
    int sideEnd;
    public static int endForTest() { return net.minecraft.client.Minecraft.getInstance().screen instanceof ClickGui c ? c.sideEnd : -1; }
    private void side(GuiGraphics g, int x0, int y0) {
        int h0 = H - 16; Module m = sheet; int x = x0 + PAD, w = SHEET - PAD * 2, r = x + w, y = y0 + 16;
        Ui.glow(g, x0, y0, SHEET, h0, 18, .45f * Ui.breath()); Ui.round(g, x0, y0, SHEET, h0, 11, Ui.SHEET); Ui.outline(g, x0, y0, SHEET, h0, 11, Ui.alpha(Ui.ACCENT, .7f));
        if (sheetOpen) hit(x0, y0, SHEET, h0, (b, cx, cy) -> {});
        Ui.title(g, m.name, x, y + 4, Ui.WHITE);
        boolean xo = over(r - 14, y - 4, 22, 22); if (xo) Ui.round(g, r - 14, y - 4, 22, 22, 11, Ui.OVER);
        Ui.icon(g, "close", r - 9, y + 1, 12, xo ? Ui.WHITE : Ui.SOFT); hit(r - 14, y - 4, 22, 22, (b, cx, cy) -> closeSheet());
        y += 24; Ui.small(g, m.desc, x, y, Ui.SOFT);
        if (!m.settings.isEmpty()) { String e = "Reset"; int ew = Ui.ws(e), ex = r - ew; Ui.small(g, e, ex, y, over(ex - 5, y - 4, ew + 10, 16) ? Ui.WHITE : Ui.SOFT); hit(ex - 5, y - 4, ew + 10, 16, (b, cx, cy) -> { for (Setting s : m.settings) s.reset(); Config.save(); }); }
        y += 17;

        // on or off, and the key: the two things every module has
        float on = glide(m, m.on() ? 1 : 0, 18); String kn = binding == m ? "Press a key" : m.key > 0 ? keyName(m.key) : "Set key"; int kw = Ui.wb(kn) + 20, bw = w - kw - 6;
        button(g, "power", m.once() ? "Do it" : m.on() ? "On" : "Turn on", x, y, bw, 26, on, Ui.WHITE, (b, cx, cy) -> { if (b == 0) flip(m); });
        boolean ko = over(r - kw, y, kw, 26);
        button(g, "key", kn, r - kw, y, kw, 26, 0, binding == m ? Ui.ACCENT2 : Ui.WHITE, (b, cx, cy) -> binding = m);
        if (ko) tip = binding == m ? "Escape for no key" : m.held() ? "Hold this key to use it" : "Press this key to switch it";
        y += 37;

        int bools = 0, col = 0; for (Setting s : m.settings) if (s instanceof Setting.Bool) bools++;
        int half = (w - 14) / 2;
        for (Setting s : m.settings) {
            if (!(s instanceof Setting.Bool) && col == 1) { y += 18; col = 0; }
            if (s instanceof Setting.Num n) {
                Ui.text(g, n.name, x, y, Ui.WHITE); Ui.text(g, n.text(), r - Ui.w(n.text()), y, Ui.SOFT);
                boolean o = over(x - 4, y - 3, w + 8, 25) || sliding == n; int at = x + 5 + Math.round((w - 10) * glide(n, (float) ((n.get() - n.min) / (n.max - n.min)), 40)), big = Math.round(glide(n.name + m.id, o ? 6 : 5, 24));
                Ui.round(g, x, y + 15, w, 4, 2, Ui.TRACK); Ui.glow(g, x, y + 15, at - x, 4, 5, .55f); Ui.round(g, x, y + 15, at - x, 4, 2, Ui.ACCENT); Ui.halo(g, at, y + 17, o ? 17 : 14, o ? 17 : 14, 1); Ui.round(g, at - big, y + 17 - big, big * 2, big * 2, big, Ui.WHITE);
                hit(x - 4, y - 3, w + 8, 25, (b, cx, cy) -> { if (b == 1) n.reset(); else if (b == 0) { sliding = n; slideX = x + 5; slideW = w - 10; slide(cx); } });
                y += 26;
            } else if (s instanceof Setting.Bool b) {
                boolean two = bools > 4; int bw2 = two ? half : w, bx = x + (two ? col * (half + 14) : 0); // long lists go in two columns
                Ui.text(g, b.name, bx, y + 3, Ui.WHITE); Ui.toggle(g, bx + bw2 - 24, y, glide(b, b.get() ? 1 : 0, 18));
                hit(bx, y - 1, bw2, 18, (n, cx, cy) -> { if (n == 0) b.set(!b.get()); });
                if (!two || col == 1) y += 18; col = two ? 1 - col : 0;
            } else if (s instanceof Setting.Mode d) {
                Ui.text(g, d.name, x, y, Ui.WHITE); y += 13;
                int per = d.options.length > 3 ? 2 : d.options.length, rows = (d.options.length + per - 1) / per, ow = (w - 4) / per;
                Ui.round(g, x, y, w, rows * 20 + 4, 8, Ui.FIELD);
                for (int i = 0; i < d.options.length; i++) {
                    int ox = x + 2 + i % per * ow, oy = y + 2 + i / per * 20, k = i; String o = d.options[i]; boolean sel = d.is(o);
                    if (sel) { int sx = x + 2 + Math.round(glide(d, i % per, 20) * ow); Ui.glow(g, sx, oy, ow, 20, 6, .6f); Ui.round(g, sx, oy, ow, 20, 6, Ui.ACCENT); } // slides across to the new choice
                    if (sel) Ui.bold(g, o, ox + (ow - Ui.wb(o)) / 2, oy + 6, Ui.WHITE); else Ui.text(g, o, ox + (ow - Ui.w(o)) / 2, oy + 6, over(ox, oy, ow, 20) ? Ui.WHITE : Ui.SOFT);
                    hit(ox, oy, ow, 20, (b, cx, cy) -> d.pick(k));
                }
                y += rows * 20 + 11;
            } else if (s instanceof Setting.Blocks bs) {
                Ui.text(g, bs.name, x, y, Ui.WHITE); String c = String.valueOf(bs.get().size()); Ui.text(g, c, r - Ui.w(c), y, Ui.SOFT); y += 15;
                int i = 0, per = 10, step = w / per, most = per * 4, n = bs.get().size();
                for (Block b : bs.get()) {
                    if (i == most - 1 && n > most) { Ui.small(g, "+" + (n - most + 1), x + i % per * step, y + i / per * step + 4, Ui.SOFT); break; }
                    g.renderItem(icon(b), x + i % per * step, y + i / per * step); i++;
                }
                if (n == 0) Ui.small(g, "None picked, so everything is hidden.", x, y + 4, Ui.SOFT);
                y += Math.max(1, (Math.min(most, n) + per - 1) / per) * step + 4;
                button(g, "blocks", "Choose blocks", x, y, w, 24, 1, Ui.WHITE, (b, cx, cy) -> pick(bs)); y += 34;
            }
        }
        if (col == 1) y += 18;
        sideEnd = y - y0;
    }

    // ================================================================ the block picker

    private ItemStack icon(Block b) { return icons.computeIfAbsent(b, k -> new ItemStack(k.asItem())); }
    private void pick(Setting.Blocks s) {
        picker = s; find = ""; gridScroll = 0; List<Map.Entry<String, Block>> yes = new ArrayList<>(), no = new ArrayList<>();
        for (Map.Entry<String, Block> e : Setting.Blocks.all().entrySet()) if (!icon(e.getValue()).isEmpty()) (s.get().contains(e.getValue()) ? yes : no).add(e);
        yes.addAll(no); order = yes; // yours come first, and stay put while you click around
    }
    private void blocks(GuiGraphics g, int x, int y) {
        int w = W - RAIL, r = x + w - PAD; Setting.Blocks s = picker;
        boolean bo = over(x, y + 13, 24, 24); Ui.round(g, x, y + 13, 24, 24, 12, bo ? Ui.OVER : Ui.FIELD); Ui.icon(g, "back", x + 6, y + 19, 12, Ui.WHITE); hit(x, y + 13, 24, 24, (b, cx, cy) -> close());
        Ui.title(g, "Choose blocks", x + 33, y + 22, Ui.WHITE);
        field(g, find, "Search blocks", r - 150, y + 15, 150);
        int bx = x + 4, by = y + 47;
        bx = chip(g, "Ores", bx, by, s.has(Setting.Blocks.ORES), () -> s.group(Setting.Blocks.ORES));
        bx = chip(g, "Rare ores", bx, by, s.has(Setting.Blocks.RARE), () -> s.group(Setting.Blocks.RARE));
        bx = chip(g, "Chests and spawners", bx, by, s.has(Setting.Blocks.LOOT), () -> s.group(Setting.Blocks.LOOT));
        chip(g, "Clear", bx, by, false, s::clear);
        String c = s.get().size() + " picked"; Ui.small(g, c, r - Ui.ws(c), by + 6, Ui.SOFT);

        List<Map.Entry<String, Block>> l = new ArrayList<>(); String q = find.replace(' ', '_');
        for (Map.Entry<String, Block> e : order) if (q.isEmpty() || e.getKey().contains(q)) l.add(e);
        int from = y + 74, to = y + H - 10, per = (w - PAD - 4) / CELL, h = to - from;
        maxGrid = Math.max(0, (l.size() + per - 1) / per * CELL - h); gridScroll = Math.max(0, Math.min(maxGrid, gridScroll));
        int off = Math.round(glide("grid", gridScroll, 20));
        if (l.isEmpty()) Ui.text(g, "No block by that name.", x + 4, from + 6, Ui.SOFT);
        g.enableScissor(x, from, x + w, to);
        for (int i = off / CELL * per; i < l.size(); i++) {
            int gx = x + 4 + i % per * CELL, gy = from + i / per * CELL - off;
            if (gy > to) break;
            Block b = l.get(i).getValue(); boolean on = s.get().contains(b), o = my >= from && my < to && over(gx, gy, CELL, CELL);
            if (on) Ui.round(g, gx, gy, CELL - 2, CELL - 2, 7, o ? Ui.ACCENT2 : Ui.ACCENT); else if (o) Ui.round(g, gx, gy, CELL - 2, CELL - 2, 7, Ui.OVER);
            g.renderItem(icon(b), gx + 4, gy + 4);
            if (o) tip = icon(b).getHoverName().getString();
            hit(gx, gy, CELL, CELL, from, to, (n, cx, cy) -> { if (n == 0) s.toggle(b); });
        }
        g.disableScissor();
        bar(g, x + w - 7, from, h, off, maxGrid);
    }
    private int chip(GuiGraphics g, String s, int x, int y, boolean on, Runnable r) {
        int w = Ui.w(s) + 20; boolean o = over(x, y, w, 19);
        if (on) Ui.glow(g, x, y, w, 19, 7, .6f * Ui.breath()); Ui.round(g, x, y, w, 19, 9, on ? o ? Ui.ACCENT2 : Ui.ACCENT : o ? Ui.OVER : Ui.FIELD); Ui.text(g, s, x + 10, y + 5, on ? Ui.ON_ACCENT : Ui.WHITE);
        hit(x, y, w, 19, (b, cx, cy) -> r.run()); return x + w + 5;
    }
    private void close() { picker = null; Config.save(); }

    // ================================================================ input

    private static String keyName(int key) { String s = InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString(); return s.length() > 12 ? s.substring(0, 12) : s; }
    private void slide(float at) { sliding.set(sliding.min + (sliding.max - sliding.min) * (at - slideX) / slideW); }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        float x = (float) (e.x() / f), y = (float) (e.y() / f); binding = null;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x < h.x || x >= h.x + h.w || y < h.y || y >= h.y + h.h) continue;
            h.click.at(e.button(), x, y);
            if (i > 1 && sliding == null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
            return true;
        }
        return super.mouseClicked(e, twice);
    }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        float x = (float) (e.x() / f), y = (float) (e.y() / f);
        if (sliding != null) { slide(x); return true; }
        if (moving) { float a = (cw - W) / 2f, b = (ch - H) / 2f; Config.menuX = Math.max(-a, Math.min(a, x - grabX - a)); Config.menuY = Math.max(-b, Math.min(b, y - grabY - b)); return true; }
        return super.mouseDragged(e, dx, dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) {
        pressed = null;
        if (sliding != null || moving) { sliding = null; moving = false; Config.save(); return true; }
        return super.mouseReleased(e);
    }
    @Override public boolean mouseScrolled(double rx, double ry, double sx, double sy) {
        if (picker != null) gridScroll = Math.max(0, Math.min(maxGrid, gridScroll - (float) sy * CELL * 2));
        else if (!sheetOpen) scroll = Math.max(0, Math.min(maxScroll, scroll - (float) sy * (TH + GAP)));
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (binding != null) { binding.key = k == 256 || k == 261 || k == 259 ? 0 : k; binding = null; Config.save(); return true; }
        if (Nightshade.menu.matches(e)) { if (released) onClose(); return true; } // holding it down repeats, which mustn't close the menu
        String s = picker != null ? find : search;
        if (k == 256) { // one step back at a time
            if (picker != null) { if (find.isEmpty()) close(); else type(""); return true; }
            if (sheetOpen) { closeSheet(); return true; }
            if (!search.isEmpty()) { type(""); return true; }
        }
        if (sheetOpen && picker == null) return super.keyPressed(e);
        if (k == 257 && picker == null && !search.isEmpty()) { List<Module> l = shown(); if (!l.isEmpty()) flip(l.get(0)); return true; }
        if (k == 259) { if (!s.isEmpty()) type(s.substring(0, s.length() - 1)); return true; }
        if (s.length() < 18 && (k >= 65 && k <= 90 || k == 32 && !s.isEmpty())) { type(s + (k == 32 ? " " : String.valueOf((char) (k + 32)))); return true; }
        return super.keyPressed(e);
    }
    private void type(String s) { if (picker != null) { find = s; gridScroll = 0; } else { search = s; scroll = 0; } }
    @Override public boolean keyReleased(KeyEvent e) { if (Nightshade.menu.matches(e)) released = true; return super.keyReleased(e); }

    /** For the CI game test. */
    public static void selectForTest(String id) { if (net.minecraft.client.Minecraft.getInstance().screen instanceof ClickGui c) { Module m = Client.get(id); tab = m.category; c.open(m); } }
    public static void tabForTest(Module.Category t) { tab = t; if (net.minecraft.client.Minecraft.getInstance().screen instanceof ClickGui c) c.sheetOpen = false; }
    public static void pickerForTest() { if (net.minecraft.client.Minecraft.getInstance().screen instanceof ClickGui c && c.sheet.settings.get(0) instanceof Setting.Blocks b) c.pick(b); }
}
