package dev.flowerclient.mixin;

import dev.flowerclient.hud.Combat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Event 35 is the totem animation, which the server sends for everyone nearby. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "handleEntityEvent", at = @At("TAIL"))
    private void flower$totem(ClientboundEntityEventPacket p, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (p.getEventId() == 35 && mc.level != null) Combat.onTotem(p.getEntity(mc.level));
    }
}
