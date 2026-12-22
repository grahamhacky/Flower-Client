package dev.flowerclient.cosmetics;

import dev.flowerclient.screen.FlowerScreen;
import dev.flowerclient.ui.A;
import dev.flowerclient.ui.Art;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** The wardrobe (K): capes, halos, trails and nametags, tried on your own turning player before you wear them. */
public class CosmeticsScreen extends FlowerScreen {
    /** Read by the GUI entity mixin: extra turn applied to the preview while it's drawn. */
    public static volatile boolean spinActive;
    public static volatile float spinYaw;

    private int cat, sel;
    private float yaw = (float) Math.PI * 0.85f;
    private long lastFrame = Cosmetics.now(), lastDrag;

    public CosmeticsScreen(Screen parent) { super("Wardrobe", parent); pick(0); }

    @Override protected void tab(int k) {
        if (k == 1) { minecraft.setScreen(new dev.flowerclient.screen.HudEditorScreen(this)); return; }
        dev.flowerclient.screen.FlowerMenuScreen m = parent instanceof dev.flowerclient.screen.FlowerMenuScreen p ? p : new dev.flowerclient.screen.FlowerMenuScreen(parent);
        minecraft.setScreen(m); m.open(k);
    }

    private List<Cosmetics.Item> items() { return Cosmetics.CATEGORIES.get(cat).items(); }
    private String catId() { return Cosmetics.CATEGORIES.get(cat).id(); }

