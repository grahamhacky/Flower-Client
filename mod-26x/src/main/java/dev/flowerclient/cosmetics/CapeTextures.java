package dev.flowerclient.cosmetics;

import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Animated capes: each cape is 8 frames in assets/flowerclient/textures/cape, swapped ~7 times a second. */
public final class CapeTextures {
    private CapeTextures() {}

    private static final int FRAMES = 8;
    private static final long FRAME_MS = 140;
    private static final Map<String, ClientAsset.Texture[]> CACHE = new HashMap<>();

    public static ClientAsset.Texture current(String cape) {
        if (cape == null || "none".equals(cape)) return null;
        ClientAsset.Texture[] frames = CACHE.computeIfAbsent(cape, c -> {
            ClientAsset.Texture[] arr = new ClientAsset.Texture[FRAMES];
            for (int i = 0; i < FRAMES; i++) {
                arr[i] = new ClientAsset.ResourceTexture(
                    Identifier.fromNamespaceAndPath("flowerclient", "cape/" + c + "_" + i),
                    Identifier.fromNamespaceAndPath("flowerclient", "textures/cape/" + c + "_" + i + ".png"));
            }
            return arr;
        });
        return frames[(int) ((System.currentTimeMillis() / FRAME_MS) % FRAMES)];
    }
}
