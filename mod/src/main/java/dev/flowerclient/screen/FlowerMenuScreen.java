package dev.flowerclient.screen;

import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.hud.Module;
import dev.flowerclient.hud.Modules;
import dev.flowerclient.ui.Ench;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * The Flower menu (Right Shift), laid out like the creative inventory: category tabs on top, every
 * module as an item in a slot (glinting when it's on), and an enchanting-table style panel on the right
 * with the selected module's settings.
 */
public class FlowerMenuScreen extends FlowerScreen {
    private static final int COLS = 9, ROWS = 4, GRID_W = COLS * 18, PAD = 8;
    private static final int PANEL_W = GRID_W + PAD * 2, DETAIL_W = 150;
    private static final int PANEL_H = 22 + ROWS * 18 + PAD * 2 + 40;

    private record Tab(String name, Item icon, Module.Category cat) {}
    private static final Tab[] TABS = {
        new Tab("All modules", Items.NETHER_STAR, null),
        new Tab("HUD", Items.COMPASS, Module.Category.HUD),
        new Tab("PvP", Items.DIAMOND_SWORD, Module.Category.PVP),
        new Tab("World", Items.GRASS_BLOCK, Module.Category.WORLD),
        new Tab("Utility", Items.REDSTONE, Module.Category.UTILITY)
    };

    private static int tab = 0;
    private Module selected;
    private record Act(int x, int y, int w, int h, Runnable run) {}
    private final List<Act> acts = new ArrayList<>();

    public FlowerMenuScreen(Screen parent) { super("Flower", parent); }

    private int left() { return width / 2 - (PANEL_W + 6 + DETAIL_W) / 2; }
    private int top() { return Math.max(30, height / 2 - PANEL_H / 2 - 10); }
    private int gridX() { return left() + PAD; }
    private int gridY() { return top() + 22; }

    private List<Module> shown() {
        List<Module> out = new ArrayList<>();
        for (Module m : Modules.ALL) if (TABS[tab].cat == null || m.category == TABS[tab].cat) out.add(m);
        return out;
    }

    @Override
    protected void init() {
        if (selected == null && !Modules.ALL.isEmpty()) selected = Modules.ALL.get(0);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        super.renderBackground(g, mx, my, delta);
        if (minecraft.level == null) g.fill(0, 0, width, height, 0x99050310); // calm the End down behind the panels
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        long now = now();
        acts.clear();
        float a = in(0, 350);
        int L = left(), T = top() + (int) ((1 - a) * 8);

        // header
        Ench.text(g, font, "Flower Mods", L, T - 24, 1.5f, Ench.a(0xFFFFFFFF, a), true);
        long on = Modules.ALL.stream().filter(m -> m.enabled).count();
        String sub = on + " of " + Modules.ALL.size() + " on";
        g.drawString(font, sub, L + PANEL_W + 6 + DETAIL_W - font.width(sub), T - 20, Ench.a(Ench.MUTED, a), true);

        // tabs
        for (int i = 0; i < TABS.length; i++) {
            int tx = L + i * 30, ty = T - 2, tw = 28;
            boolean sel = i == tab, over = mx >= tx && mx < tx + tw && my >= ty - 4 && my < ty + 22;
            int lift = sel ? 4 : over ? 2 : 0;
            Ench.slab(g, tx, ty - lift, tx + tw, ty + 24, a, sel ? 0xFF1C1430 : 0xFF0E0A16);
            g.renderItem(new ItemStack(TABS[i].icon), tx + 6, ty + 2 - lift);
            final int idx = i;
            acts.add(new Act(tx, ty - 4, tw, 24, () -> { tab = idx; click(); }));
            if (over && !sel) tip(g, mx, my, List.of(Component.literal(TABS[i].name)));
        }

        // main panel
        Ench.slab(g, L, T + 20, L + PANEL_W, T + 20 + PANEL_H, a, 0xFF1C1430);
        g.drawString(font, TABS[tab].name, L + PAD, T + 26, Ench.a(0xFFD7C6F7, a), false);
        List<Module> list = shown();
        Module hovered = null;
        for (int i = 0; i < COLS * ROWS; i++) {
            int sx = gridX() + (i % COLS) * 18, sy = gridY() + 16 + (i / COLS) * 18 + (int) ((1 - a) * 8);
            boolean over = mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18;
            Module m = i < list.size() ? list.get(i) : null;
            Ench.slot(g, sx, sy, over && m != null, a);
            if (m == null) continue;
            if (m == selected) {
                g.fill(sx - 1, sy - 1, sx + 19, sy, Ench.GOLD); g.fill(sx - 1, sy + 18, sx + 19, sy + 19, Ench.GOLD);
                g.fill(sx - 1, sy, sx, sy + 18, Ench.GOLD); g.fill(sx + 18, sy, sx + 19, sy + 18, Ench.GOLD);
            }
            ItemStack st = m.icon();
            if (m.enabled) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            g.renderItem(st, sx + 1, sy + 1);
            if (!m.enabled) g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x70100818);
            g.fill(sx + 13, sy + 13, sx + 16, sy + 16, m.enabled ? Ench.XP : 0xFF3A2C52);
            if (over) hovered = m;
            acts.add(new Act(sx, sy, 18, 18, () -> { selected = m; m.setEnabled(!m.enabled); Modules.save(); click(); }));
        }
        // scroll-bar look, like the creative inventory
        int sbx = L + PANEL_W - 6;
        g.fill(sbx - 1, gridY() + 15, sbx + 4, gridY() + 16 + ROWS * 18 + 1, Ench.a(0xFF050308, a));
        g.fill(sbx, gridY() + 16, sbx + 3, gridY() + 31, Ench.a(0xFF8E80AA, a));

        // bottom row of the main panel: actions
        int by = T + 20 + PANEL_H - 24;
        button(g, L + PAD, by, 78, 18, "Edit HUD", mx, my, a, now, () -> minecraft.setScreen(new HudEditorScreen(this)));
        button(g, L + PAD + 82, by, GRID_W - 82, 18, "Wardrobe", mx, my, a, now, () -> minecraft.setScreen(new CosmeticsScreen(this)));

        // detail panel
        detail(g, L + PANEL_W + 6, T + 20, mx, my, a, now);

        // done
        int dw = 100, dx = width / 2 - dw / 2, dy = T + 20 + PANEL_H + 10;
        button(g, dx, dy, dw, 20, "Done", mx, my, a, now, this::onClose);

        if (hovered != null) {
            tip(g, mx, my, List.of(
                Component.literal(hovered.name).withColor(hovered.enabled ? 0x55FFFF : 0xFFFFFF),
                Component.literal(hovered.category.label).withColor(0x5555FF),
                Component.literal(hovered.enabled ? "On  -  click to turn off" : "Off  -  click to turn on").withColor(0xAAAAAA)));
        }
    }

    private void detail(GuiGraphics g, int x, int y, int mx, int my, float a, long now) {
        int h = PANEL_H;
        Ench.slab(g, x, y, x + DETAIL_W, y + h, a, 0xFF1C1430);
        Module m = selected;
        if (m == null) return;
        // the "enchanting table": book over a lapis-dark pedestal
        g.fill(x + 6, y + 6, x + 42, y + 42, Ench.a(0xFF0A0710, a));
        g.fill(x + 7, y + 7, x + 41, y + 41, Ench.a(0xFF221635, a));
        Ench.glint(g, x + 7, y + 7, x + 41, y + 41, now, m.enabled ? 0.8f * a : 0f);
        ItemStack st = m.icon();
        if (m.enabled) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        g.pose().pushMatrix();
        g.pose().translate(x + 8, y + 8);
        g.pose().scale(2f, 2f);
        g.renderItem(st, 0, 0);
        g.pose().popMatrix();

        g.drawString(font, m.name, x + 48, y + 9, Ench.a(m.enabled ? 0xFF55FFFF : 0xFFFFFFFF, a), true);
        g.drawString(font, m.enabled ? "On" : "Off", x + 48, y + 21, Ench.a(m.enabled ? Ench.XP : Ench.RED, a), true);
        g.drawString(font, m.category.label, x + 48 + font.width("Off  "), y + 21, Ench.a(Ench.DIM, a), false);

        int ty = y + 48;
        for (FormattedCharSequence line : font.split(Component.literal(m.description), DETAIL_W - 14)) {
            g.drawString(font, line, x + 7, ty, Ench.a(Ench.MUTED, a), false);
            ty += 10;
        }

        int bx = x + 6, bw = DETAIL_W - 12, by = Math.max(ty + 6, y + 76);
        button(g, bx, by, bw, 18, m.enabled ? "Turn off" : "Turn on", mx, my, a, now, () -> { m.setEnabled(!m.enabled); Modules.save(); });
        by += 22;
        if (m.isHud()) {
            g.drawString(font, "Size", bx, by + 5, Ench.a(Ench.MUTED, a), false);
            String v = Math.round(m.scale * 100) + "%";
            button(g, bx + 40, by, 18, 18, "-", mx, my, a, now, () -> { m.scale = Math.max(0.5f, Math.round((m.scale - 0.1f) * 10) / 10f); Modules.save(); });
            g.drawString(font, v, bx + 40 + 18 + (bw - 40 - 36) / 2 - font.width(v) / 2, by + 5, Ench.a(0xFFFFFFFF, a), true);
            button(g, bx + bw - 18, by, 18, 18, "+", mx, my, a, now, () -> { m.scale = Math.min(2.5f, Math.round((m.scale + 0.1f) * 10) / 10f); Modules.save(); });
            by += 22;
            button(g, bx, by, bw, 18, "Box: " + (m.background ? "On" : "Off"), mx, my, a, now, () -> { m.background = !m.background; Modules.save(); });
        } else if (m.id.equals("zoom")) {
            g.drawString(font, "Hold C in game", bx, by + 4, Ench.a(Ench.GOLD, a), true);
        }
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, int mx, int my, float a, long now, Runnable run) {
        boolean over = mx >= x && mx < x + w && my >= y && my < y + h;
        Ench.button(g, font, x, y, x + w, y + h, label, over ? 1f : 0f, false, a, now);
        acts.add(new Act(x, y, w, h, () -> { run.run(); click(); }));
    }

    private void tip(GuiGraphics g, int mx, int my, List<Component> lines) {
        int w = 0;
        for (Component c : lines) w = Math.max(w, font.width(c));
        int x = mx + 12, y = my - 12, h = lines.size() * 10 + 6;
        if (x + w + 8 > width) x = mx - w - 16;
        Ench.tooltip(g, x - 3, y - 3, x + w + 3, y + h - 1, 1f);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x, y + i * 10 + (i > 0 ? 2 : 0), 0xFFFFFFFF, true);
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        for (int i = acts.size() - 1; i >= 0; i--) {
            Act act = acts.get(i);
            if (e.x() >= act.x && e.x() < act.x + act.w && e.y() >= act.y && e.y() < act.y + act.h) { act.run.run(); return true; }
        }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (e.key() == 344) { onClose(); return true; }
        if (e.key() >= 49 && e.key() < 49 + TABS.length) { tab = e.key() - 49; return true; }
        return super.keyPressed(e);
    }

    @Override public boolean isPauseScreen() { return false; }
}
