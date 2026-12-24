package dev.nightshade.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** One adjustable value of a module. */
public abstract class Setting {
    public final String name;
    protected Setting(String name) { this.name = name; }
    public abstract JsonElement save();
    public abstract void load(JsonElement e);
    public abstract void reset();

    public static final class Num extends Setting {
        public final double min, max, step, def;
        public final String unit;
        private volatile double v;
        public Num(String name, double def, double min, double max, double step, String unit) { super(name); this.def = v = def; this.min = min; this.max = max; this.step = step; this.unit = unit; }
        public double get() { return v; }
        public float f() { return (float) v; }
        public void set(double x) { if (Double.isNaN(x)) return; v = Math.max(min, Math.min(max, Math.round(x / step) * step)); }
        public String text() { return (step >= 1 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, step < .1 ? "%.2f" : "%.1f", v)) + unit; }
        @Override public JsonElement save() { return new JsonPrimitive(v); }
        @Override public void load(JsonElement e) { set(e.getAsDouble()); }
        @Override public void reset() { v = def; }
    }

    public static final class Bool extends Setting {
        public final boolean def;
        private volatile boolean v;
        public Bool(String name, boolean def) { super(name); this.def = v = def; }
        public boolean get() { return v; }
        public void set(boolean b) { v = b; }
        @Override public JsonElement save() { return new JsonPrimitive(v); }
        @Override public void load(JsonElement e) { v = e.getAsBoolean(); }
        @Override public void reset() { v = def; }
    }

    /** A set of blocks, saved by their ids. */
    public static final class Blocks extends Setting {
        public static final String[] ORES = {"coal_ore", "deepslate_coal_ore", "iron_ore", "deepslate_iron_ore", "copper_ore", "deepslate_copper_ore", "gold_ore", "deepslate_gold_ore", "nether_gold_ore", "redstone_ore", "deepslate_redstone_ore", "lapis_ore", "deepslate_lapis_ore", "emerald_ore", "deepslate_emerald_ore", "diamond_ore", "deepslate_diamond_ore", "nether_quartz_ore", "ancient_debris"};
        public static final String[] RARE = {"diamond_ore", "deepslate_diamond_ore", "emerald_ore", "deepslate_emerald_ore", "ancient_debris"};
        public static final String[] LOOT = {"chest", "trapped_chest", "barrel", "spawner", "trial_spawner", "vault", "ender_chest"};
        private static Map<String, Block> byId;
        /** Every block in the game, mods included, in the game's own order. */
        public static Map<String, Block> all() {
            if (byId == null) { Map<String, Block> m = new LinkedHashMap<>(); for (Block b : BuiltInRegistries.BLOCK) m.put(BuiltInRegistries.BLOCK.getKey(b).toString(), b); byId = m; }
            return byId;
        }
        private final String[] def;
        private volatile Set<Block> v = Set.of();
        private volatile int version;
        public Blocks(String name, String... def) { super(name); this.def = def; reset(); }
        /** Never changes: every edit makes a new set. */
        public Set<Block> get() { return v; }
        public int version() { return version; }
        private void put(Set<Block> s) { v = Collections.unmodifiableSet(s); version++; }
        public void toggle(Block b) { Set<Block> s = new LinkedHashSet<>(v); if (!s.remove(b)) s.add(b); put(s); }
        public void clear() { put(new LinkedHashSet<>()); }
        /** True when every one of these is already picked. */
        public boolean has(String... ids) { for (String i : ids) { Block b = all().get("minecraft:" + i); if (b != null && !v.contains(b)) return false; } return true; }
        /** Adds the whole group, or takes it out when it's all there. */
        public void group(String... ids) { boolean out = has(ids); Set<Block> s = new LinkedHashSet<>(v); for (String i : ids) { Block b = all().get("minecraft:" + i); if (b != null) { if (out) s.remove(b); else s.add(b); } } put(s); }
        @Override public JsonElement save() { JsonArray a = new JsonArray(); all().forEach((id, b) -> { if (v.contains(b)) a.add(id); }); return a; }
        @Override public void load(JsonElement e) { Set<Block> s = new LinkedHashSet<>(); for (JsonElement x : e.getAsJsonArray()) { Block b = all().get(x.getAsString()); if (b != null) s.add(b); } put(s); }
        @Override public void reset() { put(new LinkedHashSet<>()); group(def); }
    }

    public static final class Mode extends Setting {
        public final String[] options;
        private volatile int v;
        public Mode(String name, String... options) { super(name); this.options = options; }
        public String get() { return options[v]; }
        public boolean is(String s) { return options[v].equals(s); }
        public void pick(int i) { v = i; }
        public void next(int by) { v = Math.floorMod(v + by, options.length); }
        @Override public JsonElement save() { return new JsonPrimitive(options[v]); }
        @Override public void load(JsonElement e) { for (int i = 0; i < options.length; i++) if (options[i].equals(e.getAsString())) v = i; }
        @Override public void reset() { v = 0; }
    }
}
