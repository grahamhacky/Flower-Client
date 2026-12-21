package dev.flowerclient.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.hud.Module;
import dev.flowerclient.hud.Modules;
import dev.flowerclient.hud.Opt;
import dev.flowerclient.ui.A;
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
 * The Flower menu (Right Shift): groups, modules and the chosen module's settings with a live preview,
 * plus HUD profiles and keybinds. Works fully from the keyboard: Tab moves between columns, arrows move
 * and adjust, Space switches, typing searches.
 */
public class FlowerMenuScreen extends FlowerScreen {
    private static final String[] TABS = {"Modules", "HUD layout", "Profiles", "Keybinds", "Wardrobe"};
    /** One-line versions of the descriptions, short enough for the list. */
    private static final java.util.Map<String, String> BRIEF = java.util.Map.ofEntries(
        e("target", "who you're fighting"), e("reach", "distance of your last hit"), e("combo", "hits in a row"), e("pops", "yours and theirs"),
        e("hitcolor", "the flash when hurt"), e("crosshair", "shape, gap and color"), e("cps", "clicks per second"), e("keystrokes", "WASD, jump and mouse"),
        e("counter", "totems, pearls, gapples"), e("armor", "durability left"), e("fps", "frames per second"), e("ping", "latency to the server"),
        e("coords", "where you are"), e("direction", "the way you're facing"), e("speed", "blocks per second"), e("effects", "with time left"),
        e("biome", "where you're standing"), e("server", "where you're playing"), e("day", "days in this world"), e("clock", "real-world time"),
        e("memory", "what the game uses"), e("togglesprint", "always sprint forward"), e("discord", "on your profile"), e("zoom", "hold C"));
    private static java.util.Map.Entry<String, String> e(String k, String v) { return java.util.Map.entry(k, v); }
    private static int tab, group;
    private static Module sel;

    private int col = 1, row, scroll, setScroll;
    private String query = "", naming = null, note = "";
    private long noteAt;
    private Module binding;
    private Consumer<Float> dragging;
    private int dragX, dragW;

    /** One line in the settings panel. */
    private record Row(String label, Runnable act, Consumer<Integer> adjust, Draw draw) {}
    private interface Draw { void at(GuiGraphics g, int right, int y, boolean on); }
    private List<Row> rows = new ArrayList<>();

