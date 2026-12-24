package dev.nightshade.modules;

import dev.nightshade.core.Module;
import dev.nightshade.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * Leaves every block out of the world's picture except the ones you chose. The mixins only answer differently on
 * a thread that is building a chunk's picture right now, so light, physics and the saved world never notice.
 */
public final class Xray extends Module {
    public final Setting.Blocks blocks;
    private final Setting.Bool lava;

    /** What still shows, or null while X-Ray is off. Never changed once published, so any thread may read it. */
    private static volatile Set<Block> visible;
    private static volatile boolean showLava;
    private static final ThreadLocal<int[]> BUILDING = ThreadLocal.withInitial(() -> new int[1]);
    private int seen = -1; private boolean seenLava;

    public Xray() {
        super(Category.VISUAL, "X-Ray", "See ores through the ground.");
        key = 88; // X
        blocks = new Setting.Blocks("Blocks you see", Setting.Blocks.ORES); settings.add(blocks);
        lava = bool("Show lava", true);
    }
    @Override public String info() { return String.valueOf(blocks.get().size()); }

    public static void enter() { BUILDING.get()[0]++; }
    public static void exit() { int[] d = BUILDING.get(); if (d[0] > 0) d[0]--; }
    public static boolean showing() { return visible != null; }
    public static boolean building() { return visible != null && BUILDING.get()[0] > 0; }
    public static boolean hides(BlockState s) { Set<Block> v = visible; return v != null && BUILDING.get()[0] > 0 && !v.contains(s.getBlock()); }
    public static boolean keepsLava() { return showLava; }

    /** Every tick, on or off: redraws the world only when what should show has changed. */
    @Override public void sync(Minecraft mc) {
        boolean on = active();
        if (on == (visible != null) && (!on || seen == blocks.version() && seenLava == lava.get())) return;
        seen = blocks.version(); seenLava = showLava = lava.get();
        visible = on ? blocks.get() : null;
        if (mc.level != null) mc.levelRenderer.allChanged();
    }
    /** Leaving a world, so the next one is never drawn with X-Ray by accident. */
    public static void off() { visible = null; }
}
