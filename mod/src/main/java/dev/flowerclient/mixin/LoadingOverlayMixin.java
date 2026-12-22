package dev.flowerclient.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.flowerclient.title.FlowerTitleScreen;
import dev.flowerclient.ui.Bloom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.IntSupplier;

/** While Minecraft loads: a bud on black that opens as far as loading has got. The title screen then carries on with the same flower. */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private float currentProgress;
    @Shadow private long fadeOutStart;

    /** The title screen is already showing underneath, with the flower in exactly the same place. */
    @Unique private boolean flower$handedOver() { return minecraft.screen instanceof FlowerTitleScreen && fadeOutStart > -1L && Util.getMillis() - fadeOutStart >= 1000L; }

    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void flower$bud(CallbackInfo ci) { Bloom.bud(); }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"), require = 0)
    private int flower$black(IntSupplier brand) { return 0xFF08080B; }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"), require = 0)
    private void flower$back(GuiGraphics g, int x0, int y0, int x1, int y1, int c) { if (!flower$handedOver()) g.fill(x0, y0, x1, y1, c); }

    /** The logo comes in two halves: the flower takes the place of the first, nothing the second. */
    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V"), require = 0)
    private void flower$bloom(GuiGraphics g, RenderPipeline p, Identifier logo, int x, int y, float u, float v, int w, int h, int uw, int vh, int tw, int th, int color) {
        if (v > 0 || flower$handedOver()) return;
        Bloom.grow(currentProgress);
        Bloom.front(g, true, (color >>> 24) / 255f);
        dev.flowerclient.dev.AutoTest.loading(minecraft, currentProgress);
    }

    @Inject(method = "drawProgressBar", at = @At("HEAD"), cancellable = true, require = 0)
    private void flower$noBar(CallbackInfo ci) { ci.cancel(); }
}
