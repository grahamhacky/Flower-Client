package dev.flowerclient.mixin;

import dev.flowerclient.cosmetics.Cosmetics;
import dev.flowerclient.cosmetics.NameStyles;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Flower nametag styles. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void flower$nametag(CallbackInfoReturnable<Component> cir) {
        Player self = (Player) (Object) this;
        if (!(self instanceof net.minecraft.client.player.AbstractClientPlayer)) return;
        Component styled = NameStyles.apply(Cosmetics.of(self.getUUID()).tag(), self.getName().getString());
        if (styled != null) cir.setReturnValue(styled);
    }
}
