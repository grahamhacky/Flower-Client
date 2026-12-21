package dev.flowerclient.mixin;

import dev.flowerclient.cosmetics.CosmeticsScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Lets the wardrobe turn the preview model all the way round (vanilla only tilts it toward the mouse). */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    @ModifyVariable(method = "renderEntityInInventory", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static Quaternionf flower$spin(Quaternionf rotation) {
        if (!CosmeticsScreen.spinActive) return rotation;
        return new Quaternionf(rotation).rotateY(CosmeticsScreen.spinYaw);
    }
}
