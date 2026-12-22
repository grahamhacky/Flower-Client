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

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float d) {
        if (minecraft.level == null) dev.flowerclient.ui.Art.scene(g, width + 1, height + 1, .5f, .5f, System.currentTimeMillis());
        g.fill(0, 0, width, height, 0x48060C28);
        int c = A.a(0x26FFFFFF, held == null ? .5f : 1); // thirds and the middle, clearer while you drag
        for (int i = 1; i < 6; i++) if (i % 2 == 0 || i == 3) { g.fill(width * i / 6, 0, width * i / 6 + 1, height, c); g.fill(0, height * i / 6, width, height * i / 6 + 1, c); }
    }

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
                float k = A.to("move-" + m.id, m == over ? 1 : 0, 18);
                A.ring(g, x, y, x + w, y + h, A.mix(0x48FFFFFF, A.GOLD, k));
                if (m == over) {
                    String s = m.name + " " + Math.round(m.scale * 100) + "%";
                    int tw = A.wb(s) + 14, tx = Math.max(2, Math.min(width - tw - 2, x + (w - tw) / 2)), ty = y > 22 ? y - 19 : y + h + 4;
                    A.red(g, tx, ty, tw, 15, false, 1);
                    A.b(g, s, tx + 7, ty + 4, A.WHITE);
                }
            }
        } finally { Module.sample = false; }
        if (lineX >= 0) g.fill(lineX, 0, lineX + 1, height, A.GOLD);
        if (lineY >= 0) g.fill(0, lineY, width, lineY + 1, A.GOLD);

        // what to do, in one line, and the two things you can press
        String s = "Drag things where you want them. Scroll over one to resize it.";
        int w = Math.max(A.w(s) + 24, 236), x = (width - w) / 2, y = barY();
        A.shade(g, x, y + 3, x + w, y + 50, 10, 0x90020518); A.px(g, x, y, x + w, y + 47, A.SHEET); A.edge(g, x, y, x + w, y + 47, 0x90FFFFFF); dev.flowerclient.ui.Art.cap(g, x + 4, x + w - 4, y);
        A.t(g, s, (width - A.w(s)) / 2, y + 7, A.WHITE);
        A.button(g, "Put it all back", width / 2 - 108, y + 22, 104, 18, in(mx, my, width / 2 - 108, y + 22), A.LIFT);
        A.go(g, "Done", width / 2 + 4, y + 22, 104, 18, in(mx, my, width / 2 + 4, y + 22));
    }

    private int barY() { return 11; }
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
