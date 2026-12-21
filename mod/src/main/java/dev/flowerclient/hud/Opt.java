package dev.flowerclient.hud;

/** One extra setting on a module: a number with a range, or a switch when min..max is 0..1 with step 1. */
public final class Opt {
    public final String id, label, unit;
    public final float min, max, step, def;
    public float value;

    public Opt(String id, String label, float def, float min, float max, float step, String unit) {
        this.id = id; this.label = label; this.def = def; this.min = min; this.max = max; this.step = step; this.unit = unit;
        this.value = def;
    }

    public boolean isSwitch() { return min == 0 && max == 1 && step == 1; }
    public boolean on() { return value >= 0.5f; }
    public void set(float v) { value = Math.max(min, Math.min(max, Math.round(v / step) * step)); }
    public String text() {
        String n = step < 1 ? String.format(java.util.Locale.ROOT, "%.1f", value) : String.valueOf(Math.round(value));
        return n + (unit.isEmpty() ? "" : " " + unit);
    }
}
