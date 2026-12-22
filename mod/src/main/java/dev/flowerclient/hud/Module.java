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

    public final String id, name, description;
    public final Group group;
    public final boolean onByDefault;
    public boolean enabled;

    // look
    public int color = A.ROSE;
    public float scale = 1f;
    public int back = 72;          // background opacity, percent
    public boolean mono = true;    // Flower mono, or Minecraft's own font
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
        color = A.ROSE; scale = 1f; back = 72; mono = true;
        for (Opt o : opts) o.value = o.def;
        changed();
    }

    // ---------------------------------------------------------------- HUD
    public int width(Minecraft mc) { return 0; }
    public int height(Minecraft mc) { return 15; }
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

    protected void background(GuiGraphics g, Minecraft mc) {
        if (back > 0) A.px(g, 0, 0, width(mc), height(mc), panel());
    }
    protected int panel() { return ((back * 255 / 100) << 24) | 0x0C070D; }

    // ---------------------------------------------------------------- text in this module's font
    protected Component c(String s) { return mono ? A.mono(s) : Component.literal(s); }
    protected int tw(Minecraft mc, String s) { return mc.font.width(c(s)); }
    protected void text(GuiGraphics g, Minecraft mc, String s, int x, int y, int col) { g.drawString(mc.font, c(s), x, y, col, back < 40); }
}
