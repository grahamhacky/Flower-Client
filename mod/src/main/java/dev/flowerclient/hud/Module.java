package dev.flowerclient.hud;

import dev.flowerclient.ui.Ench;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A Flower module. HUD modules draw a movable, scalable box; the others (zoom, toggle sprint...)
 * only tick. Each module is shown in the Flower menu as an item in a slot.
 */
public abstract class Module {
    public enum Category {
        HUD("HUD"), PVP("PvP"), WORLD("World"), UTILITY("Utility");
        public final String label;
        Category(String label) { this.label = label; }
    }

    public final String id, name, description;
    public final Category category;
    private final java.util.function.Supplier<Item> icon;
    public boolean enabled;

    // HUD placement, in scaled GUI pixels. -1 = use the default layout.
    public float x = -1, y = -1, scale = 1f;
    public boolean background = true;

    protected Module(String id, String name, String description, Category category, java.util.function.Supplier<Item> icon, boolean enabled) {
        this.id = id; this.name = name; this.description = description; this.category = category; this.icon = icon; this.enabled = enabled;
    }

    public ItemStack icon() { return new ItemStack(icon.get()); }

    public boolean isHud() { return false; }
    public void tick(Minecraft mc) {}
    public void onToggle(boolean on) {}

    public void setEnabled(boolean on) {
        if (on == enabled) return;
        enabled = on;
        onToggle(on);
    }

    // ---------------------------------------------------------------- HUD
    public int width(Minecraft mc) { return 0; }
    public int height(Minecraft mc) { return 0; }
    /** Draw content with its top-left at (0,0), unscaled. */
    public void render(GuiGraphics g, Minecraft mc, long now) {}
    /** Default spot: {x, y} or null to stack in the left column. */
    public float[] defaultPos(int sw, int sh, Minecraft mc) { return null; }

    public int scaledW(Minecraft mc) { return Math.round(width(mc) * scale); }
    public int scaledH(Minecraft mc) { return Math.round(height(mc) * scale); }

    public void renderAt(GuiGraphics g, Minecraft mc, long now) {
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        x = Math.max(0, Math.min(x, sw - scaledW(mc)));
        y = Math.max(0, Math.min(y, sh - scaledH(mc)));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        if (background) panel(g, 0, 0, width(mc), height(mc));
        render(g, mc, now);
        g.pose().popMatrix();
    }

    /** The HUD box: a small tooltip-style panel. */
    public static void panel(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0 + 1, y0, x1 - 1, y1, 0xB80C0714);
        g.fill(x0, y0 + 1, x1, y1 - 1, 0xB80C0714);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0x707A3CFF);
        g.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, 0x403A1C7A);
        g.fill(x0 + 1, y0 + 2, x0 + 2, y1 - 2, 0x50603CC0);
        g.fill(x1 - 2, y0 + 2, x1 - 1, y1 - 2, 0x50603CC0);
    }

    public static final int LABEL = Ench.AMETHYST, VALUE = 0xFFFFFFFF;
}
