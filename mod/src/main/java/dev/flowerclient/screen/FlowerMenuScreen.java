package dev.flowerclient.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.hud.Module;
import dev.flowerclient.hud.Modules;
import dev.flowerclient.hud.Opt;
import dev.flowerclient.ui.A;
import dev.flowerclient.ui.Art;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The Flower menu (Right Shift). Every feature is a tile that shows what it looks like in game: click it to
 * turn it on or off, or press Edit to change its color and size. Three styles set everything in one click.
 */
public class FlowerMenuScreen extends FlowerScreen {
    private static final String[] TABS = {"Features", "Move things", "Wardrobe", "Setups", "Keys"};
    private static final String[] STYLES = {"PvP", "Survival", "Clean"}, ABOUT = {"Combos, reach, totems", "Coordinates and biome", "Just FPS and zoom"};
    private static final String[] GROUPS = {"Everything", "Fighting", "Handy info", "World", "Extras"};
    private static final int SIDE = 112, CW = 480, COLS = 3, ROWS = 3, TW = 155, TH = 74, GAP = 7;
    private static int tab, group;

    private Module edit;           // the feature whose settings are open, null = the tiles
    private boolean more;          // its less common settings are showing
    private int sel = -1, scroll, rowScroll; // sel = tile picked with the keyboard
    private String query = "", naming = null, note = "";
    private long noteAt;
    private Module binding;
    private Consumer<Float> dragging;
    private int dragX, dragW, lastX;
    private long shownAt = openedAt + 120; // when the tiles or settings on show came up, for their entrance
    private int lastChipX, lastChipW;

    /** One line in the settings panel. */
    private record Row(String label, Runnable act, Draw draw) {}
    private interface Draw { void at(GuiGraphics g, int right, int y, boolean over); }

    public FlowerMenuScreen(Screen parent) {
        super("Flower", parent);
        if (tab == 1 || tab == 2) tab = 0;
        Modules.sawMenu();
    }

    private List<Module> list() {
        List<Module> out = new ArrayList<>();
        String q = query.toLowerCase(Locale.ROOT);
        for (Module m : Modules.ALL) {
            if (!q.isEmpty()) { if ((m.name + " " + m.description).toLowerCase(Locale.ROOT).contains(q)) out.add(m); }
            else if (group == 0 || m.group == Module.Group.values()[group - 1]) out.add(m);
        }
        return out;
    }

    private void show() { shownAt = System.currentTimeMillis(); }
    /** How far the nth thing has come in, 0 to 1. */
    private float entered(int n) { return A.spring((System.currentTimeMillis() - shownAt - n * 28L) / 340f); }
    private static void around(GuiGraphics g, float cx, float cy, float k) { g.pose().pushMatrix(); g.pose().translate(cx, cy); g.pose().scale(k, k); g.pose().translate(-cx, -cy); }

    private void say(String s) { note = s; noteAt = System.currentTimeMillis(); }

    // ================================================================ drawing

