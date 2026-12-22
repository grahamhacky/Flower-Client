package dev.flowerclient.screen;

import dev.flowerclient.ui.A;
import dev.flowerclient.ui.Bloom;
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
    protected long openedAt = System.currentTimeMillis();
    /** Canvas size and scale (canvas units to GUI pixels). */
    protected float f = 1;
    protected int W = 640, H = 360;

    protected record Hit(int x, int y, int w, int h, Runnable run) {}
    protected final List<Hit> hits = new ArrayList<>();

    protected FlowerScreen(String title, Screen parent) { super(Component.literal(title)); this.parent = parent; }

    // ---------------------------------------------------------------- the bar along the top, shared by the menu and the wardrobe
    protected static final String[] TABS = {"On my screen", "Move things", "Wardrobe"};
    public static final int WIDE = 580;
    private static long barSeen;
    /** Coming from another Flower screen, everything is already there and stays put. */
    private final boolean stays = System.currentTimeMillis() - barSeen < 400;
    protected int left() { return (W - WIDE) / 2; }
    protected int top() { return Math.max(12, (H - 326) / 2); }
    protected void tab(int k) {}

    protected void topbar(GuiGraphics g, int mx, int my, int active) {
        int S = left(), T = top(), x = S;
        if (stays) openedAt = 0;
        barSeen = System.currentTimeMillis();
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            int w = A.wb(TABS[i]);
            boolean on = i == active, o = over(mx, my, x - 6, T, w + 12, 22);
            if (on) { A.b(g, TABS[i], x, T + 7, A.GO); A.px(g, x, T + 18, x + w, T + 20, A.GO); } else A.t(g, TABS[i], x, T + 7, o ? A.WHITE : A.SOFT);
            hit(x - 6, T, w + 12, 22, () -> { if (k != active) tab(k); });
            x += w + 24;
        }
        int dx = S + WIDE - 64;
        A.go(g, "Done", dx, T, 64, 22, over(mx, my, dx, T, 64, 22));
        hit(dx, T, 64, 22, this::leave);
    }
    /** Done: all the way out, wherever this screen was opened from. */
    protected void leave() { onClose(); }

    protected abstract void draw(GuiGraphics g, int mx, int my, long now);

    @Override
    protected void init() {
        f = Math.min(width / 640f, height / 360f);
        W = Math.round(width / f);
        H = Math.round(height / f);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        boolean world = minecraft.level != null;
        if (world) { renderBlurredBackground(g); g.fill(0, 0, width, height, A.a(0xB008080B, stays ? 1 : in(0, 200))); } // the world, blurred and dark
        else { g.fill(0, 0, width, height, A.BG); flower(g); }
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

    /** The flower, where there's no world to look at. */
    protected void flower(GuiGraphics g) { Bloom.behind(g); }
    /** Knocks characters off an edge, from x to x + w. */
    protected void puff(float x, float y, float w, int n) { Bloom.puff(x * f, y * f, w * f, n); }

    /** Moves everything drawn until {@link #still} by an amount that shrinks to nothing as the screen opens. */
    protected void slide(GuiGraphics g, float dx, float dy, long delay) { float k = 1 - in(delay, 420); g.pose().pushMatrix(); g.pose().translate(dx * k, dy * k); }
    protected void still(GuiGraphics g) { g.pose().popMatrix(); }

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
