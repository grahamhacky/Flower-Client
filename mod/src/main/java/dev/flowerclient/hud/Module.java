package dev.flowerclient.hud;

import dev.flowerclient.ui.A;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * A Flower module with its own look and toggle key. HUD modules remember which part of the screen they
 * hang from (left/middle/right, top/middle/bottom) plus an offset, so a layout survives resizing the
 * window or changing the GUI scale.
 */
public abstract class Module {
    public enum Group {
        PVP("PvP"), HUD("HUD"), WORLD("World"), UTILITY("Utility");
        public final String label;
        Group(String label) { this.label = label; }
    }

    public static final int BACK = 64;
    public final String id, name, description;
    public final Group group;
    public final boolean onByDefault;
    public boolean enabled;

    // look
    protected int plain = A.CANDLE; // its colour until someone picks another
    public int color = plain;
    public float scale = 1f;
    public int back = BACK;          // background opacity, percent
    public boolean mono = true;    // Flower's font, or Minecraft's own
    public int key = 0;            // GLFW key that toggles the module, 0 = none
    public final List<Opt> opts = new ArrayList<>();

    // place
    public boolean placed;
    public float ax, ay;           // 0, 0.5 or 1
    public float ox, oy;

    /** When the box last came into view, so it can pop in. */
    public long since;
    private long seen;
    /** Draws it on the HUD, growing in when it has just appeared. */
    public void show(GuiGraphics g, Minecraft mc, long now) {
        if (now - seen > 250) since = now;
        seen = now;
        float k = .7f + .3f * A.spring((now - since) / 220f), px = x(mc), py = y(mc), cx = px + w(mc) / 2f, cy = py + h(mc) / 2f;
        if (now - since >= 220) { drawAt(g, mc, px, py, now); return; }
        g.pose().pushMatrix(); g.pose().translate(cx, cy); g.pose().scale(k, k); g.pose().translate(-cx, -cy);
        drawAt(g, mc, px, py, now);
        g.pose().popMatrix();
    }

    /** While true, modules draw example values (settings preview and HUD editor). */
    public static boolean sample;

    protected Module(String id, String name, String description, Group group, boolean on) {
        this.id = id; this.name = name; this.description = description; this.group = group;
        this.onByDefault = on; this.enabled = on;
    }

    protected void plain(int c) { plain = c; color = c; }
    /** Settings from before 3.2 stored the old pink look on everything. Whatever was never changed moves to the new one. */
    void freshen() {
        if (color == A.ROSE) color = plain;
        if (back == 72) back = BACK;
        if (ax == 0 && ay == 0 && ox == 4 && (scale != 1f || (Math.round(oy) - 4) % 17 == 0)) placed = false; // still in the old top-left stack
        float[] o = was();
        if (o != null && ax == o[0] && ay == o[1] && ox == o[2] && oy == o[3]) placed = false;
    }
    /** The default place it had before 3.2. */
    protected float[] was() { return null; }

    protected Opt opt(String id, String label, float def, float min, float max, float step, String unit) {
        Opt o = new Opt(id, label, def, min, max, step, unit);
        opts.add(o);
        return o;
    }

    public boolean isHud() { return false; }
    /** Has a colour but isn't a box on the HUD (crosshair, hit color). */
    public boolean hasColor() { return isHud(); }
    public void tick(Minecraft mc) {}
    public void changed() {}

    public void setEnabled(boolean on) { if (on != enabled) { enabled = on; changed(); } }

    public void resetLook() {
        color = plain; scale = 1f; back = BACK; mono = true;
        for (Opt o : opts) o.value = o.def;
        changed();
    }

    // ---------------------------------------------------------------- HUD
    public int width(Minecraft mc) { return 0; }
    public int height(Minecraft mc) { return 17; }
    public void render(GuiGraphics g, Minecraft mc, long now) {}
    /** False hides the box for now, e.g. the combo counter when there's no combo. */
    public boolean visible(Minecraft mc, long now) { return true; }
    /** Default place: {anchorX, anchorY, offsetX, offsetY}, or null to stack in the top-left column. */
    public float[] home() { return null; }

