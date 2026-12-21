package dev.flowerclient.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

/** Halos and trails, drawn with particles around every player wearing them. */
public final class CosmeticFx {
    private CosmeticFx() {}

    private static final DustParticleOptions GOLD = new DustParticleOptions(0xFFD36B, 0.55f);
    private static final DustParticleOptions GOLD_HOT = new DustParticleOptions(0xFFF3C4, 0.5f);
    private static final DustParticleOptions PINK = new DustParticleOptions(0xF08EAB, 0.6f);
    private static final DustParticleOptions WHITE = new DustParticleOptions(0xFFFFFF, 0.55f);
    private static final DustParticleOptions LEAF = new DustParticleOptions(0x6FA86A, 0.5f);
    private static final DustParticleOptions SKY = new DustParticleOptions(0x9FD6FF, 0.75f);

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;
        Cosmetics.maybeFetch();
        for (AbstractClientPlayer p : level.players()) {
            if (p.isInvisible() || p.isSpectator()) continue;
            Cosmetics.Loadout l = Cosmetics.of(p.getUUID());
            if (l == Cosmetics.Loadout.EMPTY) continue;
            boolean self = p == mc.player;
            if (p.distanceToSqr(mc.player) > 48 * 48) continue;
            boolean firstPerson = self && mc.options.getCameraType().isFirstPerson();
            if (!firstPerson) halo(level, p, l.halo());
            trail(level, p, l.trail());
        }
    }

    private static void halo(ClientLevel level, AbstractClientPlayer p, String halo) {
        if ("none".equals(halo)) return;
        double t = p.tickCount * 0.25;
        double top = p.getY() + p.getBbHeight();
        switch (halo) {
            case "gold" -> {
                for (int i = 0; i < 4; i++) {
                    double a = t + i * Math.PI / 2;
                    level.addParticle(i % 2 == 0 ? GOLD : GOLD_HOT, p.getX() + Math.cos(a) * 0.32, top + 0.32,
                        p.getZ() + Math.sin(a) * 0.32, 0, 0, 0);
                }
            }
            case "crown" -> {
                for (int i = 0; i < 3; i++) {
                    double a = t * 0.4 + i * (Math.PI * 2 / 3);
                    DustParticleOptions c = i == 0 ? PINK : i == 1 ? WHITE : LEAF;
                    level.addParticle(c, p.getX() + Math.cos(a) * 0.36, top + 0.06, p.getZ() + Math.sin(a) * 0.36, 0, 0, 0);
                }
            }
            case "orbit" -> {
                for (int i = 0; i < 3; i++) {
                    double a = t * 1.6 + i * (Math.PI * 2 / 3);
                    level.addParticle(SKY, p.getX() + Math.cos(a) * 0.75, p.getY() + 1.2 + Math.sin(a * 2 + t) * 0.35,
                        p.getZ() + Math.sin(a) * 0.75, 0, 0, 0);
                }
            }
            default -> {}
        }
    }

    private static void trail(ClientLevel level, AbstractClientPlayer p, String trail) {
        if ("none".equals(trail)) return;
        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
        boolean moving = dx * dx + dz * dz > 0.0004;
        if (!moving && p.tickCount % 5 != 0) return;
        var r = p.getRandom();
        double x = p.getX() + (r.nextDouble() - 0.5) * 0.5, y = p.getY() + 0.1, z = p.getZ() + (r.nextDouble() - 0.5) * 0.5;
        switch (trail) {
            case "petals" -> level.addParticle(ParticleTypes.CHERRY_LEAVES, x, y + 0.3, z, 0, 0, 0);
            case "sparks" -> {
                level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.02, 0);
                if (r.nextInt(3) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y + 0.2, z, 0, 0.05, 0);
            }
            case "hearts" -> { if (p.tickCount % 4 == 0) level.addParticle(ParticleTypes.HEART, x, y + 0.4, z, 0, 0.05, 0); }
            default -> {}
        }
    }
}
