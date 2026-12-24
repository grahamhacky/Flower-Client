package dev.nightshade.mixin;

import dev.nightshade.modules.Xray;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same for Sodium, when it's installed. Skipped when it isn't. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask", remap = false)
public abstract class SodiumMixin {
    @Inject(method = "execute*", at = @At("HEAD"), require = 0, remap = false)
    private void nightshade$start(CallbackInfoReturnable<?> cir) { Xray.enter(); }
    @Inject(method = "execute*", at = @At("RETURN"), require = 0, remap = false)
    private void nightshade$end(CallbackInfoReturnable<?> cir) { Xray.exit(); }
}
