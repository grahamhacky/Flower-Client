package dev.nightshade.modules;

import dev.nightshade.core.Module;
import dev.nightshade.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** A module that picks other players. Mobs are never touched. */
public abstract class Targets extends Module {
    protected Setting.Bool only;
    protected Targets(Category c, String name, String desc) { super(c, name, desc); }
    /** Called last in a constructor, so it comes under the module's own settings. */
    protected void players() { only = bool("Picked in Troll only", false); }

    protected boolean wants(Entity e) {
        return e instanceof net.minecraft.world.entity.player.Player p && p != Minecraft.getInstance().player && p.isAlive() && !p.isSpectator() && (!only.get() || Friends.picked(p.getUUID()));
    }

    /** From your eyes to the closest part of it, which is how the game measures reach. */
    public static double distance(Minecraft mc, Entity e) { return Math.sqrt(e.getBoundingBox().distanceToSqr(mc.player.getEyePosition())); }
    /** How far to turn to look at its middle: yaw, pitch. */
    public static float[] turn(Minecraft mc, Entity e, float partial) {
        Vec3 d = e.getPosition(partial).add(0, e.getBbHeight() * .6, 0).subtract(mc.player.getEyePosition(partial));
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        return new float[]{Mth.wrapDegrees(yaw - mc.player.getYRot()), pitch - mc.player.getXRot()};
    }
    protected LivingEntity find(Minecraft mc, double range, double fov, boolean walls, String by) {
        LivingEntity best = null; double score = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!wants(e)) continue;
            double d = distance(mc, e);
            if (d > range) continue;
            float[] t = turn(mc, e, 1);
            double angle = Math.hypot(t[0], t[1]);
            if (angle > fov / 2 || !walls && !mc.player.hasLineOfSight(e)) continue;
            LivingEntity l = (LivingEntity) e;
            double s = by.equals("Weakest") ? l.getHealth() : by.equals("Crosshair") ? angle : d;
            if (s < score) { score = s; best = l; }
        }
        return best;
    }

    /** What the target panel shows. */
    public static LivingEntity shown; public static long shownAt;
    public static void show(LivingEntity e) { shown = e; shownAt = System.currentTimeMillis(); }
}
