package dev.flowerclient.screen;

import dev.flowerclient.ui.EndScene;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Base for Flower screens: the End behind them on the menu, a deep violet tint over the world in game. */
public abstract class FlowerScreen extends Screen {
    protected final Screen parent;
    protected final long openedAt = System.currentTimeMillis();

    protected FlowerScreen(String title, Screen parent) {
        super(Component.literal(title));
        this.parent = parent;
    }

    protected long now() { return System.currentTimeMillis(); }
    protected float in(long delay, float ms) { return dev.flowerclient.ui.Ench.ease((now() - openedAt - delay) / ms); }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        if (minecraft.level == null) {
            EndScene.SHARED.draw(g, width, height, now());
        } else {
            g.fill(0, 0, width, height, 0xB0080512);
            g.fill(0, 0, width, 24, 0x40000000);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
