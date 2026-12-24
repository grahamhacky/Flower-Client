package dev.nightshade.mixin;

import dev.nightshade.core.Client;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void nightshade$zoom(CallbackInfoReturnable<Float> cir) {
        float f = Client.ZOOM.factor();
        if (f != 1f) cir.setReturnValue(cir.getReturnValue() * f);
    }
}
