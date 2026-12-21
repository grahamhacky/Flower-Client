package dev.flowerclient.mixin;

import dev.flowerclient.hud.Modules;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts every click for the CPS display, including two inside one tick. */
@Mixin(KeyMapping.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "click", at = @At("HEAD"))
    private static void flower$click(InputConstants.Key key, CallbackInfo ci) {
        if (key.getType() == InputConstants.Type.MOUSE) Modules.clicked(key.getValue());
    }
}
