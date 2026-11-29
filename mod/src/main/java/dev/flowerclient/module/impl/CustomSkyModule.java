package dev.flowerclient.module.impl;

import dev.flowerclient.module.Category;
import dev.flowerclient.module.Module;

/**
 * Recolours the sky toward a chosen preset (client-side only). Cycle presets
 * from the pause-menu "Sky" button; "Off" disables the recolour.
 */
public class CustomSkyModule extends Module {
    public enum Preset {
        AURORA("Aurora"), SUNSET("Sunset"), MIDNIGHT("Midnight"), VOID("Void"), ROSE("Rose"), DREAM("Dream");
        public final String label;
        Preset(String l) { this.label = l; }
    }

    private Preset preset = Preset.AURORA;

    public CustomSkyModule() { super("Custom Sky", "Recolor the sky with a preset", Category.UTILITY, false); }

    public Preset preset() { return preset; }
    public void setPreset(Preset p) { if (p != null) preset = p; }

    /** Pause-menu cycle: Off -> Aurora -> ... -> Dream -> Off. */
    public void cycle() {
        Preset[] v = Preset.values();
        if (!isEnabled()) { setEnabled(true); preset = v[0]; return; }
        int next = preset.ordinal() + 1;
        if (next >= v.length) setEnabled(false);
        else preset = v[next];
    }

    public String cycleLabel() { return isEnabled() ? "Sky: " + preset.label : "Sky: Off"; }

    public float strength() { return 0.65f; }

    /** Target sky colour (0..1). Aurora drifts over time; the rest are fixed. */
    public float[] skyRgb() {
        switch (preset) {
            case AURORA: {
                double t = System.nanoTime() / 1e9 * 0.15;
                return new float[] {
                        clamp(0.14f + 0.10f * (float) Math.sin(t)),
                        clamp(0.70f + 0.18f * (float) Math.sin(t * 0.7 + 1.0)),
                        clamp(0.72f + 0.20f * (float) Math.sin(t * 0.5 + 2.0)) };
            }
            case SUNSET:   return new float[] { 0.92f, 0.44f, 0.38f };
            case MIDNIGHT: return new float[] { 0.05f, 0.07f, 0.20f };
            case VOID:     return new float[] { 0.24f, 0.09f, 0.32f };
            case ROSE:     return new float[] { 0.93f, 0.55f, 0.70f };
            case DREAM:    return new float[] { 0.55f, 0.45f, 0.85f };
            default:       return new float[] { 1f, 1f, 1f };
        }
    }

    private static float clamp(float v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }
}
