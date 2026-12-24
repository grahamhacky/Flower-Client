package dev.nightshade.modules;

import dev.nightshade.core.Module;
import dev.nightshade.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.EntityHitResult;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class Combat {
    private Combat() {}
    public static void add(List<Module> l) { l.addAll(List.of(new KillAura(), new TriggerBot(), new AutoClicker(), new AimAssist(), new Reach(), new NoCooldown(), new Velocity())); }

    static void hit(Minecraft mc, Entity e) {
        mc.gameMode.attack(mc.player, e);
        mc.player.swing(InteractionHand.MAIN_HAND);
        if (e instanceof LivingEntity l) Targets.show(l);
    }
    static boolean busy(Minecraft mc) { return mc.screen != null || mc.player.isSpectator() || mc.player.isUsingItem() || !mc.player.isAlive(); }

    static class KillAura extends Targets {
        final Setting.Num range = num("Range", 4, 1, 6, .1, ""), fov = num("Angle", 360, 30, 360, 10, "°"), charge = num("Charge", 100, 10, 100, 5, "%");
        final Setting.Mode by = mode("Target", "Closest", "Weakest", "Crosshair");
        final Setting.Bool turn = bool("Look at it", false), walls = bool("Through walls", false);
        KillAura() { super(Category.COMBAT, "Kill Aura", "Hits players near you."); players(); }
        @Override public String info() { return range.text(); }
        @Override public void tick(Minecraft mc) {
            if (busy(mc)) return;
            LivingEntity e = find(mc, range.get(), fov.get(), walls.get(), by.get());
            if (e == null) return;
            if (turn.get()) { float[] t = turn(mc, e, 1); mc.player.turn(t[0] / .15, t[1] / .15); }
            if (mc.player.getAttackStrengthScale(.5f) >= charge.get() / 100 - 1e-3 && e.hurtTime <= 1) hit(mc, e);
        }
    }

    static class TriggerBot extends Targets {
        final Setting.Num delay = num("Delay", 1, 0, 10, 1, "t");
        final Setting.Bool charged = bool("Full charge", true);
        private int on;
        TriggerBot() { super(Category.COMBAT, "Trigger Bot", "Hits a player you aim at."); players(); }
        @Override public void tick(Minecraft mc) {
            if (busy(mc) || !(mc.hitResult instanceof EntityHitResult r) || !wants(r.getEntity())) { on = 0; return; }
            if (on++ < delay.get() || charged.get() && mc.player.getAttackStrengthScale(.5f) < .999f) return;
            on = 0; hit(mc, r.getEntity());
        }
    }

    static class AutoClicker extends Module {
        final Setting.Num cps = num("Clicks", 12, 1, 20, 1, "/s"), vary = num("Randomness", 20, 0, 60, 5, "%");
        private double due;
        AutoClicker() { super(Category.COMBAT, "Auto Clicker", "Hold attack on a player."); }
        @Override public String info() { return cps.text(); }
        @Override public void tick(Minecraft mc) {
            if (busy(mc) || !mc.options.keyAttack.isDown() || !(mc.hitResult instanceof EntityHitResult r) || !(r.getEntity() instanceof net.minecraft.world.entity.player.Player)) { due = 0; return; }
            double v = vary.get() / 100;
            due += cps.get() / 20 * (v == 0 ? 1 : ThreadLocalRandom.current().nextDouble(1 - v, 1 + v));
            if (due < 1) return;
            due = Math.min(1, due - 1); hit(mc, r.getEntity());
        }
    }

    static class AimAssist extends Targets {
        final Setting.Num speed = num("Strength", 4, 1, 12, .5, ""), range = num("Range", 5, 1, 10, .5, ""), fov = num("Angle", 90, 10, 180, 10, "°");
        final Setting.Bool click = bool("While attacking", false);
        AimAssist() { super(Category.COMBAT, "Aim Assist", "Pulls your aim onto a player."); players(); }
        private LivingEntity at;
        @Override public void tick(Minecraft mc) { at = busy(mc) || click.get() && !mc.options.keyAttack.isDown() ? null : find(mc, range.get(), fov.get(), false, "Crosshair"); }
        @Override protected void stopped(Minecraft mc) { at = null; }
        @Override public void frame(GuiGraphics g, Minecraft mc, float partial, float dt) {
            if (at == null || !at.isAlive() || at.isRemoved() || mc.screen != null || mc.isPaused()) return;
            float[] t = turn(mc, at, partial);
            if (Math.hypot(t[0], t[1]) < 1.5) return;
            double k = 1 - Math.exp(-speed.get() * dt); // by time, so it feels the same at any FPS
            mc.player.turn(t[0] * k / .15, t[1] * k / .15);
        }
    }

    static class Reach extends Module.Attr {
        final Setting.Num far = num("Attack reach", 5, 3, 12, .5, "");
        Reach() { super(Category.COMBAT, "Reach", "Hit from further away."); change(Attributes.ENTITY_INTERACTION_RANGE, Operation.ADD_VALUE, () -> far.get() - 3); }
        @Override public String info() { return far.text(); }
    }
    static class NoCooldown extends Module.Attr {
        NoCooldown() { super(Category.COMBAT, "No Cooldown", "Full power every hit, like 1.8."); change(Attributes.ATTACK_SPEED, Operation.ADD_VALUE, () -> 1000); }
    }
    static class Velocity extends Module.Attr {
        final Setting.Num cut = num("Less knockback", 100, 0, 100, 5, "%");
        Velocity() {
            super(Category.COMBAT, "Velocity", "Takes away knockback.");
            change(Attributes.KNOCKBACK_RESISTANCE, Operation.ADD_VALUE, () -> cut.get() / 100);
            change(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, Operation.ADD_VALUE, () -> cut.get() / 100);
        }
        @Override public String info() { return cut.text(); }
    }
}
