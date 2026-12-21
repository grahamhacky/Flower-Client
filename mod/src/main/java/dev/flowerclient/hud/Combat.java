package dev.flowerclient.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the PvP modules show. It only watches: your own attacks, who gets hurt and totem animations the
 * server already sends to everyone. Nothing here changes how you attack.
 */
public final class Combat {
    private Combat() {}

    public static LivingEntity target;
    public static long targetAt, hitAt, comboAt;
    public static double reach;
    public static int combo;
    private static final Map<UUID, Integer> POPS = new HashMap<>();
    private static int lastTargetHurt, lastSelfHurt;
    private static UUID lastVictim;

    public static void onAttack(Minecraft mc, Entity e) {
        if (!(e instanceof LivingEntity le) || mc.player == null) return;
        long now = System.currentTimeMillis();
        target = le; targetAt = now; hitAt = now;
        Vec3 eye = mc.player.getEyePosition();
        if (mc.hitResult instanceof EntityHitResult r && r.getEntity() == e) reach = r.getLocation().distanceTo(eye);
        else {
            AABB b = e.getBoundingBox();
            double x = Math.max(b.minX, Math.min(b.maxX, eye.x)), y = Math.max(b.minY, Math.min(b.maxY, eye.y)), z = Math.max(b.minZ, Math.min(b.maxZ, eye.z));
            reach = new Vec3(x, y, z).distanceTo(eye);
        }
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) { reset(); return; }
        long now = System.currentTimeMillis();
        if (target != null) {
            // a hit counts when the target actually takes it, not when you click
            int hurt = target.hurtTime;
            if (hurt > lastTargetHurt && now - hitAt < 700) {
                combo = target.getUUID().equals(lastVictim) ? combo + 1 : 1;
                lastVictim = target.getUUID();
                comboAt = now;
            }
            lastTargetHurt = hurt;
            if (!target.isAlive() || target.isRemoved()) { POPS.remove(target.getUUID()); target = null; lastTargetHurt = 0; }
        }
        int self = mc.player.hurtTime;
        if (self > lastSelfHurt) combo = 0; // getting hit ends the combo
        lastSelfHurt = self;
        if (!mc.player.isAlive()) { POPS.remove(mc.player.getUUID()); combo = 0; }
    }

    public static void onTotem(Entity e) { if (e != null) POPS.merge(e.getUUID(), 1, Integer::sum); }
    public static int pops(Entity e) { return e == null ? 0 : POPS.getOrDefault(e.getUUID(), 0); }

    public static void reset() { target = null; combo = 0; POPS.clear(); lastVictim = null; lastTargetHurt = lastSelfHurt = 0; }
}
