package dev.flowerclient.screen;

import dev.flowerclient.ui.A;
import dev.flowerclient.ui.Art;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * Base for Flower's screens. Everything is laid out on a canvas at least 640x360 units big that is scaled
 * to the window, so the menus fit at every GUI scale instead of running off small ones.
 */
public abstract class FlowerScreen extends Screen {
    protected final Screen parent;
    protected final long openedAt = System.currentTimeMillis();
    /** Canvas size and scale (canvas units to GUI pixels). */
    protected float f = 1;
    protected int W = 640, H = 360;

    protected record Hit(int x, int y, int w, int h, Runnable run) {}
    protected final List<Hit> hits = new ArrayList<>();

    protected FlowerScreen(String title, Screen parent) { super(Component.literal(title)); this.parent = parent; }

    /** A pane of frosted glass, with or without snow on it. */
    protected void glass(GuiGraphics g, int x0, int y0, int x1, int y1, boolean snow) {
        A.glass(g, x0, y0, x1, y1, W, H, minecraft.level != null);
        if (snow) Art.cap(g, x0 + 5, x1 - 5, y0);
    }

    protected abstract void draw(GuiGraphics g, int mx, int my, long now);

    @Override
    protected void init() {
        f = Math.min(width / 640f, height / 360f);
        W = Math.round(width / f);
        H = Math.round(height / f);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        if (minecraft.level != null) { renderBlurredBackground(g); g.fill(0, 0, width, height, 0x38060C28); return; } // the world, blurred
        g.pose().pushMatrix();
        g.pose().scale(f, f);
        Art.scene(g, W + 1, H + 1);
        Art.snow(g, W, H, System.currentTimeMillis());
        g.pose().popMatrix();
    }

    @Override
    public final void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        hits.clear();
        g.pose().pushMatrix();
        g.pose().scale(f, f);
        draw(g, (int) (mx / f), (int) (my / f), System.currentTimeMillis());
        g.pose().popMatrix();
    }

    protected float in(long delay, float ms) { return A.ease((System.currentTimeMillis() - openedAt - delay) / ms); }
    protected static boolean over(int mx, int my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    protected void hit(int x, int y, int w, int h, Runnable r) { hits.add(new Hit(x, y, w, h, r)); }
    protected void click() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f)); }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        int mx = (int) (e.x() / f), my = (int) (e.y() / f);
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (over(mx, my, h.x, h.y, h.w, h.h)) { h.run.run(); click(); return true; }
        }
        return super.mouseClicked(e, twice);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
