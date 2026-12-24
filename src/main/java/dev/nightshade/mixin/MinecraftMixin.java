package dev.nightshade.mixin;

import dev.nightshade.core.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives players the game's own glowing outline while ESP is on. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void nightshade$glow(Entity e, CallbackInfoReturnable<Boolean> cir) {
        if (Client.ESP.glows(e)) cir.setReturnValue(true);
    }
}
