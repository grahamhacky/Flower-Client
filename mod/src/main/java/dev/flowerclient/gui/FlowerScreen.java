package dev.flowerclient.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.flowerclient.FlowerClient;
import dev.flowerclient.config.ConfigManager;
import dev.flowerclient.module.Category;
import dev.flowerclient.module.Module;
import dev.flowerclient.module.ModuleManager;
import dev.flowerclient.render.Fonts;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Right-Shift menu.
 *
 * Laid out like the launcher: a serif wordmark, a segmented filter, a calm list of rows with
 * hairline separators and switches, and keyboard chips in the footer. Every module row is one
 * click target, the whole list scrolls smoothly and the panel fades in.
 */
public class FlowerScreen extends Screen {
    private static final int HEADER = 48;
    private static final int TABS = 32;
    private static final int FOOTER = 28;
    private static final int ROW_H = 34;
    private static final int ROW_GAP = 2;
    private static final int RADIUS = 10;

    private final Screen parent;
    private final long openedAt = System.currentTimeMillis();
    private final Map<Module, Float> anim = new HashMap<>();

    private Category filter = null;
    private float scroll, scrollTarget;
    private int px, py, pw, ph;

    private List<Module> view = List.of();
    private Category viewFilter = Category.HUD; // forces the first rebuild
    private int viewCount = -1;

    public FlowerScreen(Screen parent) {
        super(Text.literal("Flower Client"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        pw = Math.min(436, width - 24);
        ph = Math.min(338, height - 24);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
    }

    // ---- geometry -----------------------------------------------------------

    private int listTop() { return py + HEADER + TABS; }
    private int listBottom() { return py + ph - FOOTER; }
    private int listX() { return px + 8; }
    private int listW() { return pw - 16; }

    private int contentHeight() {
        int n = visible().size();
        return n == 0 ? 0 : n * (ROW_H + ROW_GAP) - ROW_GAP;
    }

    private int maxScroll() { return Math.max(0, contentHeight() - (listBottom() - listTop())); }

    private List<Module> visible() {
        int count = ModuleManager.all().size();
        if (filter == viewFilter && count == viewCount) return view;
        List<Module> out = new ArrayList<>();
        for (Module m : ModuleManager.all()) if (filter == null || m.getCategory() == filter) out.add(m);
        view = out;
        viewFilter = filter;
        viewCount = count;
        return view;
    }

    private int editButtonWidth() { return Theme.width("Edit HUD") + 22; }
    private int editButtonX() { return px + pw - editButtonWidth() - 14; }
    private int editButtonY() { return py + 13; }

    private Category[] tabs() { return new Category[]{null, Category.HUD, Category.UTILITY}; }

    private static String tabLabel(Category c) { return c == null ? "All" : c.label; }

    // ---- rendering ----------------------------------------------------------

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client == null || client.world == null) renderPanoramaBackground(ctx, delta);
        applyBlur(delta);
        ctx.fill(0, 0, width, height, 0x26000000);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        float fade = Math.min(1f, (System.currentTimeMillis() - openedAt) / 170f);
        RenderSystem.setShaderColor(1f, 1f, 1f, fade);

        Theme.shadow(ctx, px, py, pw, ph, RADIUS);
        Theme.roundedGradient(ctx, px, py, pw, ph, RADIUS, Theme.GLASS_TOP, Theme.GLASS_BOT);
        Theme.roundedOutline(ctx, px, py, pw, ph, RADIUS, Theme.GLASS_EDGE);
        Theme.sheen(ctx, px, py, pw, RADIUS, Theme.GLASS_SHINE);

        drawHeader(ctx, mouseX, mouseY);
        drawTabs(ctx, mouseX, mouseY);
        drawList(ctx, mouseX, mouseY);
        drawFooter(ctx);

        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    private void drawHeader(DrawContext ctx, int mouseX, int mouseY) {
        TextRenderer wm = Fonts.wordmark();
        int x = px + 16, y = py + 11;
        if (wm != null) {
            Theme.textScaled(ctx, wm, "Flower", x, y, Theme.INK, 0.42f);
            Theme.caption(ctx, "client", x + Math.round(Theme.widthWordmark("Flower") * 0.42f) + 6, y + 11, Theme.MUTED);
        } else {
            Theme.textStrong(ctx, "Flower", x, y + 5, Theme.INK);
            Theme.caption(ctx, "client", x + Theme.widthStrong("Flower") + 6, y + 6, Theme.MUTED);
        }

        int bw = editButtonWidth(), bx = editButtonX(), by = editButtonY(), bh = 20;
        boolean hover = Theme.inside(mouseX, mouseY, bx, by, bw, bh);
        if (hover) Theme.roundedGradient(ctx, bx, by, bw, bh, 5, Theme.ACCENT_SOFT, Theme.ACCENT);
        else Theme.roundedGradient(ctx, bx, by, bw, bh, 5, Theme.GLASS_HOVER_TOP, Theme.GLASS_HOVER_BOT);
        Theme.roundedOutline(ctx, bx, by, bw, bh, 5, hover ? 0x00FFFFFF : Theme.GLASS_EDGE);
        Theme.text(ctx, "Edit HUD", bx + 11, by + (bh - Theme.line()) / 2, hover ? 0xFF1A0A10 : Theme.INK, false);

        Theme.hairline(ctx, px + 1, px + pw - 1, py + HEADER - 1, Theme.LINE);
    }

    private void drawTabs(DrawContext ctx, int mouseX, int mouseY) {
        int x = px + 16, y = py + HEADER + 8, h = 20;
        for (Category c : tabs()) {
            String label = tabLabel(c);
            int w = Theme.width(label) + 20;
            boolean active = filter == c;
            boolean hover = Theme.inside(mouseX, mouseY, x, y, w, h);
            if (active) {
                Theme.pill(ctx, x, y, w, h, 0x2AFFFFFF);
                Theme.roundedOutline(ctx, x, y, w, h, h / 2, 0x20FFECF4);
            } else if (hover) {
                Theme.pill(ctx, x, y, w, h, 0x12FFFFFF);
            }
            Theme.text(ctx, label, x + 10, y + (h - Theme.line()) / 2,
                    active ? Theme.INK : hover ? Theme.INK_2 : Theme.MUTED, false);
            x += w + 6;
        }

        int on = 0;
        List<Module> all = ModuleManager.all();
        for (Module m : all) if (m.isEnabled()) on++;
        String count = on + " of " + all.size() + " on";
        Theme.text(ctx, count, px + pw - 16 - Theme.width(count), y + (h - Theme.line()) / 2, Theme.MUTED, false);
    }

    private int rowY(int index) {
        return listTop() + 2 + index * (ROW_H + ROW_GAP) - Math.round(scroll);
    }

    private void drawList(DrawContext ctx, int mouseX, int mouseY) {
        scroll += (scrollTarget - scroll) * 0.4f;
        int top = listTop(), bottom = listBottom(), x = listX(), w = listW();
        ctx.enableScissor(px + 1, top, px + pw - 1, bottom);

        List<Module> mods = visible();
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            int y = rowY(i);
            if (y + ROW_H < top || y > bottom) continue;
            drawRow(ctx, m, x, y, w, mouseY >= top && mouseY < bottom && Theme.inside(mouseX, mouseY, x, y, w, ROW_H));
        }
        ctx.disableScissor();

        int ch = contentHeight(), viewH = bottom - top;
        if (ch > viewH) {
            int barH = Math.max(18, viewH * viewH / ch);
            float t = maxScroll() == 0 ? 0 : scroll / (float) maxScroll();
            int barY = top + Math.round((viewH - barH) * t);
            Theme.roundedRect(ctx, px + pw - 6, barY, 2, barH, 1, 0x33FFECF4);
        }
    }

