package dev.nightshade.mixin;

import dev.nightshade.modules.Xray;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Marks the thread while Minecraft builds a chunk's picture. */
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    @Inject(method = "compile", at = @At("HEAD"))
    private void nightshade$start(CallbackInfoReturnable<?> cir) { Xray.enter(); }
    @Inject(method = "compile", at = @At("RETURN"))
    private void nightshade$end(CallbackInfoReturnable<?> cir) { Xray.exit(); }
}
