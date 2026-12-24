package dev.nightshade.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("rightClickDelay") int nightshade$getRightClickDelay();
    @Accessor("rightClickDelay") void nightshade$setRightClickDelay(int ticks);
}
