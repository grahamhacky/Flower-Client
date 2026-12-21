package dev.flowerclient.hud;

import net.minecraft.client.KeyMapping;

/** Smooth zoom while the zoom key is held. */
public final class Zoom {
    private Zoom() {}

    public static KeyMapping key;
    private static float current = 1f;
    private static long last = System.nanoTime();

    public static float factor() {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        Module m = Modules.zoom;
        boolean held = key != null && key.isDown() && m != null && m.enabled;
        float target = held ? 1f / m.opts.get(0).value : 1f;
        current += (target - current) * Math.min(1f, dt * 14f);
        if (Math.abs(current - target) < 0.002f) current = target;
        return current;
    }
}
