package dev.flowerclient.cosmetics;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The Flower wardrobe: categories on the left, your real player model (with your skin and the
 * cape you're trying on) in the middle, items on the right. Version-specific screens only bridge
 * the render signature and the entity preview call.
 */
public class CosmeticsScreen extends Screen {
    private static final int BG = 0xE60B0A0D, BONE = 0xFFF4EEFF, MAUVE = 0xFFC9B8E8, DIM = 0xFF8676A6,
        FAINT = 0xFF3B2D55, ROSE = 0xFFB57BFF, GOLDC = 0xFFFFD43A;

    /** Read by the GUI entity mixin: extra spin applied to the preview model while it is drawn. */
    public static volatile boolean spinActive;
    public static volatile float spinYaw;

    private float yaw = (float) Math.PI * 0.85f;
    private long lastFrame = Cosmetics.now(), lastDrag;

    protected final Screen parent;
    private int cat, sel;
    private long openedAt = Cosmetics.now(), catAt = openedAt;
    private float barY = -1, selY = -1;
    private final float[] hover = new float[8];

    public CosmeticsScreen(Screen parent) {
        super(Component.literal("Cosmetics"));
        this.parent = parent;
        selectCategory(0);
    }

    protected void drawEntity(GuiGraphics g, int x0, int y0, int x1, int y1, int size, int mx, int my) {
        if (minecraft.player != null)
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, size, 0.0625f, mx, my, minecraft.player);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) { drawBackground(g); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        draw(g, mx, my);
    }

    // ------------------------------------------------------------------ layout

    private int left() { return Math.max(14, width / 18); }
    private int rightW() { return Math.min(200, Math.max(170, width * 3 / 10)); }
    private int rightX() { return width - left() - rightW(); }
    private int catY(int i) { return 104 + i * 20; }
    private int itemY(int i) { return 84 + i * 22; }
    private List<Cosmetics.Item> items() { return Cosmetics.CATEGORIES.get(cat).items(); }

    private void selectCategory(int c) {
        cat = Math.floorMod(c, Cosmetics.CATEGORIES.size());
        catAt = Cosmetics.now();
        String eq = Cosmetics.mine().get(Cosmetics.CATEGORIES.get(cat).id());
        sel = 0;
        List<Cosmetics.Item> it = items();
        for (int i = 0; i < it.size(); i++) if (it.get(i).id().equals(eq)) sel = i;
        updatePreview();
    }

    private void updatePreview() {
        Cosmetics.setPreview(Cosmetics.mine().with(Cosmetics.CATEGORIES.get(cat).id(), items().get(sel).id()));
    }

    private void equipSelected() {
        Cosmetics.equip(Cosmetics.CATEGORIES.get(cat).id(), items().get(sel).id());
        updatePreview();
    }

    // ------------------------------------------------------------------ drawing

    protected void drawBackground(GuiGraphics g) {
        if (minecraft.level == null) {
            dev.flowerclient.ui.EndScene.SHARED.draw(g, width, height, Cosmetics.now());
            g.fill(0, 0, width, height, 0x55060310);
        } else {
            g.fill(0, 0, width, height, 0xB0080512);
        }
        long now = Cosmetics.now();
        for (int i = 0; i < 90; i++) {
            double h1 = hash(i, 1), h2 = hash(i, 2), h3 = hash(i, 3);
            int x = (int) (h1 * width), y = (int) (h2 * height);
            double tw = 0.5 + 0.5 * Math.sin(now / 900.0 + h3 * 40);
            if (tw < 0.25) continue;
            g.drawString(font, h3 > 0.85 ? "+" : ".", x, y, alpha(0xFFC9A8FF, 0.18 + tw * 0.32), false);
        }
    }

    protected void draw(GuiGraphics g, int mx, int my) {
        long now = Cosmetics.now();
        float in = ease(Math.min(1f, (now - openedAt) / 420f));
        float catIn = ease(Math.min(1f, (now - catAt) / 300f));
        int L = left(), slide = (int) ((1 - in) * 14);

        // ---- left column
        g.drawString(font, minecraft.player == null ? "← back to menu   [esc]" : "← back to game   [esc]", L - slide, 14, alpha(DIM, in), false);
        g.drawString(font, "W A R D R O B E", L - slide, 38, alpha(DIM, in), false);
        g.fill(L + 92 - slide, 42, L + 150 - slide, 43, alpha(FAINT, in));
        g.pose().pushMatrix();
        g.pose().translate(L - slide, 52);
        g.pose().scale(2.6f, 2.6f);
        g.drawString(font, "Cosmetics", 0, 0, alpha(BONE, in), false);
        g.drawString(font, ".", font.width("Cosmetics"), 0, alpha(ROSE, in), false);
        g.pose().popMatrix();
        int total = 0;
        for (Cosmetics.Category c : Cosmetics.CATEGORIES) total += c.items().size() - (c.items().contains(Cosmetics.NONE) ? 1 : 0);
        g.drawString(font, total + " items · all unlocked", L - slide, 80, alpha(DIM, in), false);

        int colW = Math.min(150, rightX() / 2 - L);
        float targetBar = catY(cat);
        barY = barY < 0 ? targetBar : barY + (targetBar - barY) * 0.25f;
        for (int i = 0; i < Cosmetics.CATEGORIES.size(); i++) {
            Cosmetics.Category c = Cosmetics.CATEGORIES.get(i);
            int y = catY(i);
            boolean on = i == cat;
            boolean hov = mx >= L && mx < L + colW && my >= y - 5 && my < y + 13;
            int dx = on ? 6 : hov ? 3 : 0;
            g.drawString(font, String.format("%02d", i + 1), L - slide, y, alpha(on ? ROSE : DIM, in), false);
            g.drawString(font, c.name(), L + 18 + dx - slide, y, alpha(on ? BONE : hov ? 0xFFD9CFD6 : MAUVE, in), false);
            String eqName = nameOf(c, Cosmetics.mine().get(c.id()));
            if (18 + 6 + font.width(c.name()) + 8 + font.width(eqName) <= colW)
                g.drawString(font, eqName, L + colW - font.width(eqName) - slide, y, alpha(FAINT | 0xFF000000, in), false);
            g.fill(L - slide, y + 12, L + colW - slide, y + 13, alpha(0xFF221E26, in));
        }
        g.fill(L - slide, (int) barY + 12, L + colW - slide, (int) barY + 13, alpha(ROSE, in));

        // ---- player in the middle
        int midL = L + colW, midR = rightX();
        int cx = (midL + midR) / 2;
        int boxTop = 40, boxBot = height - 46;
        int size = Math.max(30, (int) ((boxBot - boxTop) * 0.36f));
        // podium
        int podW = Math.min(110, (midR - midL) - 20);
        g.fill(cx - podW / 2, boxBot - 2, cx + podW / 2, boxBot - 1, alpha(ROSE, in * 0.9f));
        g.fill(cx - podW / 2 + 10, boxBot + 2, cx + podW / 2 - 10, boxBot + 3, alpha(FAINT, in));
        long t = Cosmetics.now();
        float dt = Math.min(0.1f, (t - lastFrame) / 1000f);
        lastFrame = t;
        if (t - lastDrag > 2500) yaw += dt * 0.9f;   // slow turntable so capes are visible
        spinYaw = yaw;
        spinActive = true;
        try {
            drawEntity(g, cx - podW / 2, boxTop, cx + podW / 2, boxBot, size, mx, my);
        } finally {
            spinActive = false;
        }
        if (minecraft.player == null) {
            String a = "3D preview", b = "shows in a world";
            g.drawString(font, a, cx - font.width(a) / 2, (boxTop + boxBot) / 2 - 10, alpha(MAUVE, in), false);
            g.drawString(font, b, cx - font.width(b) / 2, (boxTop + boxBot) / 2 + 2, alpha(DIM, in), false);
        }
        // styled nametag preview + hints for the effects that only exist in the world
        Cosmetics.Loadout pv = minecraft.player == null ? Cosmetics.previewOrMine() : Cosmetics.of(minecraft.player.getUUID());
        String playerName = minecraft.player != null ? minecraft.player.getName().getString() : minecraft.getUser().getName();
        Component tag = NameStyles.apply(pv.tag(), playerName);
        Component shown = tag != null ? tag : Component.literal(playerName);
        int tw = font.width(shown);
        g.fill(cx - tw / 2 - 4, 22, cx + tw / 2 + 4, 34, 0x99000000);
        g.drawString(font, shown, cx - tw / 2, 24, 0xFFFFFFFF, false);
        String fx = fxLine(pv);
        if (!fx.isEmpty()) g.drawString(font, fx, cx - font.width(fx) / 2, boxBot + 8, alpha(DIM, in), false);

        // ---- right column
        int R = rightX(), RW = rightW(), rs = (int) ((1 - catIn) * 10);
        Cosmetics.Category c = Cosmetics.CATEGORIES.get(cat);
        String head = String.format("%02d / %s", cat + 1, c.name().toUpperCase());
        g.drawString(font, head, R, 38, alpha(DIM, in), false);
        g.fill(R + font.width(head) + 6, 42, R + RW, 43, alpha(FAINT, in));
        g.pose().pushMatrix();
        g.pose().translate(R + rs, 52);
        g.pose().scale(2.0f, 2.0f);
        g.drawString(font, c.name(), 0, 0, alpha(BONE, in * catIn), false);
        g.pose().popMatrix();

        List<Cosmetics.Item> it = items();
        String equipped = Cosmetics.mine().get(c.id());
        float targetSel = itemY(sel);
        selY = selY < 0 ? targetSel : selY + (targetSel - selY) * 0.3f;
        g.fill(R, (int) selY - 4, R + RW, (int) selY + 18, alpha(0x40B57BFF, in * catIn));
        g.fill(R, (int) selY - 4, R + 1, (int) selY + 18, alpha(ROSE, in * catIn));
        for (int i = 0; i < it.size(); i++) {
            Cosmetics.Item item = it.get(i);
            int y = itemY(i);
            float a = in * ease(clamp((now - catAt - i * 45) / 260f));
            int off = (int) ((1 - a) * 8);
            boolean hov = mx >= R && mx < R + RW && my >= y - 4 && my < y + 18;
            hover[i] += ((hov ? 1f : 0f) - hover[i]) * 0.3f;
            if (hover[i] > 0.02f) g.fill(R, y - 4, R + RW, y + 18, alpha(0x22FFFFFF, hover[i] * a));
            g.drawString(font, item.glyph(), R + 8 + off, y + 3, alpha(item.glyphColor(), a), false);
            g.drawString(font, item.name(), R + 44 + off, y, alpha(BONE, a), false);
            if (item.rarity() != null) {
                g.pose().pushMatrix();
                g.pose().translate(R + 44 + off, y + 10);
                g.pose().scale(0.7f, 0.7f);
                g.drawString(font, item.rarity().label, 0, 0, alpha(item.rarity().color, a), false);
                g.pose().popMatrix();
            }
            boolean isEq = item.id().equals(equipped);
            String st = isEq ? "equipped" : i == sel ? "trying on" : "equip";
            int sc = isEq ? ROSE : i == sel ? GOLDC : DIM;
            g.drawString(font, st, R + RW - 8 - font.width(st), y, alpha(sc, a), false);
            g.fill(R, y + 18, R + RW, y + 19, alpha(0xFF1A171D, a));
        }

        // ---- footer
        String hint = "drag to spin \u00B7 click to equip · ← → categories · ↑ ↓ items · enter to equip";
        g.drawString(font, hint, width / 2 - font.width(hint) / 2, height - 16, alpha(FAINT | 0xFF000000, in), false);
    }

    private static String fxLine(Cosmetics.Loadout l) {
        StringBuilder b = new StringBuilder();
        if (!"none".equals(l.halo())) b.append(nameOf(Cosmetics.CATEGORIES.get(1), l.halo()));
        if (!"none".equals(l.trail())) { if (b.length() > 0) b.append(" + "); b.append(nameOf(Cosmetics.CATEGORIES.get(2), l.trail())).append(" trail"); }
        if (b.length() == 0) return "";
        return b.append(" · press F5 in-game to see them").toString();
    }

    private static String nameOf(Cosmetics.Category c, String id) {
        for (Cosmetics.Item i : c.items()) if (i.id().equals(id)) return i.name();
        return "None";
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        double mx = e.x(), my = e.y();
        int L = left();
        if (my < 26 && mx < L + 140) { onClose(); return true; }
        int colW = Math.min(150, rightX() / 2 - L);
        for (int i = 0; i < Cosmetics.CATEGORIES.size(); i++) {
            int y = catY(i);
            if (mx >= L && mx < L + colW && my >= y - 5 && my < y + 13) { selectCategory(i); return true; }
        }
        int R = rightX(), RW = rightW();
        for (int i = 0; i < items().size(); i++) {
            int y = itemY(i);
            if (mx >= R && mx < R + RW && my >= y - 4 && my < y + 18) { sel = i; equipSelected(); return true; }
        }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        int colW = Math.min(150, rightX() / 2 - left());
        if (e.x() > left() + colW && e.x() < rightX()) {
            yaw += (float) dx * 0.03f;
            lastDrag = Cosmetics.now();
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        switch (e.key()) {
            case 262 -> { selectCategory(cat + 1); return true; }            // right
            case 263 -> { selectCategory(cat - 1); return true; }            // left
            case 264 -> { sel = Math.floorMod(sel + 1, items().size()); updatePreview(); return true; } // down
            case 265 -> { sel = Math.floorMod(sel - 1, items().size()); updatePreview(); return true; } // up
            case 257, 335 -> { equipSelected(); return true; }                // enter
            default -> { return super.keyPressed(e); }
        }
    }

    @Override
    public void removed() {
        Cosmetics.setPreview(null);
        super.removed();
    }

    @Override
    public void onClose() {
        Cosmetics.setPreview(null);
        if (parent != null) minecraft.setScreen(parent);
        else super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------ helpers

    private static float ease(float t) { return 1 - (float) Math.pow(1 - t, 3); }
    private static float clamp(float t) { return t < 0 ? 0 : t > 1 ? 1 : t; }
    private static double hash(int x, int y) { double s = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453; return s - Math.floor(s); }
    private static String spaced(String s) { return String.join(" ", s.split("")); }

    private static int alpha(int argb, double mul) {
        int a = (int) (((argb >>> 24) & 255) * Math.max(0, Math.min(1, mul)));
        return (a << 24) | (argb & 0xFFFFFF);
    }
}
