package dev.flowerclient.cosmetics;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;

/** 26.4+: render methods take only the graphics object; mouse comes from it. */
public class CosmeticsScreen extends CosmeticsScreenBase {
    public CosmeticsScreen(Screen parent) { super(parent); }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) { drawBackground(g); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        draw(g, g.mouseX(), g.mouseY());
    }

    @Override
    protected void drawEntity(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int size, int mx, int my) {
        if (minecraft.player != null)
            EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, (float) size, 0.0625f, minecraft.player);
    }
}
