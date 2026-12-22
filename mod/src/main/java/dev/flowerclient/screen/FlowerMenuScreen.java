package dev.flowerclient.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.hud.Module;
import dev.flowerclient.hud.Modules;
import dev.flowerclient.ui.A;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.function.Consumer;

/**
 * The Flower menu (Right Shift), one page: the five things on the left, each with its switch, and on the right what
 * the picked one looks like with everything that can be changed about it.
 */
public class FlowerMenuScreen extends FlowerScreen {
    private static final int LW = 262, RH = 25;
    private static int sel;

    private Module binding;
    private Consumer<Float> dragging;
    private int dragX, dragW, lastX;

    public FlowerMenuScreen(Screen parent) { super("Flower", parent); Modules.sawMenu(); }

    @Override protected void tab(int k) { minecraft.setScreen(k == 1 ? new HudEditorScreen(this) : new CosmeticsScreen(this)); }
    private Module picked() { return Modules.ALL.get(sel); }
    private void toggle(Module m) { m.setEnabled(!m.enabled); Modules.save(); }
    static String keyName(int k) { return k <= 0 ? "None" : InputConstants.Type.KEYSYM.getOrCreate(k).getDisplayName().getString(); }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, long now) {
        int L = left(), T = top(), y = T + 34;
        topbar(g, mx, my, 0);
        slide(g, 0, 14, 0);
        for (int i = 0; i < Modules.ALL.size(); i++) {
            Module m = Modules.ALL.get(i);
            int ry = y + i * 47; final int k = i;
            boolean o = over(mx, my, L, ry, LW, 43), so = o && mx >= L + LW - 46;
            A.px(g, L, ry, L + LW, ry + 43, i == sel || o ? A.LIFT : A.PANEL);
            float on = A.to("menu-" + i, i == sel ? 1 : 0, 22);
            A.px(g, L, ry, L + Math.round(3 * on), ry + 43, A.GO);
            A.b(g, m.name, L + 14, ry + 10, m.enabled ? A.WHITE : A.SOFT);
            A.t(g, shortly(m), L + 14, ry + 24, A.SOFT);
            A.sw(g, L + LW - 12, ry + 10, m.enabled, so);
            hit(L, ry, LW, 43, () -> { sel = k; binding = null; });
            hit(L + LW - 46, ry, 46, 43, () -> { sel = k; toggle(m); });
        }
        settings(g, picked(), L + LW + 8, y, L + WIDE, mx, my, now);
        A.t(g, "Click [on] or [off] to switch something. Click its name to change how it looks.", L, y + 285, A.SOFT);
        still(g);
    }
    /** The first few words, so they fit under the name. */
    private static String shortly(Module m) { return switch (m.id) { case "effects" -> "How long your potions last"; case "cps" -> "How fast you click"; case "clock" -> "The real time"; case "ping" -> "Your delay to the server"; default -> "Where you are in the world"; }; }

    private void settings(GuiGraphics g, Module m, int x, int y, int r, int mx, int my, long now) {
        A.px(g, x, y, r, y + 278, A.PANEL);
        A.px(g, x + 8, y + 8, r - 8, y + 88, A.DARK);
        Module.sample = true;
        try {
            float w = m.w(minecraft), h = m.h(minecraft), k = Math.min(1.7f, Math.min(68 / h, (r - x - 40) / w));
            g.pose().pushMatrix(); g.pose().translate((x + r) / 2f - w * k / 2, y + 48 - h * k / 2); g.pose().scale(k, k);
            m.drawAt(g, minecraft, 0, 0, now);
            g.pose().popMatrix();
        } finally { Module.sample = false; }

        int ry = y + 96, e = r - 14, a = x + 14;
        label(g, "Color", a, ry);
        for (int i = 0; i < A.SWATCHES.length; i++) {
            int sx = e - (A.SWATCHES.length - i) * 20 + 4, c = A.SWATCHES[i];
            if (c == m.color) A.ring(g, sx, ry + 5, sx + 14, ry + 19, A.WHITE);
            A.px(g, sx + 1, ry + 6, sx + 13, ry + 18, c);
            hit(sx - 3, ry, 20, RH, () -> { m.color = c; m.changed(); Modules.save(); });
        }
        slider(g, "Size", a, e, ry + RH, m.scale, .5f, 2.5f, .1f, v -> m.scale = v);
        slider(g, "Background", a, e, ry + RH * 2, m.back / 100f, 0, 1, .04f, v -> m.back = Math.round(v * 100));
        row(g, "Minecraft's font", x, r, ry + RH * 3, mx, my, () -> { m.mono = !m.mono; Modules.save(); });
        A.sw(g, e, ry + RH * 3 + 8, !m.mono, false);
        row(g, "On and off key", x, r, ry + RH * 4, mx, my, () -> binding = binding == m ? null : m);
        String s = binding == m ? "Press a key" : keyName(m.key);
        A.b(g, s, e - A.wb(s), ry + RH * 4 + 8, binding == m ? A.GO : A.WHITE);
        int by = y + 278 - 32, bw = (r - x - 24) / 2;
        String t = m.enabled ? "Turn off" : "Turn on";
        if (m.enabled) A.button(g, t, x + 8, by, bw, 24, over(mx, my, x + 8, by, bw, 24)); else A.go(g, t, x + 8, by, bw, 24, over(mx, my, x + 8, by, bw, 24));
        hit(x + 8, by, bw, 24, () -> toggle(m));
        A.button(g, "Start over", x + 16 + bw, by, bw, 24, over(mx, my, x + 16 + bw, by, bw, 24));
        hit(x + 16 + bw, by, bw, 24, () -> { m.resetLook(); m.placed = false; Modules.save(); });
    }
    private void label(GuiGraphics g, String s, int x, int y) { A.b(g, s, x, y + 8, A.WHITE); }
    private void row(GuiGraphics g, String s, int x, int r, int y, int mx, int my, Runnable run) {
        if (over(mx, my, x + 8, y, r - x - 16, RH)) A.px(g, x + 8, y, r - 8, y + RH - 1, A.LIFT);
        label(g, s, x + 14, y);
        hit(x + 8, y, r - x - 16, RH, run);
    }
    private void slider(GuiGraphics g, String s, int x, int r, int y, float v, float min, float max, float step, Consumer<Float> set) {
        label(g, s, x, y);
        int bw = 118, bx = r - bw - 40, kx = bx + Math.round((bw - 4) * Math.max(0, Math.min(1, (v - min) / (max - min))));
        A.px(g, bx, y + 9, bx + bw, y + 15, A.DARK); A.px(g, bx, y + 9, kx, y + 15, A.GO); A.px(g, kx, y + 5, kx + 4, y + 19, A.WHITE);
        A.tr(g, Math.round(v * 100) + "%", r, y + 8, A.WHITE);
        hit(bx - 4, y, bw + 8, RH, () -> {
            dragX = bx; dragW = bw;
            dragging = k -> set.accept(Math.max(min, Math.min(max, Math.round((min + k * (max - min)) / step) * step)));
            dragging.accept(Math.max(0f, Math.min(1f, (lastX - bx) / (float) bw)));
        });
    }

    // ================================================================ input

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) { lastX = (int) (e.x() / f); return super.mouseClicked(e, twice); }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(e, dx, dy);
        dragging.accept(Math.max(0f, Math.min(1f, ((float) e.x() / f - dragX) / dragW)));
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) {
        if (dragging == null) return super.mouseReleased(e);
        dragging = null; Modules.save();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key(), n = Modules.ALL.size();
        if (binding != null) {
            if (k == 259 || k == 261) binding.key = 0; else if (k != 256) binding.key = k;
            binding = null; Modules.save();
            return true;
        }
        switch (k) {
            case 344 -> onClose();
            case 264, 258 -> sel = (sel + 1) % n;
            case 265 -> sel = (sel + n - 1) % n;
            case 257, 335, 32 -> { click(); toggle(picked()); }
            default -> { return super.keyPressed(e); }
        }
        return true;
    }

    /** For the CI game test. */
    public static void pickForTest(String id) { sel = Modules.ALL.indexOf(Modules.get(id)); }

    @Override public void removed() { Modules.save(); super.removed(); }
}