    public int w(Minecraft mc) { return Math.round(width(mc) * scale); }
    public int h(Minecraft mc) { return Math.round(height(mc) * scale); }
    public int x(Minecraft mc) { int sw = mc.getWindow().getGuiScaledWidth(), w = w(mc); return Math.max(0, Math.min(sw - w, Math.round(ax * (sw - w) + ox))); }
    public int y(Minecraft mc) { int sh = mc.getWindow().getGuiScaledHeight(), h = h(mc); return Math.max(0, Math.min(sh - h, Math.round(ay * (sh - h) + oy))); }

    /** Puts the box at a screen position, hanging it from the nearest part of the screen. */
    public void place(Minecraft mc, float px, float py) {
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight(), w = w(mc), h = h(mc);
        float cx = (px + w / 2f) / sw, cy = (py + h / 2f) / sh;
        ax = cx < 1 / 3f ? 0 : cx > 2 / 3f ? 1 : 0.5f;
        ay = cy < 1 / 3f ? 0 : cy > 2 / 3f ? 1 : 0.5f;
        ox = px - ax * (sw - w);
        oy = py - ay * (sh - h);
        placed = true;
    }

    public void drawAt(GuiGraphics g, Minecraft mc, float px, float py, long now) {
        g.pose().pushMatrix();
        g.pose().translate(px, py);
        g.pose().scale(scale, scale);
        background(g, mc);
        render(g, mc, now);
        g.pose().popMatrix();
    }

    protected void background(GuiGraphics g, Minecraft mc) { pane(g, 0, 0, width(mc), height(mc)); }
    /** A small pane of night-blue glass. */
    protected void pane(GuiGraphics g, int x, int y, int w, int h) {
        if (back <= 0) return;
        A.px(g, x, y, x + w, y + h, panel()); A.edge(g, x, y, x + w, y + h, A.a(0x70FFFFFF, back / 64f));
    }
    protected int panel() { return ((back * 255 / 100) << 24) | 0x0E173C; }

    // ---------------------------------------------------------------- text in this module's font
    private record Word(net.minecraft.util.FormattedCharSequence text, int width) {}
    private static final java.util.Map<String, Word> OURS = new java.util.HashMap<>(), PLAIN = new java.util.HashMap<>();
    /** The same few words are measured and drawn every frame, so each is laid out once and kept. */
    private Word word(Minecraft mc, String s) {
        java.util.Map<String, Word> m = mono ? OURS : PLAIN;
        Word w = m.get(s);
        if (w == null) {
            if (m.size() > 600) m.clear();
            net.minecraft.util.FormattedCharSequence f = (mono ? A.hud(s) : Component.literal(s)).getVisualOrderText();
            m.put(s, w = new Word(f, mc.font.width(f)));
        }
        return w;
    }
    /** Fonts can change with a resource pack. */
    public static void forgetWords() { OURS.clear(); PLAIN.clear(); }
    protected int tw(Minecraft mc, String s) { return word(mc, s).width; }
    protected void text(GuiGraphics g, Minecraft mc, String s, int x, int y, int col) { g.drawString(mc.font, word(mc, s).text, x, y, col, back < 40); }

    // ---------------------------------------------------------------- the usual readout: icon, value, unit
    protected int lineW(Minecraft mc, String value, String unit) { return 24 + tw(mc, value) + (unit.isEmpty() ? 0 : 3 + tw(mc, unit)); }
    protected void line(GuiGraphics g, Minecraft mc, String icon, String value, String unit) {
        A.icon(g, icon, 4, 3, 11, color);
        text(g, mc, value, 18, 5, A.WHITE);
        if (!unit.isEmpty()) text(g, mc, unit, 21 + tw(mc, value), 5, A.SOFT);
    }
}
