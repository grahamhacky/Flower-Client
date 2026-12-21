package dev.flowerclient.hud;

import dev.flowerclient.mixin.OverlayTextureAccessor;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;

/** Recolours the overlay Minecraft tints hurt entities with. Only touched when the setting changes. */
public final class HitTint {
    private HitTint() {}
    public static boolean dirty = true;
    private static boolean tinted;

    static void apply(Minecraft mc) {
        if (!dirty || Modules.hitColor == null) return;
        dirty = false;
        Module m = Modules.hitColor;
        if (!m.enabled && !tinted) return;
        DynamicTexture tex = ((OverlayTextureAccessor) mc.gameRenderer.overlayTexture()).flower$texture();
        NativeImage img = tex.getPixels();
        if (img == null) return;
        // vanilla uses 0xB2FF0000; the alpha is how much of the skin shows through, so more strength = less alpha
        int argb = m.enabled ? (Math.round(255 * (1 - m.opts.get(0).value / 100f * 0.9f)) << 24) | (m.color & 0xFFFFFF) : 0xB2FF0000;
        for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setPixel(x, y, argb);
        tex.upload();
        tinted = m.enabled;
    }
}
