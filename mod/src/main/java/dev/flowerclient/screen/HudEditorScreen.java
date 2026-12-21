package dev.flowerclient.screen;

import dev.flowerclient.hud.Module;
import dev.flowerclient.hud.Modules;
import dev.flowerclient.ui.A;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Move the HUD around. Boxes snap to the middle of the screen, its edges and each other (hold Alt to
 * place freely), the wheel resizes and arrow keys nudge the last one you touched.
 */
public class HudEditorScreen extends Screen {
    private final Screen parent;
    private Module held, last;
    private double gx, gy;
    private int lineX = -1, lineY = -1;

    public HudEditorScreen(Screen parent) { super(Component.literal("HUD layout")); this.parent = parent; }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float d) { g.fill(0, 0, width, height, minecraft.level == null ? A.PAGE : 0x500C070D); }

    private List<Module> shown() { List<Module> l = new ArrayList<>(); for (Module m : Modules.ALL) if (m.enabled && m.isHud()) l.add(m); return l; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        long now = System.currentTimeMillis();
        Modules.layout(minecraft);
        Module.sample = true;
        try {
            Module over = held != null ? held : at(mx, my);
            for (Module m : shown()) {
                int x = m.x(minecraft), y = m.y(minecraft), w = m.w(minecraft), h = m.h(minecraft);
                m.drawAt(g, minecraft, x, y, now);
                int c = m == over ? A.GO : 0x60F6EAF0;
                g.fill(x - 1, y - 1, x + w + 1, y, c); g.fill(x - 1, y + h, x + w + 1, y + h + 1, c);
                g.fill(x - 1, y, x, y + h, c); g.fill(x + w, y, x + w + 1, y + h, c);
                if (m == over) {
                    String s = m.name + " " + Math.round(m.scale * 100) + "%";
                    int tw = A.w(s) + 8, tx = Math.max(0, Math.min(width - tw, x)), ty = y > 16 ? y - 14 : y + h + 2;
                    g.fill(tx, ty, tx + tw, ty + 12, A.GO);
                    A.t(g, s, tx + 4, ty + 2, A.OINK);
                }
            }
        } finally { Module.sample = false; }
        if (lineX >= 0) g.fill(lineX, 0, lineX + 1, height, A.GO);
        if (lineY >= 0) g.fill(0, lineY, width, lineY + 1, A.GO);

        // what to do, in one line, and the two things you can press
        String s = "Drag things where you want them. Scroll over one to resize it.";
        int w = Math.max(A.w(s) + 24, 236), x = (width - w) / 2, y = barY();
        A.px(g, x, y, x + w, y + 46, A.PAGE);
        A.t(g, s, (width - A.w(s)) / 2, y + 7, A.WHITE);
        A.button(g, "Put it all back", width / 2 - 108, y + 22, 104, 18, in(mx, my, width / 2 - 108, y + 22), A.DEEP);
        A.go(g, "Done", width / 2 + 4, y + 22, 104, 18, in(mx, my, width / 2 + 4, y + 22));
    }

    private int barY() { return (int) (height * 0.66f); }
    private static boolean in(double mx, double my, int x, int y) { return mx >= x && mx < x + 104 && my >= y && my < y + 18; }

    private Module at(double x, double y) {
        List<Module> l = shown();
        for (int i = l.size() - 1; i >= 0; i--) {
            Module m = l.get(i);
            int mx = m.x(minecraft), my = m.y(minecraft);
            if (x >= mx && x < mx + m.w(minecraft) && y >= my && y < my + m.h(minecraft)) return m;
        }
        return null;
    }

    /** Closest snap for a box edge/centre at p with size s; guides are {position, kind} pairs in out[1]. */
    private int snap(float p, int s, int screen, boolean horizontal, int[] line) {
        float best = 4.01f; int res = Math.round(p); line[0] = -1;
        float c = p + s / 2f;
        if (Math.abs(c - screen / 2f) < best) { best = Math.abs(c - screen / 2f); res = Math.round(screen / 2f - s / 2f); line[0] = screen / 2; }
        for (int e : new int[]{4, screen - 4 - s}) if (Math.abs(p - e) < best) { best = Math.abs(p - e); res = e; line[0] = -1; }
        for (Module o : shown()) {
            if (o == held) continue;
            int a = horizontal ? o.x(minecraft) : o.y(minecraft), b = a + (horizontal ? o.w(minecraft) : o.h(minecraft));
            int[][] t = {{a, a}, {b - s, b}, {b + 2, b}, {a - 2 - s, a}};
            for (int[] q : t) if (Math.abs(p - q[0]) < best) { best = Math.abs(p - q[0]); res = q[0]; line[0] = q[1]; }
        }
        return res;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (in(e.x(), e.y(), width / 2 + 4, barY() + 22)) { onClose(); return true; }
        if (in(e.x(), e.y(), width / 2 - 108, barY() + 22)) { Modules.resetLayout(); return true; }
        Module.sample = true;
        try {
            Module m = at(e.x(), e.y());
            if (m == null) return super.mouseClicked(e, twice);
            held = last = m; gx = e.x() - m.x(minecraft); gy = e.y() - m.y(minecraft);
            return true;
        } finally { Module.sample = false; }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (held == null) return super.mouseDragged(e, dx, dy);
        Module.sample = true;
        try {
            float x = (float) (e.x() - gx), y = (float) (e.y() - gy);
            int w = held.w(minecraft), h = held.h(minecraft);
            lineX = lineY = -1;
            if (!e.hasAltDown()) {
                int[] l = new int[1];
                x = snap(x, w, width, true, l); lineX = l[0];
                y = snap(y, h, height, false, l); lineY = l[0];
            }
            held.place(minecraft, Math.max(0, Math.min(width - w, x)), Math.max(0, Math.min(height - h, y)));
        } finally { Module.sample = false; }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (held == null) return super.mouseReleased(e);
        held = null; lineX = lineY = -1; Modules.save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        Module.sample = true;
        try {
            Module m = at(mx, my);
            if (m == null) return false;
            last = m;
            m.scale = Math.max(0.5f, Math.min(2.5f, Math.round((m.scale + Math.signum((float) sy) * 0.1f) * 10) / 10f));
        } finally { Module.sample = false; }
        Modules.save();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (e.key() == 82) { Modules.resetLayout(); return true; }
        int dx = e.key() == 262 ? 1 : e.key() == 263 ? -1 : 0, dy = e.key() == 264 ? 1 : e.key() == 265 ? -1 : 0;
        if (last != null && (dx != 0 || dy != 0)) { last.ox += dx; last.oy += dy; Modules.save(); return true; }
        return super.keyPressed(e);
    }

    @Override public void onClose() { Modules.save(); minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
