package dev.flowerclient.mixin;

import dev.flowerclient.cosmetics.CosmeticsScreenBase;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Lets the wardrobe spin the preview model all the way round (vanilla only tilts it toward the mouse). */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {
    @ModifyVariable(method = "entity", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private Quaternionfc flower$spin(Quaternionfc rotation) {
        if (!CosmeticsScreenBase.spinActive) return rotation;
        return new Quaternionf(rotation).rotateY(CosmeticsScreenBase.spinYaw);
    }
}
