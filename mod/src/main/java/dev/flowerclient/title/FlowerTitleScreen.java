package dev.flowerclient.title;

import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.screen.FlowerMenuScreen;
import dev.flowerclient.screen.FlowerScreen;
import dev.flowerclient.ui.Ench;
import dev.flowerclient.ui.Logo;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Flower 3 title screen: the End behind a block-built FLOWER logo, a yellow splash, obsidian buttons
 * that glint when you hover them and an advancement toast the first time it opens.
 */
public class FlowerTitleScreen extends FlowerScreen {
    /** Set to open the vanilla title screen once (the swap mixin respects it). */
    public static boolean bypassOnce;
    private static boolean welcomed;

    private static final String[] SPLASHES = {
        "Now in the End!", "1.21.11 only!", "Mounts of Mayhem!", "Spears out!", "Bloom where you spawn!",
        "Also try Sodium!", "Right shift for mods!", "Enchanted!", "Glint included!", "Zoom with C!"
    };

    private record Btn(String label, int x, int y, int w, int h, boolean primary, Runnable action) {}

    private final List<Btn> buttons = new ArrayList<>();
    private final float[] hover = new float[8];
    private final String splash = SPLASHES[(int) (Math.random() * SPLASHES.length)];
    private final boolean showToast;
    private int focus = 0;

    public FlowerTitleScreen() {
        super("Flower", null);
        showToast = !welcomed;
        welcomed = true;
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }

    private int cube() { return Math.max(3, Math.min(7, width / 70)); }
    private int logoY() { return Math.max(18, height / 7); }

    @Override
    protected void init() {
        buttons.clear();
        int bw = 200, bh = 20, gap = 4;
        int x = width / 2 - bw / 2;
        int y = logoY() + Logo.height(cube()) + 34;
        buttons.add(new Btn("Singleplayer", x, y, bw, bh, true, () -> open(() -> new SelectWorldScreen(this))));
        y += bh + gap;
        buttons.add(new Btn("Multiplayer", x, y, bw, bh, false, () -> open(() -> new JoinMultiplayerScreen(this))));
        y += bh + gap;
        int half = (bw - gap) / 2;
        buttons.add(new Btn("Flower Mods", x, y, half, bh, false, () -> open(() -> new FlowerMenuScreen(this))));
        buttons.add(new Btn("Wardrobe", x + half + gap, y, bw - half - gap, bh, false, () -> open(() -> new CosmeticsScreen(this))));
        y += bh + gap + 8;
        buttons.add(new Btn("Options...", x, y, half, bh, false, () -> open(() -> new OptionsScreen(this, minecraft.options))));
        buttons.add(new Btn("Quit Game", x + half + gap, y, bw - half - gap, bh, false, () -> minecraft.stop()));
    }

    private void open(Supplier<Screen> s) { minecraft.setScreen(s.get()); }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        super.renderBackground(g, mx, my, delta);
        // a dark band behind the logo so the beams don't fight it
        int bottom = logoY() + Logo.height(cube()) + 40;
        for (int y = 0; y < bottom; y += 2) g.fill(0, y, width, y + 2, Ench.a(0xFF05030B, 0.72f * (1f - (float) y / bottom)));
        for (int y = height - 40; y < height; y += 2) g.fill(0, y, width, y + 2, Ench.a(0xFF05030B, 0.6f * (y - (height - 40)) / 40f));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        long now = now();
        int cube = cube();

        // logo + edition line
        float la = in(0, 700);
        int lw = Logo.width(cube), lx = width / 2 - lw / 2, ly = logoY() - (int) ((1 - la) * 10);
        Logo.draw(g, lx, ly, cube, la, now);
        String ed = "1 . 2 1 . 1 1   E D I T I O N";
        g.drawString(font, ed, width / 2 - font.width(ed) / 2, ly + Logo.height(cube) + 8, Ench.a(0xFFE6D6FF, la), true);

