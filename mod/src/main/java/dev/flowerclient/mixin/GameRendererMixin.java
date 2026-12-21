package dev.flowerclient.mixin;

import dev.flowerclient.hud.Zoom;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: scales the field of view while the zoom key is held. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void flower$zoom(CallbackInfoReturnable<Float> cir) {
        float f = Zoom.factor();
        if (f != 1f) cir.setReturnValue(cir.getReturnValue() * f);
    }
}
