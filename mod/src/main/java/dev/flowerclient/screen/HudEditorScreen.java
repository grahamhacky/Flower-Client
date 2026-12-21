package dev.flowerclient.screen;

import dev.flowerclient.hud.Module;
import dev.flowerclient.hud.Modules;
import dev.flowerclient.ui.Ench;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

/** Drag HUD modules around, scroll over one to resize it. Snaps to the screen centre and edges. */
public class HudEditorScreen extends FlowerScreen {
    private Module dragging;
    private double grabX, grabY;
    private boolean snapX, snapY;
    private final int[] done = new int[4], reset = new int[4];

    public HudEditorScreen(Screen parent) { super("Edit HUD", parent); }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        if (minecraft.level == null) super.renderBackground(g, mx, my, delta);
        else g.fill(0, 0, width, height, 0x38000000);
        for (int x = 0; x < width; x += 20) g.fill(x, 0, x + 1, height, 0x10FFFFFF);
        for (int y = 0; y < height; y += 20) g.fill(0, y, width, y + 1, 0x10FFFFFF);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        long now = now();
        if (snapX) g.fill(width / 2, 0, width / 2 + 1, height, 0xC0B57BFF);
        if (snapY) g.fill(0, height / 2, width, height / 2 + 1, 0xC0B57BFF);

        if (minecraft.player != null) {
            Modules.layout(minecraft);
            for (Module m : Modules.ALL) {
                if (!m.enabled || !m.isHud()) continue;
                m.renderAt(g, minecraft, now);
                int x0 = (int) m.x - 1, y0 = (int) m.y - 1, x1 = (int) m.x + m.scaledW(minecraft) + 1, y1 = (int) m.y + m.scaledH(minecraft) + 1;
                boolean over = m == dragging || (dragging == null && mx >= x0 && mx < x1 && my >= y0 && my < y1);
                int c = over ? Ench.GOLD : 0x80B57BFF;
                g.fill(x0, y0, x1, y0 + 1, c); g.fill(x0, y1 - 1, x1, y1, c);
                g.fill(x0, y0, x0 + 1, y1, c); g.fill(x1 - 1, y0, x1, y1, c);
                if (over) {
                    String s = m.name + "  " + Math.round(m.scale * 100) + "%";
                    int ty = y0 > 14 ? y0 - 11 : y1 + 2;
                    g.drawString(font, s, x0, ty, Ench.GOLD, true);
                }
            }
        } else {
            String s = "Join a world to see your HUD here";
            g.drawString(font, s, width / 2 - font.width(s) / 2, height / 2 - 30, 0xFFFFFFFF, true);
        }

        String hint = "Drag to move  ·  Scroll to resize  ·  Esc when you're done";
        int hw = font.width(hint) + 12;
        Ench.tooltip(g, width / 2 - hw / 2, 6, width / 2 + hw / 2, 22, 1f);
        g.drawString(font, hint, width / 2 - font.width(hint) / 2, 10, 0xFFE6D6FF, true);

        int bw = 90, by = height - 30;
        set(reset, width / 2 - bw - 3, by, bw, 20);
        set(done, width / 2 + 3, by, bw, 20);
        Ench.button(g, font, reset[0], reset[1], reset[0] + bw, by + 20, "Reset layout", over(reset, mx, my) ? 1 : 0, false, 1f, now);
        Ench.button(g, font, done[0], done[1], done[0] + bw, by + 20, "Done", over(done, mx, my) ? 1 : 0, true, 1f, now);
    }

    private static void set(int[] r, int x, int y, int w, int h) { r[0] = x; r[1] = y; r[2] = w; r[3] = h; }
    private static boolean over(int[] r, double mx, double my) { return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]; }

    private Module at(double mx, double my) {
        if (minecraft.player == null) return null;
        for (int i = Modules.ALL.size() - 1; i >= 0; i--) {
            Module m = Modules.ALL.get(i);
            if (!m.enabled || !m.isHud()) continue;
            if (mx >= m.x && mx < m.x + m.scaledW(minecraft) && my >= m.y && my < m.y + m.scaledH(minecraft)) return m;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (over(done, e.x(), e.y())) { onClose(); return true; }
        if (over(reset, e.x(), e.y())) { Modules.resetLayout(); return true; }
        Module m = at(e.x(), e.y());
        if (m != null) { dragging = m; grabX = e.x() - m.x; grabY = e.y() - m.y; return true; }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(e, dx, dy);
        float nx = (float) (e.x() - grabX), ny = (float) (e.y() - grabY);
        int w = dragging.scaledW(minecraft), h = dragging.scaledH(minecraft);
        snapX = Math.abs(nx + w / 2f - width / 2f) < 5;
        snapY = Math.abs(ny + h / 2f - height / 2f) < 5;
        if (snapX) nx = width / 2f - w / 2f;
        if (snapY) ny = height / 2f - h / 2f;
        if (nx < 4) nx = nx < 2 ? 0 : 2;
        if (ny < 4) ny = ny < 2 ? 0 : 2;
        dragging.x = Math.max(0, Math.min(nx, width - w));
        dragging.y = Math.max(0, Math.min(ny, height - h));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (dragging != null) { dragging = null; snapX = snapY = false; Modules.save(); return true; }
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        Module m = at(mx, my);
        if (m == null) return super.mouseScrolled(mx, my, sx, sy);
        m.scale = Math.max(0.5f, Math.min(2.5f, Math.round((m.scale + (sy > 0 ? 0.1f : -0.1f)) * 10) / 10f));
        Modules.save();
        return true;
    }

    @Override
    public void onClose() {
        Modules.save();
        super.onClose();
    }

    @Override public boolean isPauseScreen() { return false; }
}
