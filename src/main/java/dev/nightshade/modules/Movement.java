package dev.nightshade.modules;

import dev.nightshade.core.Module;
import dev.nightshade.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class Movement {
    private Movement() {}
    public static void add(List<Module> l) { l.addAll(List.of(new Sprint(), new Speed(), new Fly(), new HighJump(), new LowGravity(), new Step(), new Spider(), new NoFall())); }

    static class Sprint extends Module {
        Sprint() { super(Category.MOVEMENT, "Sprint", "Always run when you go forward."); }
        @Override public void tick(Minecraft mc) {
            var p = mc.player;
            if (mc.options.keyUp.isDown() && !p.isSprinting() && !p.isCrouching() && !p.isUsingItem() && !p.horizontalCollision && p.getFoodData().getFoodLevel() > 6) p.setSprinting(true);
        }
    }
    static class Speed extends Module.Attr {
        final Setting.Num x = num("Speed", 1.5, 1.1, 5, .1, "x");
        Speed() { super(Category.MOVEMENT, "Speed", "Walk and run faster."); change(Attributes.MOVEMENT_SPEED, Operation.ADD_MULTIPLIED_TOTAL, () -> x.get() - 1); }
        @Override public String info() { return x.text(); }
    }
    static class Fly extends Module {
        final Setting.Num x = num("Speed", 1, .5, 10, .5, "x");
        Fly() { super(Category.MOVEMENT, "Fly", "Double-tap jump, like Creative."); }
        @Override public String info() { return x.text(); }
        @Override protected void apply(ServerPlayer p) {
            Abilities a = p.getAbilities(); float v = .05f * x.f();
            if (a.mayfly && a.getFlyingSpeed() == v) return;
            a.mayfly = true; a.setFlyingSpeed(v); p.onUpdateAbilities();
        }
        @Override protected void undo(ServerPlayer p) { p.getAbilities().setFlyingSpeed(.05f); Player.restore(p); p.resetFallDistance(); }
    }
    static class HighJump extends Module.Attr {
        final Setting.Num x = num("Power", 1.5, 1.1, 4, .1, "x");
        HighJump() { super(Category.MOVEMENT, "High Jump", "Jump much higher."); change(Attributes.JUMP_STRENGTH, Operation.ADD_MULTIPLIED_TOTAL, () -> x.get() - 1); }
        @Override public String info() { return x.text(); }
    }
    static class LowGravity extends Module.Attr {
        final Setting.Num g = num("Gravity", 40, 5, 95, 5, "%");
        LowGravity() { super(Category.MOVEMENT, "Low Gravity", "Fall slowly, like on the moon."); change(Attributes.GRAVITY, Operation.ADD_MULTIPLIED_TOTAL, () -> g.get() / 100 - 1); }
        @Override public String info() { return g.text(); }
    }
    static class Step extends Module.Attr {
        final Setting.Num h = num("Height", 1, 1, 5, .5, "");
        Step() { super(Category.MOVEMENT, "Step", "Walk straight up blocks."); change(Attributes.STEP_HEIGHT, Operation.ADD_VALUE, () -> h.get() - .6); }
        @Override public String info() { return h.text(); }
    }
    static class Spider extends Module {
        final Setting.Num v = num("Climb speed", .2, .1, 1, .05, "");
        Spider() { super(Category.MOVEMENT, "Spider", "Climb any wall you walk into."); }
        @Override public void tick(Minecraft mc) {
            if (!mc.player.horizontalCollision || !mc.options.keyUp.isDown() || mc.player.isCrouching()) return;
            Vec3 d = mc.player.getDeltaMovement();
            mc.player.setDeltaMovement(d.x, v.get(), d.z);
        }
        @Override protected void apply(ServerPlayer p) { if (p.horizontalCollision) p.resetFallDistance(); }
    }
    static class NoFall extends Module.Attr {
        NoFall() { super(Category.MOVEMENT, "No Fall", "Falling never hurts."); change(Attributes.FALL_DAMAGE_MULTIPLIER, Operation.ADD_MULTIPLIED_TOTAL, () -> -1); }
    }
}