    public FlowerMenuScreen(Screen parent) {
        super("Flower", parent);
        if (sel == null) sel = Modules.ALL.get(0);
        if (tab == 1 || tab == 4) tab = 0;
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

    private void say(String s) { note = s; noteAt = System.currentTimeMillis(); }

    // ================================================================ drawing

    @Override
    protected void draw(GuiGraphics g, int mx, int my, long now) {
        int L = (W - 580) / 2, T = Math.max(17, (H - 326) / 2), y = T + 29, bottom = y + 280;
        int x = L;
        for (int i = 0; i < TABS.length; i++) {
            int w = (i == tab ? A.wb(TABS[i]) : A.w(TABS[i])) + 12;
            final int k = i;
            if (i == tab) { g.fill(x, T, x + w, T + 14, A.ROSE); A.b(g, TABS[i], x + 6, T + 3, A.DARK); }
            else A.t(g, TABS[i], x + 6, T + 3, over(mx, my, x, T, w, 14) ? A.INK : A.T2);
            hit(x, T, w, 14, () -> go(k));
            x += w + 4;
        }
        String p = Modules.active;
        A.b(g, p, L + 580 - A.wb(p), T + 3, A.ROSE);
        A.tr(g, "Profile: ", L + 580 - A.wb(p), T + 3, A.T2);

        if (tab == 2) profiles(g, L, y, bottom, mx, my);
        else if (tab == 3) keybinds(g, L, y, bottom, mx, my);
        else modules(g, L, y, bottom, mx, my, now);

        String foot = now - noteAt < 2600 ? note : tab == 0 ? "Tab next column    Arrows move and adjust    Space on or off    Type to search" : "Esc goes back";
        A.t(g, foot, L, bottom + 7, now - noteAt < 2600 ? A.SUN : A.T3);
    }

    private void go(int k) {
        if (k == 1) { minecraft.setScreen(new HudEditorScreen(this)); return; }
        if (k == 4) { minecraft.setScreen(new CosmeticsScreen(this)); return; }
        tab = k; binding = null; naming = null; row = 0; scroll = 0;
    }

    private void line(GuiGraphics g, int x, int y, int w, int h, boolean on, boolean focus) {
        if (on) g.fill(x, y, x + w, y + h, focus ? A.ROSE : 0xFF5C2C41);
    }

    private void modules(GuiGraphics g, int L, int y, int bottom, int mx, int my, long now) {
        // groups
        A.box(g, L, y, L + 105, bottom, "Groups", null);
        String[] names = {"All", "PvP", "HUD", "World", "Utility"};
        for (int i = 0; i < names.length; i++) {
            int gy = y + 10 + i * 15, n = 0;
            for (Module m : Modules.ALL) if (i == 0 || m.group == Module.Group.values()[i - 1]) n++;
            boolean on = i == group && query.isEmpty(), foc = on && col == 0;
            line(g, L + 5, gy, 95, 14, on, foc);
            A.t(g, names[i], L + 10, gy + 3, foc ? A.DARK : A.INK);
            A.tr(g, String.valueOf(n), L + 95, gy + 3, foc ? A.DARK : on ? A.INK : A.T3);
            final int k = i;
            hit(L + 5, gy, 95, 14, () -> { group = k; query = ""; col = 0; scroll = 0; pickFirst(); });
        }
        A.t(g, query.isEmpty() ? "Search:" : "Search: ", L + 9, bottom - 28, A.T3);
        A.t(g, (query.length() > 14 ? query.substring(query.length() - 14) : query) + (now / 500 % 2 == 0 ? "_" : ""), L + 9, bottom - 16, A.INK);

        // modules
        List<Module> ms = list();
        int x = L + 118, w = 200, vis = 10, rh = 27, on = 0;
        for (Module m : ms) if (m.enabled) on++;
        A.box(g, x, y, x + w, bottom, query.isEmpty() ? names[group] : "Results", on + " of " + ms.size() + " on");
        int idx = ms.indexOf(sel);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, ms.size() - vis)));
        for (int i = 0; i < vis && i + scroll < ms.size(); i++) {
            Module m = ms.get(i + scroll);
            int ry = y + 7 + i * rh;
            boolean s = m == sel, foc = s && col == 1;
            line(g, x + 5, ry, w - 10, rh - 1, s, foc);
            if (!s && over(mx, my, x + 5, ry, w - 10, rh - 1)) g.fill(x + 5, ry, x + w - 5, ry + rh - 1, 0x18FFFFFF);
            A.b(g, m.name, x + 10, ry + 4, foc ? A.DARK : A.INK);
            A.t(g, BRIEF.getOrDefault(m.id, ""), x + 10, ry + 14, foc ? A.DARK : A.T3);
            String t = m.enabled ? "[ on]" : "[off]";
            A.tr(g, t, x + w - 10, ry + 9, foc ? A.DARK : m.enabled ? m.hasColor() ? m.color : A.ROSE : A.T3);
            hit(x + 5, ry, w - 45, rh - 1, () -> { sel = m; col = 1; row = 0; setScroll = 0; });
            hit(x + w - 42, ry, 37, rh - 1, () -> { sel = m; col = 1; toggle(m); });
        }
        if (ms.size() > vis) { int th = 266 * vis / ms.size(); int ty = y + 7 + (266 - th) * scroll / (ms.size() - vis); g.fill(x + w - 3, ty, x + w - 1, ty + th, A.T3); }
        if (ms.isEmpty()) A.t(g, "Nothing matches.", x + 10, y + 12, A.T3);
        if (idx < 0 && !ms.isEmpty()) sel = ms.get(0);

        settings(g, x + w + 13, y, L + 580, bottom, mx, my, now);
    }

    private void settings(GuiGraphics g, int x, int y, int r, int bottom, int mx, int my, long now) {
        Module m = sel;
        A.box(g, x, y, r, bottom, m.name, "saved to " + Modules.active);
        int in = x + 9, right = r - 9, ph = 62;
        // live preview
        g.fill(in, y + 9, right, y + 9 + ph, 0xFF1A2A20);
        for (int i = 0; i < 9; i++) for (int j = 0; j < 3; j++) if ((i + j) % 2 == 0) g.fill(in + i * 26, y + 9 + j * 21, Math.min(right, in + i * 26 + 26), Math.min(y + 9 + ph, y + 9 + j * 21 + 21), 0xFF20352A);
        preview(g, m, (in + right) / 2, y + 9 + ph / 2, ph - 6, now);
        int ty = y + 9 + ph + 5;
        for (FormattedCharSequence l : font.split(A.mono(m.description), right - in)) { g.drawString(font, l, in, ty, A.T3, false); ty += 10; }
        ty += 3;

        rows = rowsFor(m);
        row = Math.max(0, Math.min(row, rows.size() - 1));
        int rh = 16, vis = Math.max(3, (bottom - 6 - ty) / rh);
        if (col == 2) { if (row < setScroll) setScroll = row; if (row >= setScroll + vis) setScroll = row - vis + 1; }
        setScroll = Math.max(0, Math.min(setScroll, Math.max(0, rows.size() - vis)));
        for (int i = 0; i < vis && i + setScroll < rows.size(); i++) {
            Row s = rows.get(i + setScroll);
            int ry = ty + i * rh, k = i + setScroll;
            boolean foc = col == 2 && k == row;
            if (foc) g.fill(x + 4, ry, r - 4, ry + rh - 1, A.ROSE);
            A.t(g, s.label, in, ry + 4, foc ? A.DARK : A.INK);
            hit(x + 4, ry, r - x - 8, rh - 1, () -> { col = 2; row = k; if (s.act != null) s.act.run(); });
            s.draw.at(g, right, ry, foc);
        }
        if (rows.size() > vis) A.tr(g, setScroll + vis < rows.size() ? "more below" : "", right, bottom - 3 - 4, A.T3);
    }

    private void preview(GuiGraphics g, Module m, int cx, int cy, int maxH, long now) {
        if (!m.isHud() && !(m.id.equals("crosshair") || m.id.equals("hitcolor"))) { String s = m.enabled ? "[ on]" : "[off]"; A.big(g, s, cx - A.wb(s), cy - 8, 2f, m.enabled ? A.ROSE : A.T3); return; }
        if (m.id.equals("hitcolor")) {
            float k = m.opts.get(0).value / 100f * .9f;
            for (int i = 0; i < 2; i++) { int x = cx - 26 + i * 32; g.fill(x, cy - 12, x + 22, cy + 10, 0xFFC68E6B); g.fill(x, cy - 12, x + 22, cy - 6, 0xFF4B3221); g.fill(x + 3, cy - 2, x + 7, cy + 1, A.INK); g.fill(x + 15, cy - 2, x + 19, cy + 1, A.INK); if (i == 1) g.fill(x, cy - 12, x + 22, cy + 10, A.a(m.color, k)); }
            return;
        }
        if (m.id.equals("crosshair")) { Modules.crosshairPreview(g, cx, cy); return; }
        Module.sample = true;
        try {
            float w = m.w(minecraft), h = m.h(minecraft), k = Math.min(1f, Math.min(maxH / h, 220f / w));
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
        r.add(new Row("Turned on", () -> toggle(m), d -> toggle(m), (g, x, y, on) -> A.tr(g, m.enabled ? "[ on]" : "[off]", x, y + 4, on ? A.DARK : m.enabled ? A.ROSE : A.T3)));
        if (m.hasColor()) r.add(new Row("Color", null, d -> { int i = swatch(m) + d; m.color = A.SWATCHES[Math.floorMod(i, A.SWATCHES.length)]; m.changed(); Modules.save(); }, (g, x, y, on) -> {
            for (int i = 0; i < A.SWATCHES.length; i++) {
                int sx = x - (A.SWATCHES.length - i) * 15 + 3, c = A.SWATCHES[i];
                if (c == m.color) g.fill(sx - 1, y + 1, sx + 13, y + 14, on ? A.DARK : A.INK);
                g.fill(sx, y + 2, sx + 12, y + 13, c);
                hit(sx - 1, y, 15, 15, () -> { col = 2; m.color = c; m.changed(); Modules.save(); });
            }
        }));
        if (m.isHud()) {
            r.add(slider("Size", () -> m.scale, 0.5f, 2.5f, 0.1f, v -> m.scale = v, v -> Math.round(v * 100) + "%"));
            r.add(slider("Background", () -> (float) m.back, 0, 100, 4, v -> m.back = Math.round(v), v -> Math.round(v) + "%"));
            r.add(new Row("Font", () -> { m.mono = !m.mono; Modules.save(); }, d -> { m.mono = !m.mono; Modules.save(); }, (g, x, y, on) -> {
                int fw = A.w("Flower mono"), mw = A.w("Minecraft");
                if (!on) g.fill(m.mono ? x - fw - 4 : x - fw - 14 - mw, y + 2, m.mono ? x + 3 : x - fw - 7, y + 14, A.ROSE);
                A.t(g, "Flower mono", x - fw, y + 4, on ? m.mono ? A.DARK : 0x8014060D : m.mono ? A.DARK : A.T3);
                A.t(g, "Minecraft", x - fw - 11 - mw, y + 4, on ? m.mono ? 0x8014060D : A.DARK : m.mono ? A.T3 : A.DARK);
            }));
        }
        for (Opt o : m.opts) {
            if (o.isSwitch()) r.add(new Row(o.label, () -> { o.set(o.on() ? 0 : 1); m.changed(); Modules.save(); }, d -> { o.set(o.on() ? 0 : 1); m.changed(); Modules.save(); }, (g, x, y, on) -> A.tr(g, o.on() ? "[ on]" : "[off]", x, y + 4, on ? A.DARK : o.on() ? A.ROSE : A.T3)));
            else r.add(slider(o.label, () -> o.value, o.min, o.max, o.step, v -> { o.set(v); m.changed(); }, v -> o.text()));
        }
        r.add(new Row("Toggle key", () -> binding = binding == m ? null : m, null, (g, x, y, on) -> A.tr(g, binding == m ? "press a key..." : keyName(m.key), x, y + 4, on ? A.DARK : m.key == 0 ? A.T3 : A.INK)));
        r.add(new Row("Reset this module", () -> { m.resetLook(); Modules.save(); say(m.name + " is back to its defaults"); }, null, (g, x, y, on) -> {}));
        if (m.isHud()) r.add(new Row("Copy look to all modules", () -> {
            for (Module o : Modules.ALL) if (o != m && o.hasColor()) { o.color = m.color; o.changed(); if (o.isHud()) { o.back = m.back; o.mono = m.mono; } }
            Modules.save(); say("Every module now uses this color, background and font");
        }, null, (g, x, y, on) -> {}));
        return r;
    }

    private interface Get { float v(); }
    private interface Fmt { String s(float v); }
    private Row slider(String label, Get get, float min, float max, float step, Consumer<Float> set, Fmt fmt) {
        return new Row(label, null, d -> { set.accept(Math.max(min, Math.min(max, Math.round((get.v() + d * step) / step) * step))); Modules.save(); }, (g, x, y, on) -> {
            A.bar(g, x - 124, y + 4, 90, 7, (get.v() - min) / (max - min), on ? A.DARK : A.ROSE);
            A.tr(g, fmt.s(get.v()), x, y + 4, on ? A.DARK : A.INK);
            int bx = x - 124;
            hit(bx - 3, y, 97, 15, () -> {
                col = 2; dragX = bx; dragW = 90;
                dragging = k -> set.accept(Math.round((min + k * (max - min)) / step) * step);
                dragging.accept(Math.max(0f, Math.min(1f, (lastX - bx) / 90f)));
            });
        });
    }

    private static int swatch(Module m) { for (int i = 0; i < A.SWATCHES.length; i++) if (A.SWATCHES[i] == m.color) return i; return 0; }
    static String keyName(int k) { return k <= 0 ? "none" : InputConstants.Type.KEYSYM.getOrCreate(k).getDisplayName().getString(); }
    private void toggle(Module m) { m.setEnabled(!m.enabled); Modules.save(); }
    private void pickFirst() { List<Module> l = list(); if (!l.isEmpty()) sel = l.get(0); row = 0; setScroll = 0; }

    // ================================================================ profiles + keybinds

    private void profiles(GuiGraphics g, int L, int y, int bottom, int mx, int my) {
        A.box(g, L, y, L + 318, bottom, "HUD profiles", null);
        List<String> ps = Modules.profiles();
        for (int i = 0; i < Math.min(12, ps.size()); i++) {
            String p = ps.get(i);
            int ry = y + 10 + i * 19;
            boolean on = p.equals(Modules.active);
            if (on) g.fill(L + 5, ry, L + 313, ry + 18, A.ROSE);
            else if (over(mx, my, L + 5, ry, 308, 18)) g.fill(L + 5, ry, L + 313, ry + 18, 0x18FFFFFF);
            A.b(g, p, L + 11, ry + 5, on ? A.DARK : A.INK);
            A.tr(g, on ? "in use" : "Delete", L + 307, ry + 5, on ? A.DARK : A.T3);
            if (!on) { hit(L + 5, ry, 255, 18, () -> { Modules.use(p); say("Switched to " + p); }); hit(L + 262, ry, 51, 18, () -> { Modules.delete(p); say("Deleted " + p); }); }
        }
        int nx = L + 331;
        A.box(g, nx, y, L + 580, y + 118, "New profile", null);
        int ty = y + 11;
        for (FormattedCharSequence l : font.split(A.mono("A profile remembers which modules are on, where they sit, how they look and their keys. A new one starts as a copy of what you have now."), 230)) { g.drawString(font, l, nx + 9, ty, A.T2, false); ty += 11; }
        boolean typing = naming != null;
        g.fill(nx + 9, y + 92, L + 571, y + 108, typing ? 0xFF2A1A24 : A.ROSE);
        if (typing) A.t(g, "Name: " + naming + (System.currentTimeMillis() / 500 % 2 == 0 ? "_" : ""), nx + 14, y + 96, A.INK);
        else { String s = "Copy this setup"; A.b(g, s, nx + 125 - A.wb(s) / 2, y + 96, A.DARK); }
        hit(nx + 9, y + 92, 231, 16, () -> { if (naming == null) naming = ""; });
        if (typing) A.t(g, "Enter saves it, Esc cancels.", nx + 9, y + 126, A.T3);
    }

    private void keybinds(GuiGraphics g, int L, int y, int bottom, int mx, int my) {
        A.box(g, L, y, L + 580, bottom, "Toggle keys", "click one, then press a key");
        for (int i = 0; i < Modules.ALL.size(); i++) {
            Module m = Modules.ALL.get(i);
            int cx = L + 6 + (i / 12) * 288, ry = y + 10 + (i % 12) * 20, w = 280;
            boolean on = binding == m;
            if (on) g.fill(cx, ry, cx + w, ry + 18, A.ROSE);
            else if (over(mx, my, cx, ry, w, 18)) g.fill(cx, ry, cx + w, ry + 18, 0x18FFFFFF);
            A.t(g, m.name, cx + 6, ry + 5, on ? A.DARK : A.INK);
            A.tr(g, on ? "press a key..." : keyName(m.key), cx + w - 6, ry + 5, on ? A.DARK : m.key == 0 ? A.T3 : A.ROSE);
            hit(cx, ry, w, 18, () -> binding = binding == m ? null : m);
        }
        A.t(g, "Backspace clears a key. The menu, wardrobe and zoom keys are in Minecraft's own Controls.", L + 12, bottom - 15, A.T3);
    }

    // ================================================================ input

    private int lastX;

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
        int L = (W - 580) / 2;
        if (mx / f > L + 330) setScroll -= (int) Math.signum(sy); else scroll -= (int) Math.signum(sy);
        if (mx / f > L + 330 && col == 2) col = 1; // let the panel scroll away from the focused row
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
        if (k == 256 && !query.isEmpty()) { query = ""; return true; }
        if (tab != 0) return super.keyPressed(e);
        List<Module> ms = list();
        int i = ms.indexOf(sel);
        switch (k) {
            case 258 -> { col = (col + (e.hasShiftDown() ? 2 : 1)) % 3; return true; }
            case 265, 264 -> {
                int d = k == 264 ? 1 : -1;
                if (col == 0) { group = Math.floorMod(group + d, 5); query = ""; scroll = 0; pickFirst(); }
                else if (col == 2) row = Math.floorMod(row + d, Math.max(1, rows.size()));
                else if (!ms.isEmpty()) { i = Math.floorMod(i + d, ms.size()); sel = ms.get(i); row = 0; setScroll = 0; if (i < scroll) scroll = i; if (i >= scroll + 10) scroll = i - 9; }
                return true;
            }
            case 263, 262 -> {
                int d = k == 262 ? 1 : -1;
                if (col == 2 && row < rows.size() && rows.get(row).adjust != null) rows.get(row).adjust.accept(d);
                else col = Math.max(0, Math.min(2, col + d));
                return true;
            }
            case 32, 257, 335 -> {
                if (k == 32 && !query.isEmpty()) return false; // a space belongs to the search
                click();
                if (col == 2 && row < rows.size() && rows.get(row).act != null) rows.get(row).act.run();
                else if (col == 1 && sel != null) toggle(sel);
                else if (col == 0) col = 1;
                return true;
            }
            case 259 -> { if (!query.isEmpty()) { query = query.substring(0, query.length() - 1); pickFirst(); } return true; }
            default -> { return super.keyPressed(e); }
        }
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (binding != null) return true;
        String s = e.codepointAsString();
        if (naming != null) { if (naming.length() < 24) naming += s; return true; }
        if (tab != 0 || (query.isEmpty() && s.isBlank())) return false;
        if (query.length() < 24) { query += s; col = 1; scroll = 0; pickFirst(); }
        return true;
    }

    @Override public void removed() { Modules.save(); super.removed(); }
}
