package dev.flowerclient.mixin;

import dev.flowerclient.module.ModuleManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom Sky: blends the client sky colour toward the module's aurora. */
@Mixin(ClientWorld.class)
public abstract class ClientWorldSkyColorMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void flower$customSky(Vec3d cameraPos, float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        if (ModuleManager.CUSTOM_SKY == null || !ModuleManager.CUSTOM_SKY.isEnabled()) return;
        Vec3d orig = cir.getReturnValue();
        if (orig == null) return;
        float[] c = ModuleManager.CUSTOM_SKY.skyRgb();
        float k = ModuleManager.CUSTOM_SKY.strength();
        cir.setReturnValue(new Vec3d(
                orig.x + (c[0] - orig.x) * k,
                orig.y + (c[1] - orig.y) * k,
                orig.z + (c[2] - orig.z) * k));
    }
}
