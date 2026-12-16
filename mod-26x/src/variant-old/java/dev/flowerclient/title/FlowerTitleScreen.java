package dev.flowerclient.title;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 26.1–26.3: render methods also receive the mouse position and partial tick. */
public class FlowerTitleScreen extends FlowerTitleBase {
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) { drawBackground(g); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        draw(g, mx, my);
    }
}
