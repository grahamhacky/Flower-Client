package dev.flowerclient.module.impl;

import dev.flowerclient.module.Category;
import dev.flowerclient.module.Module;

/**
 * Tints the sky toward a slow aurora that drifts between teal, green and blue.
 * Only the sky colour is changed (client-side); the world and server are untouched.
 */
public class CustomSkyModule extends Module {
    public CustomSkyModule() { super("Custom Sky", "Tints the sky with a slow aurora", Category.UTILITY, false); }

    /** Aurora colour, components 0..1, slowly cycling over time. */
    public float[] skyRgb() {
        double t = System.nanoTime() / 1e9 * 0.15;
        float r = 0.14f + 0.10f * (float) Math.sin(t);
        float g = 0.70f + 0.18f * (float) Math.sin(t * 0.7 + 1.0);
        float b = 0.72f + 0.20f * (float) Math.sin(t * 0.5 + 2.0);
        return new float[] { clamp(r), clamp(g), clamp(b) };
    }

    /** How strongly to blend toward the aurora (0 = vanilla, 1 = full). */
    public float strength() { return 0.6f; }

    private static float clamp(float v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }
}