    @Override
    protected void draw(GuiGraphics g, int mx, int my, long now) {
        int S = (W - SIDE - CW - 24) / 2, L = S + SIDE + 14, T = Math.max(18, (H - 326) / 2), y = T, bottom = T + 318;
        slide(g, -S - SIDE - 20, 0, 0);
        glass(g, S, T - 9, S + SIDE, bottom + 17, true);
        Art.logo(g, S + 9, T + 2, SIDE - 18, 1f);
        g.pose().pushMatrix(); g.pose().translate(0, A.to("tab-y", T + 38 + tab * 23, 18)); A.px(g, S + 6, 0, S + SIDE - 6, 21, A.LIFT); g.pose().popMatrix();
        for (int i = 0; i < TABS.length; i++) {
            int ty = T + 38 + i * 23;
            final int k = i;
            boolean o = over(mx, my, S + 6, ty, SIDE - 12, 21);
            float h = A.to("tab-" + i, i == tab || o ? 1 : 0, 16);
            A.b(g, TABS[i], S + 15 + Math.round(h * 2), ty + 7, A.mix(A.SOFT, A.WHITE, h));
            hit(S + 6, ty, SIDE - 12, 21, () -> go(k));
        }
        Art.poinsettia(g, S + SIDE / 2f, T + 222, 76);
        A.go(g, "Done", S + 8, bottom - 14, SIDE - 16, 23, over(mx, my, S + 8, bottom - 14, SIDE - 16, 23));
        hit(S + 8, bottom - 14, SIDE - 16, 23, this::onClose);
        still(g);
        slide(g, 0, H, 60);
        glass(g, L - 10, T - 9, L + CW + 10, bottom + 17, true);
        String foot = "";
        if (tab == 3) setups(g, L, y + 16, bottom, mx, my);
        else if (tab == 4) keys(g, L, y, bottom, mx, my);
        else if (edit != null) settings(g, L, y, bottom, mx, my, now);
        else foot = tiles(g, L, y, mx, my, now);
        if (now - noteAt < 2600) A.b(g, note, L + 1, bottom + 5, A.GOLD); else A.t(g, foot, L + 1, bottom + 5, A.WHITE);
        still(g);
    }

    private void go(int k) {
        if (k == 1) { minecraft.setScreen(new HudEditorScreen(this)); return; }
        if (k == 2) { minecraft.setScreen(new CosmeticsScreen(this)); return; }
        tab = k; binding = null; naming = null; edit = null; scroll = 0; show();
    }

