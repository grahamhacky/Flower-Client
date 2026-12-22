package dev.flowerclient.mixin;

import dev.flowerclient.ui.Bloom;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the flower, dimmed, behind Minecraft's own menus (worlds, servers, options), where the panorama was. */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void flower$bloom(GuiGraphics g, float delta, CallbackInfo ci) {
        g.fill(0, 0, width, height, 0xFF08080B);
        Bloom.behind(g);
        ci.cancel();
    }
}
