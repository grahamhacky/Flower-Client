package dev.flowerclient.title;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 26.4+: render methods take only the graphics object. */
public class FlowerTitleScreen extends FlowerTitleBase {
    @Override
    public void extractBackground(GuiGraphicsExtractor g) { drawBackground(g); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        draw(g, g.mouseX(), g.mouseY());
    }
}