    private void drawRow(DrawContext ctx, Module m, int x, int y, int w, boolean hover) {
        float on = anim.getOrDefault(m, m.isEnabled() ? 1f : 0f);
        on += ((m.isEnabled() ? 1f : 0f) - on) * 0.3f;
        anim.put(m, on);

        if (hover) Theme.roundedRect(ctx, x, y, w, ROW_H, 5, 0x14FFFFFF);

        int dot = Math.round(Theme.lerpColor(0x33FFECF4, Theme.hudAccent, on));
        Theme.roundedRect(ctx, x + 12, y + ROW_H / 2 - 1, 2, 2, 1, dot);

        int textX = x + 24;
        Theme.textStrong(ctx, m.getName(), textX, y + 8, Theme.INK);
        int sw = 22, sh = 12, sx = x + w - sw - 14, sy = y + (ROW_H - sh) / 2;
        Theme.caption(ctx, m.getDescription(), textX, y + 20, Theme.MUTED);
        Theme.toggle(ctx, sx, sy, sw, sh, on, Theme.ACCENT_DEEP);
    }

    private void drawFooter(DrawContext ctx) {
        int y = py + ph - FOOTER + 8;
        int x = px + 16;
        int kw = Theme.kbd(ctx, "Right Shift", x, y, Theme.INK_2);
        Theme.caption(ctx, "close", x + kw + 7, y + 2, Theme.MUTED);

        String v = "flower client " + FlowerClient.VERSION;
        Theme.caption(ctx, v, px + pw - 16 - Theme.captionWidth(v), y + 2, Theme.MUTED);
    }

    // ---- input --------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (Theme.inside(mx, my, editButtonX(), editButtonY(), editButtonWidth(), 20)) {
            client.setScreen(new HudEditorScreen(this));
            return true;
        }

        int x = px + 16, y = py + HEADER + 8, h = 20;
        for (Category c : tabs()) {
            int w = Theme.width(tabLabel(c)) + 20;
            if (Theme.inside(mx, my, x, y, w, h)) {
                filter = c;
                scroll = scrollTarget = 0;
                return true;
            }
            x += w + 6;
        }

        if (my >= listTop() && my < listBottom()) {
            List<Module> mods = visible();
            for (int i = 0; i < mods.size(); i++) {
                if (Theme.inside(mx, my, listX(), rowY(i), listW(), ROW_H)) {
                    mods.get(i).toggle();
                    ConfigManager.save();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget - (float) v * 28));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((FlowerClient.menuKey != null && FlowerClient.menuKey.matchesKey(key, scan)) || key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void close() {
        ConfigManager.save();
        client.setScreen(parent);
    }
}