    private void pick(int c) {
        cat = Math.floorMod(c, Cosmetics.CATEGORIES.size());
        String eq = Cosmetics.mine().get(catId());
        sel = 0;
        for (int i = 0; i < items().size(); i++) if (items().get(i).id().equals(eq)) sel = i;
        tryOn();
    }
    private void tryOn() { Cosmetics.setPreview(Cosmetics.mine().with(catId(), items().get(sel).id())); }
    private void wear() { Cosmetics.equip(catId(), items().get(sel).id()); tryOn(); }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, long now) {
        int L = (W - 580) / 2, T = top(), y = T + 64, bottom = T + 322;
        topbar(g, mx, my, 2);
        slide(g, 0, H, 0);
        glass(g, left(), T + 37, left() + WIDE, T + 342, true);

        A.box(g, L, y, L + 130, y + 90, "What", A.DEEP);
        g.pose().pushMatrix(); g.pose().translate(0, A.to("ward-y", y + 9 + cat * 18, 18)); A.px(g, L + 5, 0, L + 125, 17, A.LIFT); g.pose().popMatrix();
        for (int i = 0; i < Cosmetics.CATEGORIES.size(); i++) {
            Cosmetics.Category c = Cosmetics.CATEGORIES.get(i);
            int ry = y + 9 + i * 18;
            boolean on = i == cat;
            float h = A.to("ward-" + i, !on && over(mx, my, L + 5, ry, 120, 17) ? 1 : 0, 18);
            if (h > .02f) A.px(g, L + 5, ry, L + 125, ry + 17, A.a(A.HOVER, h));
            A.t(g, c.name(), L + 10, ry + 5, A.WHITE);
            A.tr(g, name(c, Cosmetics.mine().get(c.id())), L + 120, ry + 5, A.SOFT);
            final int k = i;
            hit(L + 5, ry, 120, 17, () -> pick(k));
        }
        if (minecraft.level == null) Art.poinsettia(g, L + 64, y + 176, 84);

        // the player
        int x0 = L + 143, x1 = L + 353, cx = (x0 + x1) / 2;
        A.box(g, x0, y, x1, bottom, "You", A.DEEP);
        long t = Cosmetics.now();
        float dt = Math.min(0.1f, (t - lastFrame) / 1000f);
        lastFrame = t;
        if (t - lastDrag > 2500) yaw += dt * 0.9f;
        String who = minecraft.player != null ? minecraft.player.getName().getString() : minecraft.getUser().getName();
        Component tag = NameStyles.apply(Cosmetics.previewOrMine().tag(), who);
        Component shown = tag != null ? tag : Component.literal(who);
        g.drawString(font, shown, cx - font.width(shown) / 2, y + 14, 0xFFFFFFFF, true);
        if (minecraft.player != null) {
            spinYaw = yaw; spinActive = true;
            int up = Math.round(H * (1 - in(0, 420)) * f);
            try { // the entity renderer takes window coordinates, so undo the canvas scale here
                InventoryScreen.renderEntityInInventoryFollowsMouse(g, Math.round((x0 + 4) * f), Math.round((y + 28) * f) + up, Math.round((x1 - 4) * f), Math.round((bottom - 26) * f) + up, Math.round(82 * f), 0.0625f, mx * f, my * f, minecraft.player);
            } finally { spinActive = false; }
            A.t(g, "Drag to turn", cx - A.w("Drag to turn") / 2, bottom - 16, A.SOFT);
        } else {
            for (String[] s : new String[][]{{"Join a world to see", "0"}, {"it on your player", "12"}}) A.t(g, s[0], cx - A.w(s[0]) / 2, (y + bottom) / 2 - 8 + Integer.parseInt(s[1]), A.SOFT);
        }
        if (cat == 1 || cat == 2) { String s = "Seen in third person (F5)"; A.t(g, s, cx - A.w(s) / 2, bottom - 28, A.SOFT); }

        // items
        int ix = L + 366, r = L + 580;
        A.box(g, ix, y, r, bottom, Cosmetics.CATEGORIES.get(cat).name(), A.DEEP);
        String eq = Cosmetics.mine().get(catId());
        if (sel >= 0 && sel < items().size()) { g.pose().pushMatrix(); g.pose().translate(0, A.to("item-y", y + 9 + sel * 29, 18)); A.px(g, ix + 5, 0, r - 5, 27, A.LIFT); g.pose().popMatrix(); }
        for (int i = 0; i < items().size(); i++) {
            Cosmetics.Item it = items().get(i);
            int ry = y + 9 + i * 29;
            boolean on = i == sel, worn = it.id().equals(eq);
            float h = A.to("item-" + i, !on && over(mx, my, ix + 5, ry, r - ix - 10, 27) ? 1 : 0, 18);
            if (h > .02f) A.px(g, ix + 5, ry, r - 5, ry + 27, A.a(A.HOVER, h));
            A.b(g, it.name(), ix + 11, ry + 4, A.WHITE);
            String rare = it.rarity() == null ? "Take it off" : it.rarity().label.charAt(0) + it.rarity().label.substring(1).toLowerCase();
            A.t(g, rare, ix + 11, ry + 16, A.SOFT);
            A.tr(g, worn ? "wearing" : on ? "trying on" : "", r - 11, ry + 9, A.GOLD);
            final int k = i;
            hit(ix + 5, ry, r - ix - 10, 27, () -> { sel = k; wear(); puff(ix + 5, ry, r - ix - 10, 14); });
        }
        A.t(g, "Click something to wear it. Everything here is free.", L, bottom + 7, A.SOFT);
        still(g);
    }

    private static String name(Cosmetics.Category c, String id) { for (Cosmetics.Item i : c.items()) if (i.id().equals(id)) return i.name(); return "None"; }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        int L = (W - 580) / 2; double x = e.x() / f;
        if (x > L + 143 && x < L + 353) { yaw += (float) dx * 0.03f; lastDrag = Cosmetics.now(); return true; }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        switch (e.key()) {
            case 262, 258 -> { pick(cat + 1); return true; }
            case 263 -> { pick(cat - 1); return true; }
            case 264 -> { sel = Math.floorMod(sel + 1, items().size()); tryOn(); return true; }
            case 265 -> { sel = Math.floorMod(sel - 1, items().size()); tryOn(); return true; }
            case 257, 335, 32 -> { wear(); click(); return true; }
            case 75 -> { onClose(); return true; }
            default -> { return super.keyPressed(e); }
        }
    }

    @Override public void removed() { Cosmetics.setPreview(null); super.removed(); }
}
