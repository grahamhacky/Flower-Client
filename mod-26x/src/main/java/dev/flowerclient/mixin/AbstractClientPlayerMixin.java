package dev.flowerclient.mixin;

import dev.flowerclient.cosmetics.CapeTextures;
import dev.flowerclient.cosmetics.Cosmetics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Swaps in the equipped Flower cape. Vanilla's cape layer then draws it (and its physics) as usual. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void flower$cape(CallbackInfoReturnable<PlayerSkin> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        ClientAsset.Texture cape = CapeTextures.current(Cosmetics.of(self.getUUID()).cape());
        if (cape == null) return;
        PlayerSkin skin = cir.getReturnValue();
        if (skin == null) return;
        cir.setReturnValue(new PlayerSkin(skin.body(), cape, skin.elytra(), skin.model(), skin.secure()));
    }
}
