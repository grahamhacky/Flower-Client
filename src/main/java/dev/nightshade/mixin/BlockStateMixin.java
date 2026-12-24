package dev.nightshade.mixin;

import dev.nightshade.modules.Xray;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** X-Ray. Both Minecraft and Sodium ask blocks these questions while building a chunk's picture. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateMixin {
    private boolean nightshade$hidden() { return Xray.hides((BlockState) (Object) this); }

    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void nightshade$shape(CallbackInfoReturnable<RenderShape> cir) { if (nightshade$hidden()) cir.setReturnValue(RenderShape.INVISIBLE); }

    /** A hidden block must not cover the sides of the ore next to it. */
    @Inject(method = "getFaceOcclusionShape", at = @At("HEAD"), cancellable = true)
    private void nightshade$face(Direction d, CallbackInfoReturnable<VoxelShape> cir) { if (nightshade$hidden()) cir.setReturnValue(Shapes.empty()); }

    @Inject(method = "canOcclude", at = @At("HEAD"), cancellable = true)
    private void nightshade$occlude(CallbackInfoReturnable<Boolean> cir) { if (nightshade$hidden()) cir.setReturnValue(false); }

    @Inject(method = "isSolidRender", at = @At("HEAD"), cancellable = true)
    private void nightshade$solid(CallbackInfoReturnable<Boolean> cir) { if (nightshade$hidden()) cir.setReturnValue(false); }

    @Inject(method = "getFluidState", at = @At("RETURN"), cancellable = true)
    private void nightshade$fluid(CallbackInfoReturnable<FluidState> cir) {
        FluidState f = cir.getReturnValue();
        if (Xray.building() && !f.isEmpty() && !(Xray.keepsLava() && f.is(FluidTags.LAVA))) cir.setReturnValue(Fluids.EMPTY.defaultFluidState());
    }

    /** Ores buried in stone get no light, so they are drawn at full brightness with no corner shadows. */
    @Inject(method = "emissiveRendering", at = @At("HEAD"), cancellable = true, require = 0)
    private void nightshade$bright(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) { if (Xray.building()) cir.setReturnValue(true); }

    @Inject(method = "getShadeBrightness", at = @At("HEAD"), cancellable = true, require = 0)
    private void nightshade$shade(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) { if (Xray.building()) cir.setReturnValue(1f); }
}
