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
    protected long openedAt = System.currentTimeMillis();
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

    // ---------------------------------------------------------------- the bar along the top, shared by the menu and the wardrobe
    protected static final String[] TABS = {"Features", "Move things", "Wardrobe", "Setups", "Keys"};
    private static final String[] TAB_ICONS = {"features", "move", "wardrobe", "setups", "keystrokes"};
    public static final int WIDE = 616;
    private static long barSeen;
    /** Coming from another Flower screen, the bar is already there and stays put. */
    private final boolean barStays = System.currentTimeMillis() - barSeen < 400;
    protected int left() { return (W - WIDE) / 2; }
    protected int top() { return Math.max(9, (H - 342) / 2); }
    protected void tab(int k) {}

    protected void topbar(GuiGraphics g, int mx, int my, int active) {
        int S = left(), T = top(), x = S + 34;
        barSeen = System.currentTimeMillis();
        slide(g, 0, barStays ? 0 : -T - 40, 0);
        glass(g, S, T, S + WIDE, T + 28, false);
        Art.poinsettia(g, S + 18, T + 14, 24);
        int[] xs = new int[TABS.length], ws = new int[TABS.length];
        for (int i = 0; i < TABS.length; i++) { xs[i] = x; ws[i] = A.wb(TABS[i]) + 31; x += ws[i] + 4; }
        float px = A.to("bar-x", xs[active], 20), pw = A.to("bar-w", ws[active], 20);
        g.pose().pushMatrix(); g.pose().translate(px, 0); A.px(g, 0, T + 4, Math.round(pw), T + 24, A.LIFT); A.edge(g, 0, T + 4, Math.round(pw), T + 24, 0x70FFFFFF); g.pose().popMatrix();
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            float h = A.to("bar-" + i, i == active || over(mx, my, xs[i], T + 4, ws[i], 20) ? 1 : 0, 16);
            int c = A.mix(A.SOFT, A.WHITE, h);
            A.icon(g, TAB_ICONS[i], xs[i] + 8, T + 8 - h * .8f, 12, i == active ? A.GOLD : c);
            A.b(g, TABS[i], xs[i] + 23, T + 10, c);
            hit(xs[i], T + 4, ws[i], 20, () -> { if (k != active) tab(k); });
        }
        int dx = S + WIDE - 64;
        A.go(g, "Done", dx, T + 4, 60, 20, over(mx, my, dx, T + 4, 60, 20));
        hit(dx, T + 4, 60, 20, this::leave);
        still(g);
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
        long now = System.currentTimeMillis();
        boolean world = minecraft.level != null;
        if (world) { renderBlurredBackground(g); g.fill(0, 0, width, height, A.a(0x44060C28, in(0, 250))); } // the world, blurred
        g.pose().pushMatrix();
        g.pose().scale(f, f);
        if (!world) Art.scene(g, W + 1, H + 1, mx / (float) width, my / (float) height, now);
        Art.snow(g, W, H, now, mx / (float) width);
        g.pose().popMatrix();
    }

    @Override
    public final void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        hits.clear();
        g.pose().pushMatrix();
        g.pose().scale(f, f);
        draw(g, (int) (mx / f), (int) (my / f), System.currentTimeMillis());
        bits(g);
        g.pose().popMatrix();
    }

    // loose snow: {x, y, vx, vy, size, age, life}
    private final List<float[]> bits = new ArrayList<>();
    private long bitsAt = System.nanoTime();
    /** Knocks snow off an edge, from x to x + w. */
    protected void puff(float x, float y, float w, int n) {
        for (int i = 0; i < n; i++) bits.add(new float[]{x + (float) Math.random() * w, y, ((float) Math.random() - .5f) * 80, -20 - (float) Math.random() * 60, .8f + (float) Math.random() * 1.8f, 0, .6f + (float) Math.random() * .5f});
    }
    private void bits(GuiGraphics g) {
        float dt = Math.min(.05f, (System.nanoTime() - bitsAt) / 1e9f);
        bitsAt = System.nanoTime();
        bits.removeIf(b -> (b[5] += dt) > b[6]);
        for (float[] b : bits) { b[3] += 210 * dt; b[0] += b[2] * dt; b[1] += b[3] * dt; Art.flake(g, b[0], b[1], b[4], 1 - b[5] / b[6]); }
    }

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