    /** The styles, the filter and the grid. Returns the line of help for whatever the mouse is on. */
    private String tiles(GuiGraphics g, int L, int y, int mx, int my, long now) {
        String help = "Click something to turn it on or off.";
        for (int i = 0; i < 3; i++) {
            int x = L + i * (TW + GAP), w = TW;
            boolean on = Modules.isStyle(STYLES[i]), o = over(mx, my, x, y, w, 34);
            float h = A.to("style-" + i, o ? 1 : 0, 16), k = A.to("style-on-" + i, on ? 1 : 0, 12);
            around(g, x + w / 2f, y + 17, (.8f + .2f * entered(i)) * (1 + h * .015f));
            if (k > .02f) A.ring(g, x, y, x + w, y + 34, A.a(A.GOLD, k));
            A.px(g, x, y, x + w, y + 34, A.mix(A.mix(A.DEEP, A.HOVER, h), A.LIFT, k));
            A.big(g, STYLES[i], x + 9, y + 6, 1.3f, A.WHITE);
            A.t(g, ABOUT[i], x + 9, y + 21, A.SOFT);
            still(g);
            final String s = STYLES[i];
            hit(x, y, w, 34, () -> { puff(x, y, w, 26); Modules.style(s); say(s + " style is on"); });
        }
        int cy = y + 42, x = L;
        int chipX = L, chipW = 0;
        if (query.isEmpty()) { float a = A.to("chip-x", lastChipX, 20), b = A.to("chip-w", lastChipW, 20); if (lastChipW > 0) { A.px(g, Math.round(a), cy, Math.round(a + b), cy + 15, A.LIFT); } }
        for (int i = 0; i < GROUPS.length; i++) {
            int w = A.w(GROUPS[i]) + 14;
            boolean on = i == group && query.isEmpty();
            if (on) { chipX = x; chipW = w; }
            A.t(g, GROUPS[i], x + 7, cy + 4, on || over(mx, my, x, cy, w, 15) ? A.WHITE : A.SOFT);
            final int k = i;
            hit(x, cy, w, 15, () -> { if (group != k || !query.isEmpty()) show(); group = k; query = ""; scroll = 0; sel = -1; });
            x += w + 2;
        }
        if (chipW > 0) { lastChipX = chipX; lastChipW = chipW; }
        A.px(g, L + CW - 130, cy, L + CW - 1, cy + 15, A.DEEPER);
        A.t(g, query.isEmpty() ? "Type to search" : query + (now / 500 % 2 == 0 ? "_" : ""), L + CW - 123, cy + 4, query.isEmpty() ? A.SOFT : A.WHITE);

        List<Module> ms = list();
        int gy = cy + 21, rows = (ms.size() + COLS - 1) / COLS;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows - ROWS)));
        int step = TH + GAP, full = ROWS * step - GAP;
        float at = A.to("menu-scroll", scroll * step, 15), from = at / step;
        boolean inside = over(mx, my, L, gy, CW, full);
        g.enableScissor(L - 3, gy - 3, L + CW + 2, gy + full + 3);
        for (int i = Math.max(0, (int) from * COLS); i < Math.min(ms.size(), ((int) Math.ceil(from) + ROWS) * COLS); i++) {
            Module m = ms.get(i);
            int tx = L + (i % COLS) * (TW + GAP), ty = gy + Math.round(i / COLS * step - at), sx = tx + TW - 29, ex = sx - 27;
            boolean o = inside && over(mx, my, tx, ty, TW, TH), eo = o && over(mx, my, ex, ty + 53, 24, 17);
            if (o) help = eo ? "Change its color, size and more." : m.description;
            float in = entered(3 + i - scroll * COLS), h = A.to("tile-" + m.id, o ? 1 : 0, 16), k = A.to("on-" + m.id, m.enabled ? 1 : 0, 14);
            if (in <= 0.01f) continue;
            around(g, tx + TW / 2f, ty + TH / 2f, (.72f + .28f * in) * (1 + h * .018f));
            if (i == sel) A.ring(g, tx, ty, tx + TW, ty + TH, A.WHITE);
            A.px(g, tx, ty, tx + TW, ty + TH, A.mix(A.mix(A.DEEP, A.HOVER, h), A.LIFT, k));
            if (h > .02f) g.fill(tx + 2, ty, tx + TW - 2, ty + 1, A.a(0x90FFFFFF, h));
            g.fill(tx + 2, ty + 2, tx + TW - 2, ty + 48, A.DEEPER);
            preview(g, m, tx + TW / 2, ty + 25, 40, TW - 12, now);
            if (k < .98f) g.fill(tx + 2, ty + 2, tx + TW - 2, ty + 48, A.a(0x80141E48, 1 - k)); // off = dimmed
            float n = Math.min(1f, (ex - tx - 9f) / A.wb(m.name));
            A.big(g, m.name, tx + 7, ty + 57 + (1 - n) * 4, n, A.mix(A.SOFT, A.WHITE, k));
            A.t(g, "Edit", ex + 3, ty + 57, eo ? A.WHITE : A.SOFT);
            A.sw(g, sx, ty + 55, k, A.TRACK);
            still(g);
            int cut = Math.max(ty, gy), end = Math.min(ty + TH, gy + full);
            if (end - cut < 8) continue;
            hit(tx, cut, TW, end - cut, () -> { sel = -1; if (!m.enabled) puff(tx, ty, TW, 14); toggle(m); });
            if (ty + 53 >= gy && ty + 70 <= gy + full) hit(ex, ty + 53, 24, 17, () -> open(m));
        }
        g.disableScissor();
        if (ms.isEmpty()) A.b(g, "Nothing called that. Try another word.", L + 1, gy + 8, A.WHITE);
        if (rows > ROWS) { int th = full * ROWS / rows; g.fill(L + CW + 3, gy, L + CW + 6, gy + full, A.DEEP); g.pose().pushMatrix(); g.pose().translate(0, gy + (full - th) * from / (rows - ROWS)); g.fill(L + CW + 3, 0, L + CW + 6, th, A.WHITE); g.pose().popMatrix(); }
        return help;
    }

    private void open(Module m) { edit = m; more = false; rowScroll = 0; show(); }

    private void settings(GuiGraphics g, int L, int y, int bottom, int mx, int my, long now) {
        Module m = edit;
        A.button(g, "Back", L, y, 52, 18, over(mx, my, L, y, 52, 18), A.DEEP);
        hit(L, y, 52, 18, () -> { edit = null; binding = null; show(); });
        A.big(g, m.name, L + 62, y + 1, 1.7f, A.WHITE);
        int top = y + 28, mid = L + 200;
        around(g, (L + mid) / 2f, (top + bottom) / 2f, .86f + .14f * entered(0));
        A.px(g, L, top, mid, bottom, A.DEEP);
        g.fill(L + 8, top + 8, mid - 8, top + 138, A.DEEPER);
        preview(g, m, (L + mid) / 2, top + 73, 116, 172, now);
        int ty = top + 148;
        for (FormattedCharSequence l : font.split(A.ui(m.description), 180)) { g.drawString(font, l, L + 10, ty, A.WHITE, false); ty += 12; }
        A.button(g, m.enabled ? "Turn off" : "", L + 10, bottom - 32, 180, 22, over(mx, my, L + 10, bottom - 32, 180, 22), A.LIFT);
        if (!m.enabled) A.go(g, "Turn on", L + 10, bottom - 32, 180, 22, over(mx, my, L + 10, bottom - 32, 180, 22));
        still(g);
        hit(L + 10, bottom - 32, 180, 22, () -> { if (!m.enabled) puff(L + 10, bottom - 32, 180, 20); toggle(m); });

        int x = mid + 10, r = L + CW, rh = 25, vis = (bottom - top - 12) / rh;
        around(g, (x + r) / 2f, (top + bottom) / 2f, .86f + .14f * entered(2));
        A.px(g, x, top, r, bottom, A.DEEP);
        List<Row> rows = rowsFor(m);
        rowScroll = Math.max(0, Math.min(rowScroll, Math.max(0, rows.size() - vis)));
        for (int i = rowScroll; i < Math.min(rows.size(), rowScroll + vis); i++) {
            Row s = rows.get(i);
            int ry = top + 7 + (i - rowScroll) * rh;
            boolean o = s.act != null && over(mx, my, x + 4, ry, r - x - 8, rh - 1);
            float h = A.to("row-" + s.label, o ? 1 : 0, 18);
            if (h > .02f) A.px(g, x + 4, ry, r - 4, ry + rh - 1, A.a(A.HOVER, h));
            A.b(g, s.label, x + 12, ry + 8, A.WHITE);
            if (s.act != null) hit(x + 4, ry, r - x - 8, rh - 1, s.act);
            s.draw.at(g, r - 12, ry, o);
        }
        if (rowScroll + vis < rows.size()) A.t(g, "Scroll for more", r - 12 - A.w("Scroll for more"), bottom - 11, A.SOFT);
        still(g);
    }

    private void preview(GuiGraphics g, Module m, int cx, int cy, int maxH, int maxW, long now) {
        if (m.id.equals("hitcolor")) {
            float k = m.opts.get(0).value / 100f * .9f;
            for (int i = 0; i < 2; i++) { int x = cx - 26 + i * 32; g.fill(x, cy - 12, x + 22, cy + 10, 0xFFC68E6B); g.fill(x, cy - 12, x + 22, cy - 6, 0xFF4B3221); g.fill(x + 3, cy - 2, x + 7, cy + 1, A.INK); g.fill(x + 15, cy - 2, x + 19, cy + 1, A.INK); if (i == 1) g.fill(x, cy - 12, x + 22, cy + 10, A.a(m.color, k)); }
            return;
        }
        if (m.id.equals("crosshair")) { Modules.crosshairPreview(g, cx, cy); return; }
        if (!m.isHud()) { String s = switch (m.id) { case "togglesprint" -> "Always sprinting"; case "zoom" -> "Hold C"; default -> "Playing Flower"; }; A.b(g, s, cx - A.wb(s) / 2, cy - 4, A.WHITE); return; }
        Module.sample = true;
        try {
            float w = m.w(minecraft), h = m.h(minecraft), k = Math.min(maxH > 60 ? 2f : 1.2f, Math.min(maxH / h, maxW / w));
            if (maxH > 60) k = Math.min(k, 1.5f * Math.max(1f, m.scale) / m.scale); // Size stays visible in the big preview
            g.pose().pushMatrix();
            g.pose().translate(cx - w * k / 2, cy - h * k / 2);
            g.pose().scale(k, k);
            m.drawAt(g, minecraft, 0, 0, now);
            g.pose().popMatrix();
        } finally { Module.sample = false; }
    }

    // ================================================================ settings rows

    private List<Row> rowsFor(Module m) {
        List<Row> r = new ArrayList<>();
        if (m.hasColor()) r.add(new Row("Color", null, (g, x, y, o) -> {
            for (int i = 0; i < A.SWATCHES.length; i++) {
                int sx = x - (A.SWATCHES.length - i) * 20 + 4, c = A.SWATCHES[i];
                if (c == m.color) A.px(g, sx - 2, y + 2, sx + 18, y + 23, A.WHITE);
                A.px(g, sx, y + 5, sx + 16, y + 21, c);
                hit(sx - 2, y, 20, 25, () -> { m.color = c; m.changed(); Modules.save(); });
            }
        }));
        if (m.isHud()) r.add(slider("Size", () -> m.scale, 0.5f, 2.5f, 0.1f, v -> m.scale = v, v -> Math.round(v * 100) + "%"));
        for (Opt o : m.opts) {
            if (o.isSwitch()) r.add(new Row(o.label, () -> { o.set(o.on() ? 0 : 1); m.changed(); Modules.save(); }, (g, x, y, h) -> A.sw(g, x - 24, y + 6, A.to("opt-" + m.id + o.label, o.on() ? 1 : 0, 14), A.TRACK)));
            else r.add(slider(o.label, () -> o.value, o.min, o.max, o.step, v -> { o.set(v); m.changed(); }, v -> o.text()));
        }
        r.add(new Row(more ? "Fewer options" : "More options", () -> { more = !more; rowScroll = more ? 99 : 0; }, (g, x, y, h) -> A.b(g, more ? "-" : "+", x - 8, y + 8, A.GOLD)));
        if (!more) return r;
        if (m.isHud()) {
            r.add(slider("Background", () -> (float) m.back, 0, 100, 4, v -> m.back = Math.round(v), v -> Math.round(v) + "%"));
            r.add(new Row("Minecraft font", () -> { m.mono = !m.mono; Modules.save(); }, (g, x, y, h) -> A.sw(g, x - 24, y + 6, A.to("mono-" + m.id, m.mono ? 0 : 1, 14), A.TRACK)));
        }
        r.add(new Row("On and off key", () -> binding = binding == m ? null : m, (g, x, y, h) -> { String s = binding == m ? "Press a key" : keyName(m.key); A.b(g, s, x - A.wb(s), y + 8, binding == m ? A.GOLD : A.SOFT); }));
        if (m.isHud()) r.add(new Row("Use this look everywhere", () -> {
            for (Module o : Modules.ALL) if (o != m && o.hasColor()) { o.color = m.color; o.changed(); if (o.isHud()) { o.back = m.back; o.mono = m.mono; } }
            Modules.save(); say("Everything now has this color, background and font");
        }, (g, x, y, h) -> {}));
        r.add(new Row("Start over", () -> { m.resetLook(); Modules.save(); say(m.name + " is back to how it started"); }, (g, x, y, h) -> {}));
        return r;
    }

    private interface Get { float v(); }
    private interface Fmt { String s(float v); }
    private Row slider(String label, Get get, float min, float max, float step, Consumer<Float> set, Fmt fmt) {
        return new Row(label, null, (g, x, y, o) -> {
            int bw = 96, bx = x - bw - 40, kx = bx + Math.round(A.to("slide-" + label, (bw - 7) * Math.max(0, Math.min(1, (get.v() - min) / (max - min))), 26));
            A.px(g, bx, y + 9, bx + bw, y + 16, A.DEEPER); if (kx > bx + 3) A.px(g, bx, y + 9, kx + 3, y + 16, A.GO); A.px(g, kx, y + 5, kx + 7, y + 20, A.WHITE);
            A.tr(g, fmt.s(get.v()), x, y + 8, A.WHITE);
            hit(bx - 4, y, bw + 8, 24, () -> {
                dragX = bx; dragW = bw;
                dragging = k -> set.accept(Math.max(min, Math.min(max, Math.round((min + k * (max - min)) / step) * step)));
                dragging.accept(Math.max(0f, Math.min(1f, (lastX - bx) / (float) bw)));
            });
        });
    }

    static String keyName(int k) { return k <= 0 ? "None" : InputConstants.Type.KEYSYM.getOrCreate(k).getDisplayName().getString(); }
    private void toggle(Module m) { m.setEnabled(!m.enabled); Modules.save(); }

    // ================================================================ setups + keys

    private void setups(GuiGraphics g, int L, int y, int bottom, int mx, int my) {
        A.box(g, L, y, L + 270, bottom, "Your setups", A.DEEP);
        List<String> ps = Modules.profiles();
        for (int i = 0; i < Math.min(11, ps.size()); i++) {
            String p = ps.get(i);
            int ry = y + 8 + i * 25;
            boolean on = p.equals(Modules.active), o = over(mx, my, L + 6, ry, 190, 23), d = over(mx, my, L + 202, ry, 62, 23);
            around(g, L + 135, ry + 11, .85f + .15f * entered(i));
            A.px(g, L + 6, ry, L + 264, ry + 23, A.mix(A.mix(A.DEEP, A.HOVER, A.to("setup-" + p, o ? 1 : 0, 16)), A.LIFT, A.to("setup-on-" + p, on ? 1 : 0, 12)));
            A.b(g, p, L + 14, ry + 7, A.WHITE);
            String s = on ? "Using this" : "Delete";
            A.t(g, s, L + 256 - A.w(s), ry + 7, on ? A.GOLD : d ? A.WHITE : A.SOFT);
            still(g);
            if (!on) { hit(L + 6, ry, 190, 23, () -> { Modules.use(p); say("Switched to " + p); }); hit(L + 202, ry, 62, 23, () -> { Modules.delete(p); say("Deleted " + p); }); }
        }
        int nx = L + 280;
        A.box(g, nx, y, L + CW, y + 152, "Make another", A.DEEP);
        int ty = y + 11;
        for (FormattedCharSequence l : font.split(A.ui("A setup remembers what's on your screen and where. Make one for PvP and one for building, then swap here. New ones start as a copy of this one."), 180)) { g.drawString(font, l, nx + 11, ty, A.WHITE, false); ty += 12; }
        if (naming != null) { A.px(g, nx + 11, y + 120, L + CW - 11, y + 142, A.DEEPER); A.t(g, naming.isEmpty() ? "Type a name, then Enter" : naming + (System.currentTimeMillis() / 500 % 2 == 0 ? "_" : ""), nx + 19, y + 127, naming.isEmpty() ? A.SOFT : A.WHITE); }
        else { A.go(g, "New setup", nx + 11, y + 120, 178, 22, over(mx, my, nx + 11, y + 120, 178, 22)); hit(nx + 11, y + 120, 178, 22, () -> naming = ""); }
    }

    private void keys(GuiGraphics g, int L, int y, int bottom, int mx, int my) {
        A.t(g, "Click one, then press the key you want. Backspace clears it.", L + 1, y + 3, A.WHITE);
        A.px(g, L, y + 18, L + CW, bottom, A.DEEP);
        for (int i = 0; i < Modules.ALL.size(); i++) {
            Module m = Modules.ALL.get(i);
            int cx = L + 8 + (i / 12) * 236, ry = y + 24 + (i % 12) * 24, w = 228;
            boolean on = binding == m;
            float h = A.to("key-" + m.id, over(mx, my, cx, ry, w, 21) ? 1 : 0, 18), k = A.to("key-on-" + m.id, on ? 1 : 0, 16);
            if (h + k > .02f) A.px(g, cx, ry, cx + w, ry + 21, A.mix(A.a(A.HOVER, h), A.GO, k));
            A.b(g, m.name, cx + 8, ry + 6, on ? A.OINK : A.WHITE);
            A.tr(g, on ? "Press a key" : keyName(m.key), cx + w - 8, ry + 6, on ? A.OINK : m.key == 0 ? A.SOFT : A.GOLD);
            hit(cx, ry, w, 21, () -> binding = binding == m ? null : m);
        }
    }

    // ================================================================ input

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) { lastX = (int) (e.x() / f); return super.mouseClicked(e, twice); }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(e, dx, dy);
        dragging.accept(Math.max(0f, Math.min(1f, ((float) e.x() / f - dragX) / dragW)));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (dragging != null) { dragging = null; Modules.save(); return true; }
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (edit != null) rowScroll -= (int) Math.signum(sy); else scroll -= (int) Math.signum(sy);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (binding != null) {
            if (k == 259 || k == 261) binding.key = 0;
            else if (k != 256) binding.key = k;
            binding = null;
            Modules.save();
            return true;
        }
        if (naming != null) {
            if (k == 256) naming = null;
            else if (k == 259 && !naming.isEmpty()) naming = naming.substring(0, naming.length() - 1);
            else if (k == 257 || k == 335) { String n = Modules.clean(naming); if (Modules.copyTo(n)) { say("Saved as " + n); naming = null; } else say(n.isEmpty() ? "Type a name first" : "That name is taken"); }
            return true;
        }
        if (k == 344) { onClose(); return true; }
        if (k == 256 && edit != null) { edit = null; show(); return true; }
        if (k == 256 && !query.isEmpty()) { query = ""; sel = -1; return true; }
        if (tab != 0 || edit != null) return super.keyPressed(e);
        List<Module> ms = list();
        int d = switch (k) { case 262, 258 -> 1; case 263 -> -1; case 264 -> COLS; case 265 -> -COLS; default -> 0; };
        if (d != 0 && !ms.isEmpty()) {
            sel = sel < 0 ? 0 : Math.max(0, Math.min(ms.size() - 1, sel + d));
            if (sel / COLS < scroll) scroll = sel / COLS;
            if (sel / COLS >= scroll + ROWS) scroll = sel / COLS - ROWS + 1;
            return true;
        }
        if (k == 257 || k == 335) { if (!ms.isEmpty() && (sel >= 0 || !query.isEmpty())) { click(); toggle(ms.get(Math.max(0, Math.min(sel, ms.size() - 1)))); } return true; }
        if (k == 259) { if (!query.isEmpty()) query = query.substring(0, query.length() - 1); sel = -1; return true; }
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (binding != null) return true;
        String s = e.codepointAsString();
        if (naming != null) { if (naming.length() < 24) naming += s; return true; }
        if (tab != 0 || edit != null || (query.isEmpty() && s.isBlank())) return false;
        if (query.length() < 20) { query += s; scroll = 0; sel = -1; show(); }
        return true;
    }

    /** For the CI game test. */
    public void openForTest(String id, boolean all) { tab = 0; open(Modules.get(id)); more = all; }
    public static void featuresForTest() { tab = 0; group = 0; }

    public void tabForTest(int k) { go(k); }

    @Override public void removed() { Modules.save(); super.removed(); }
}
