package dev.flowerclient.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.flowerclient.config.ConfigManager;
import dev.flowerclient.module.HudModule;
import dev.flowerclient.module.ModuleManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Drag HUD elements around, scroll to resize, right-click to toggle their background.
 *
 * A floating toolbar replaces the old floating button, the hover outline is rounded like the
 * HUD itself, and the element chip shows the live size so resizing is predictable.
 */
public class HudEditorScreen extends Screen {
    private static final int SNAP = 4;
    private static final int RADIUS = 4;

    private final Screen parent;
    private final long openedAt = System.currentTimeMillis();
    private HudModule dragging;
    private double offX, offY;
    private boolean snapX, snapY;

    private int barX, barY, barW, barH;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("Edit HUD"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        barW = Math.min(430, width - 24);
        barH = 34;
        barX = (width - barW) / 2;
        barY = 10;
        addDrawableChild(new FlowerButton(barX + barW - 96, barY + 8, 88, 18,
                Text.literal("Reset layout"),
                b -> {
                    ModuleManager.resetLayout();
                    ModuleManager.layoutDefaults(client);
                }, FlowerButton.Style.GLASS));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client != null && client.world != null) ctx.fill(0, 0, width, height, 0x38000000);
        else super.renderBackground(ctx, mouseX, mouseY, delta);
    }

    private List<HudModule> enabled() {
        return ModuleManager.hud().stream().filter(HudModule::isEnabled).toList();
    }

    private HudModule at(double mx, double my) {
        List<HudModule> list = enabled();
        for (int i = list.size() - 1; i >= 0; i--) {
            HudModule m = list.get(i);
            if (Theme.inside(mx, my, Math.round(m.x), Math.round(m.y), m.scaledWidth(client), m.scaledHeight(client))) return m;
        }
        return null;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        if (dragging != null) {
            if (snapX) ctx.fill(width / 2, 0, width / 2 + 1, height, Theme.withAlpha(Theme.ACCENT_DEEP, 0.8f));
            if (snapY) ctx.fill(0, height / 2, width, height / 2 + 1, Theme.withAlpha(Theme.ACCENT_DEEP, 0.8f));
        }

        HudModule hover = dragging != null ? dragging : at(mouseX, mouseY);
        for (HudModule m : enabled()) {
            m.renderAt(ctx, client);
            int x = Math.round(m.x) - 2, y = Math.round(m.y) - 2;
            int w = m.scaledWidth(client) + 4, h = m.scaledHeight(client) + 4;
            int color = m == hover ? Theme.ACCENT_DEEP : 0x36FFECF4;
            Theme.roundedOutline(ctx, x, y, w, h, RADIUS, color);
            if (m == hover) Theme.roundedOutline(ctx, x - 1, y - 1, w + 2, h + 2, RADIUS + 1, Theme.withAlpha(Theme.ACCENT_DEEP, 0.25f));
        }

        if (hover != null) {
            String tag = hover.getName() + "  " + Math.round(hover.scale * 100) + "%";
            int tw = Theme.width(tag) + 12;
            int ty = Math.round(hover.y) - 20;
            if (ty < barY + barH + 4) ty = Math.round(hover.y) + hover.scaledHeight(client) + 4;
            int tx = Math.round(hover.x);
            Theme.pill(ctx, tx, ty, tw, 15, 0xE8141017);
            Theme.roundedOutline(ctx, tx, ty, tw, 15, 7, Theme.withAlpha(Theme.ACCENT_DEEP, 0.55f));
            Theme.text(ctx, tag, tx + 6, ty + (15 - Theme.line()) / 2, Theme.ACCENT_SOFT, false);
        }

        drawToolbar(ctx);
        drawHint(ctx);
    }

    private void drawToolbar(DrawContext ctx) {
        Theme.card(ctx, barX, barY, barW, barH, 7);
        Theme.textStrong(ctx, "Edit HUD", barX + 14, barY + 8, Theme.INK);
        Theme.caption(ctx, "Drag to move · scroll to resize · right-click for background", barX + 14, barY + 20, Theme.MUTED);
    }

    private void drawHint(DrawContext ctx) {
        float fade = Math.min(1f, (System.currentTimeMillis() - openedAt) / 400f);
        RenderSystem.setShaderColor(1f, 1f, 1f, fade);
        String hint = "Esc to save and close";
        int w = Theme.width(hint) + 18;
        int x = (width - w) / 2, y = height - 24;
        Theme.pill(ctx, x, y, w, 16, 0x99100C13);
        Theme.roundedOutline(ctx, x, y, w, 16, 8, Theme.GLASS_EDGE);
        Theme.text(ctx, hint, x + 9, y + (16 - Theme.line()) / 2, Theme.MUTED, false);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        HudModule m = at(mx, my);
        if (m == null) return false;
        if (button == 1) { m.background = !m.background; return true; }
        if (button == 0) { dragging = m; offX = mx - m.x; offY = my - m.y; return true; }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(mx, my, button, dx, dy);
        int w = dragging.scaledWidth(client), h = dragging.scaledHeight(client);
        float nx = (float) (mx - offX), ny = (float) (my - offY);

        snapX = Math.abs(nx + w / 2f - width / 2f) < SNAP;
        snapY = Math.abs(ny + h / 2f - height / 2f) < SNAP;
        if (snapX) nx = width / 2f - w / 2f;
        if (snapY) ny = height / 2f - h / 2f;
        if (nx < SNAP) nx = 2;
        if (ny < SNAP) ny = 2;
        if (nx + w > width - SNAP) nx = width - w - 2;
        if (ny + h > height - SNAP) ny = height - h - 2;

        dragging.x = nx;
        dragging.y = ny;
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        snapX = snapY = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        HudModule m = at(mx, my);
        if (m == null || v == 0) return false;
        float cx = m.x + m.scaledWidth(client) / 2f, cy = m.y + m.scaledHeight(client) / 2f;
        m.scale = Math.round(Math.max(0.5f, Math.min(3f, m.scale + (v > 0 ? 0.1f : -0.1f))) * 10f) / 10f;
        m.x = cx - m.scaledWidth(client) / 2f;
        m.y = cy - m.scaledHeight(client) / 2f;
        m.clampToScreen(client);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void close() {
        ConfigManager.save();
        client.setScreen(parent);
    }
}
