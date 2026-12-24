package dev.nightshade.modules;

import dev.nightshade.core.Module;
import dev.nightshade.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/** A module that picks mobs, or friends in your world. Pets, villagers and anything with a name tag are always left alone. */
public abstract class Targets extends Module {
    protected Setting.Bool hostile, neutral, passive, players;
    protected Targets(Category c, String name, String desc) { super(c, name, desc); }
    /** Called last in a constructor, so these come under the module's own settings. */
    protected void kinds(boolean h, boolean n, boolean p) { kinds(h, n, p, false); }
    protected void kinds(boolean h, boolean n, boolean p, boolean who) { hostile = bool("Hostile mobs", h); neutral = bool("Neutral mobs", n); passive = bool("Animals", p); players = bool("Players", who); }

    public enum Kind { HOSTILE, NEUTRAL, PASSIVE, PLAYER, SPARED, NONE }
    public static Kind kind(Entity e) {
        if (e instanceof net.minecraft.world.entity.player.Player p) return p == Minecraft.getInstance().player || p.isSpectator() || !p.isAlive() ? Kind.NONE : Kind.PLAYER;
        if (!(e instanceof Mob m) || !m.isAlive()) return Kind.NONE;
        if (m.hasCustomName() || m instanceof OwnableEntity o && o.getOwnerReference() != null || m.getType() == EntityType.VILLAGER || m.getType() == EntityType.WANDERING_TRADER) return Kind.SPARED;
        return m instanceof NeutralMob ? Kind.NEUTRAL : m instanceof Enemy ? Kind.HOSTILE : Kind.PASSIVE;
    }
    protected boolean wants(Entity e) {
        return switch (kind(e)) { case HOSTILE -> hostile.get(); case NEUTRAL -> neutral.get(); case PASSIVE -> passive.get(); case PLAYER -> players.get(); default -> false; };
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
