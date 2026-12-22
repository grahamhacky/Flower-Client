package dev.flowerclient.mixin;

import dev.flowerclient.ui.Art;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the Christmas village behind Minecraft's own menus (worlds, servers, options), where the panorama was. */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void flower$village(GuiGraphics g, float delta, CallbackInfo ci) {
        var m = Minecraft.getInstance();
        float mx = (float) (m.mouseHandler.xpos() / Math.max(1, m.getWindow().getScreenWidth())), my = (float) (m.mouseHandler.ypos() / Math.max(1, m.getWindow().getScreenHeight()));
        long now = System.currentTimeMillis();
        Art.scene(g, width, height, mx, my, now);
        Art.snow(g, width, height, now, mx);
        ci.cancel();
    }
}
