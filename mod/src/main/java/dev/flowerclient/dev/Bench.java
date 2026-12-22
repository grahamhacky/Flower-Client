package dev.flowerclient.dev;

import dev.flowerclient.hud.Module;
import dev.flowerclient.hud.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Arrays;

/**
 * CI only (-Dflower.autotest=bench): builds the same busy scene every time, turns the camera at a steady speed and
 * measures every frame, with Flower's HUD on and off in turn. Does nothing in a normal game.
 */
public final class Bench {
    private Bench() {}
    public static final boolean ON = System.getProperty("flower.autotest", "").equals("bench");
    private static final long WARM = 14_000, PHASE = 9_000;
    private static int ticks = -1;
    private static long start, last, hudNs, hudN;
    private static final long[][] times = new long[2][200_000];
    private static final int[] n = new int[2];
    private static final java.util.Map<String, Long> PARTS = new java.util.TreeMap<>();

    public static void init() { if (ON) ClientTickEvents.END_CLIENT_TICK.register(Bench::tick); }

    private static void cmd(Minecraft mc, String c) { var s = mc.getSingleplayerServer(); s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "execute as @a at @s run " + c)); }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        ticks++;
        if (ticks == 20) for (String c : new String[]{"time set noon", "weather clear", "gamerule advance_time false", "gamerule doDaylightCycle false", "gamerule spawn_mobs false", "gamerule doMobSpawning false", "kill @e[type=!player]", "gamemode creative @a",
            "fill ~-6 ~14 ~-6 ~6 ~14 ~6 glass", "tp @a ~ ~15 ~ 0 25", "effect give @a speed 900 1", "item replace entity @a armor.chest with netherite_chestplate[damage=200]", "item replace entity @a armor.head with diamond_helmet", "give @a diamond_sword", "give @a totem_of_undying 3"}) cmd(mc, c);
        if (ticks == 60) {
            for (String m : new String[]{"counter", "coords", "effects", "armor", "keystrokes", "fps", "ping", "cps", "direction", "biome"}) Modules.get(m).setEnabled(true);
            cmd(mc, "fill ~4 ~ ~-6 ~4 ~4 ~6 chest"); // 65 chests on one side
            cmd(mc, "fill ~-14 ~-8 ~-5 ~-24 ~-3 ~5 stone hollow"); // a closed room full of mobs nobody can see
            for (int i = 0; i < 70; i++) cmd(mc, "summon zombie ~" + (-15 - i % 9) + " ~-7 ~" + (-4 + i / 9) + " {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
            for (int i = 0; i < 24; i++) cmd(mc, "summon zombie ~" + (-5 + i % 8) + " ~ ~" + (-5 + i / 8 * 2) + " {NoAI:1b,PersistenceRequired:1b,Silent:1b}"); // and a crowd you can
        }
        if (ticks == 100) { mc.setScreen(null); start = System.currentTimeMillis(); }
    }

    public static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime(), t = start == 0 ? -1 : System.currentTimeMillis() - start - WARM;
        int phase = t < 0 ? 0 : (int) (t / PHASE), off = phase % 2;
        if (start != 0) { mc.player.setYRot((System.currentTimeMillis() - start) % 10_000 / 10_000f * 360); mc.player.setXRot(12); }
        if (t > 0 && t % PHASE > 400 && last != 0 && n[off] < times[off].length) times[off][n[off]++] = now - last; // skips the switch itself
        last = now;
        if (phase >= 6) { report(mc); start = 0; last = 0; return; }
        if (off == 0) { long a = System.nanoTime();
            Modules.layout(mc);
            for (Module m : Modules.ALL) if (m.enabled && m.isHud() && m.visible(mc, System.currentTimeMillis())) { long b = System.nanoTime(); m.show(g, mc, System.currentTimeMillis()); if (t > 0) PARTS.merge(m.id, System.nanoTime() - b, Long::sum); }
            if (t > 0) { hudNs += System.nanoTime() - a; hudN++; } }
    }

    private static String stats(int k) {
        long[] a = Arrays.copyOf(times[k], n[k]); Arrays.sort(a);
        double sum = 0, slow = 0; for (long x : a) sum += x;
        int one = Math.max(1, a.length / 100); for (int i = a.length - one; i < a.length; i++) slow += a[i];
        return String.format(java.util.Locale.ROOT, "fps %.1f low1 %.1f max_ms %.0f frames %d", a.length / (sum / 1e9), one / (slow / 1e9), a[a.length - 1] / 1e6, a.length);
    }
    private static void report(Minecraft mc) {
        System.out.println("[bench] hud-on  " + stats(0) + String.format(java.util.Locale.ROOT, " hud_us %.0f", hudNs / 1e3 / Math.max(1, hudN)));
        System.out.println("[bench] hud-off " + stats(1));
        StringBuilder p = new StringBuilder("[bench] parts_us"); PARTS.forEach((k, v) -> p.append(" ").append(k).append(" ").append(Math.round(v / 1e2 / Math.max(1, hudN)) / 10f)); System.out.println(p);
        System.out.println("[bench] entities " + mc.level.getEntityCount() + " options " + mc.options.cloudStatus().get() + " leaves " + mc.options.cutoutLeaves().get() + " dist " + mc.options.renderDistance().get() + " vsync " + mc.options.enableVsync().get());
        net.minecraft.client.Screenshot.grab(mc.gameDirectory, "bench.png", mc.getMainRenderTarget(), 1, c -> mc.execute(mc::stop));
    }
}
