package dev.flowerclient.mixin;

import dev.flowerclient.title.FlowerTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Swaps the vanilla title screen for Flower's whenever the game opens it. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true, require = 0)
    private Screen flower$title(Screen screen) {
        if (screen == null || screen.getClass() != TitleScreen.class) return screen;
        if (FlowerTitleScreen.bypassOnce) { FlowerTitleScreen.bypassOnce = false; return screen; }
        return new FlowerTitleScreen();
    }
}