        // splash
        g.pose().pushMatrix();
        g.pose().translate(lx + lw - cube * 2, ly + cube * 2);
        g.pose().rotate((float) Math.toRadians(-20));
        float pulse = 1.8f - (float) Math.abs(Math.sin(now / 1000.0 * Math.PI * 2 / 1.2)) * 0.1f;
        pulse = pulse * 100f / (font.width(splash) + 32f);
        g.pose().scale(pulse, pulse);
        g.drawString(font, splash, -font.width(splash) / 2, -4, Ench.a(0xFFFFFF00, la), true);
        g.pose().popMatrix();

        // buttons
        for (int i = 0; i < buttons.size(); i++) {
            Btn b = buttons.get(i);
            float a = in(180 + i * 60L, 450);
            boolean over = mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h;
            if (over) focus = i;
            hover[i] += (((over || (focus == i && !anyOver(mx, my))) ? 1f : 0f) - hover[i]) * 0.3f;
            int off = (int) ((1 - a) * 8);
            Ench.button(g, font, b.x, b.y + off, b.x + b.w, b.y + b.h + off, b.label, hover[i], b.primary, a, now);
        }

        // account chip top-right
        String name = minecraft.getUser().getName();
        float ca = in(400, 500);
        int cw = font.width(name) + 30, cx = width - cw - 6, cy = 6;
        Ench.slab(g, cx, cy, cx + cw, cy + 20, ca);
        g.renderItem(new ItemStack(Items.PLAYER_HEAD), cx + 3, cy + 2);
        g.drawString(font, name, cx + 22, cy + 6, Ench.a(0xFFFFFFFF, ca), true);

        // footer
        String left = "Flower " + version("flowerclient").split("\\+")[0] + "  ·  Minecraft 1.21.11  ·  " + minecraft.getFps() + " fps";
        g.drawString(font, left, 4, height - 12, Ench.a(0xFFD9CCF2, la), true);
        String right = "Vanilla menu: V   ·   Not affiliated with Mojang";
        g.drawString(font, right, width - font.width(right) - 4, height - 12, Ench.a(0xFF8E80AA, la), true);

        if (showToast) toast(g, now);
    }

    private boolean anyOver(int mx, int my) {
        for (Btn b : buttons) if (mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h) return true;
        return false;
    }

    /** "Advancement Made!" toast sliding in from the top-right. */
    private void toast(GuiGraphics g, long now) {
        long t = now - openedAt - 900;
        if (t < 0 || t > 6000) return;
        float a = t < 400 ? Ench.ease(t / 400f) : t > 5500 ? 1 - (t - 5500) / 500f : 1;
        int w = 160, h = 32, x = width - (int) (w * a) - 4, y = 32;
        Ench.tooltip(g, x, y, x + w, y + h, 1f);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF1A1030);
        g.renderItem(new ItemStack(Items.DRAGON_EGG), x + 8, y + 8);
        g.drawString(font, "Advancement Made!", x + 30, y + 7, Ench.GOLD, false);
        g.drawString(font, "Welcome to Flower 3", x + 30, y + 18, 0xFFFFFFFF, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        for (Btn b : buttons) {
            if (e.x() >= b.x && e.x() < b.x + b.w && e.y() >= b.y && e.y() < b.y + b.h) {
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
                b.action.run();
                return true;
            }
        }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        switch (e.key()) {
            case 264, 258 -> { focus = (focus + 1) % buttons.size(); return true; }              // down, tab
            case 265 -> { focus = Math.floorMod(focus - 1, buttons.size()); return true; }       // up
            case 257, 335, 32 -> { buttons.get(Math.max(0, focus)).action.run(); return true; } // enter, space
            case 86 -> { bypassOnce = true; minecraft.setScreen(new TitleScreen()); return true; } // V
            case 75 -> { open(() -> new CosmeticsScreen(this)); return true; }                     // K
            case 344 -> { open(() -> new FlowerMenuScreen(this)); return true; }                   // right shift
            default -> { return super.keyPressed(e); }
        }
    }

    private static String version(String mod) {
        return FabricLoader.getInstance().getModContainer(mod).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }
}
