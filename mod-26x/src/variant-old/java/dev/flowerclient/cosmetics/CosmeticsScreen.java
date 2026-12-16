package dev.flowerclient.cosmetics;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** 26.1–26.3: render methods still receive mouse position and partial tick. */
public class CosmeticsScreen extends CosmeticsScreenBase {
    public CosmeticsScreen(Screen parent) { super(parent); }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) { drawBackground(g); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        draw(g, mx, my);
    }

    @Override
    protected void drawEntity(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int size, int mx, int my) {
        if (minecraft.player != null)
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, size, 0.0625f, mx, my, minecraft.player);
    }
}
