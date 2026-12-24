package dev.nightshade.modules;

import dev.nightshade.core.Module;
import dev.nightshade.core.Setting;
import dev.nightshade.mixin.MinecraftAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class World {
    private World() {}
    public static void add(List<Module> l) { l.addAll(List.of(new Scaffold(), new FastBreak(), new FastPlace(), new BlockReach(), new GameSpeed())); }

    static class FastBreak extends Module.Attr {
        final Setting.Num x = num("Speed", 3, 1.5, 50, .5, "x");
        FastBreak() { super(Category.WORLD, "Fast Break", "Mine blocks faster."); change(Attributes.BLOCK_BREAK_SPEED, Operation.ADD_MULTIPLIED_TOTAL, () -> x.get() - 1); }
        @Override public String info() { return x.text(); }
    }
    static class BlockReach extends Module.Attr {
        final Setting.Num far = num("Reach", 8, 5, 32, 1, "");
        BlockReach() { super(Category.WORLD, "Block Reach", "Build from further away."); change(Attributes.BLOCK_INTERACTION_RANGE, Operation.ADD_VALUE, () -> far.get() - 4.5); }
        @Override public String info() { return far.text(); }
    }
    static class FastPlace extends Module {
        final Setting.Num wait = num("Delay", 1, 0, 3, 1, "t");
        FastPlace() { super(Category.WORLD, "Fast Place", "Hold to place blocks quicker."); }
        @Override public void tick(Minecraft mc) {
            if (!(mc.player.getMainHandItem().getItem() instanceof BlockItem)) return;
            MinecraftAccessor a = (MinecraftAccessor) mc;
            if (a.nightshade$getRightClickDelay() > wait.get()) a.nightshade$setRightClickDelay((int) wait.get());
        }
    }
    static class GameSpeed extends Module {
        final Setting.Num x = num("Speed", 1.5, .2, 5, .1, "x");
        GameSpeed() { super(Category.WORLD, "Game Speed", "Speed up or slow the world."); }
        @Override public String info() { return x.text(); }
        @Override protected void apply(ServerPlayer p) { rate(p, 20 * x.f()); }
        @Override protected void undo(ServerPlayer p) { rate(p, 20); }
        private static void rate(ServerPlayer p, float r) { var t = p.level().getServer().tickRateManager(); if (t.tickrate() != r) t.setTickRate(r); }
    }

    static class Scaffold extends Module {
        final Setting.Bool pick = bool("Use hotbar", true), safe = bool("Stop on sneak", true);
        Scaffold() { super(Category.WORLD, "Scaffold", "Builds a path under your feet."); }
        @Override public void tick(Minecraft mc) {
            var p = mc.player;
            if (mc.screen != null || p.isSpectator() || p.getAbilities().flying || safe.get() && p.isCrouching()) return;
            Vec3 v = p.getDeltaMovement();
            for (Vec3 at : new Vec3[]{p.position(), p.position().add(v.x * 2, 0, v.z * 2)}) {
                BlockPos below = BlockPos.containing(at.x, at.y - .9, at.z);
                if (!mc.level.getBlockState(below).canBeReplaced()) continue;
                BlockHitResult on = support(mc, below);
                if (on == null) continue;
                if (!usable(mc, p.getMainHandItem(), below)) {
                    int slot = -1;
                    if (pick.get()) for (int i = 0; i < 9 && slot < 0; i++) if (usable(mc, p.getInventory().getItem(i), below)) slot = i;
                    if (slot < 0) return;
                    p.getInventory().setSelectedSlot(slot);
                }
                if (mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, on).consumesAction()) p.swing(InteractionHand.MAIN_HAND);
                return;
            }
        }
        private static boolean usable(Minecraft mc, ItemStack s, BlockPos at) {
            return s.getItem() instanceof BlockItem b && !(b.getBlock() instanceof FallingBlock) && b.getBlock().defaultBlockState().isCollisionShapeFullBlock(mc.level, at);
        }
        /** A face to place against. If nothing touches the gap (you moved diagonally), one of its neighbours gets filled first. */
        private static BlockHitResult support(Minecraft mc, BlockPos gap) {
            BlockHitResult h = face(mc, gap);
            for (Direction d : Direction.values()) { if (h != null) break; if (d != Direction.UP && mc.level.getBlockState(gap.relative(d)).canBeReplaced()) h = face(mc, gap.relative(d)); }
            return h;
        }
        private static BlockHitResult face(Minecraft mc, BlockPos gap) {
            for (Direction d : Direction.values()) {
                BlockPos n = gap.relative(d);
                if (d == Direction.UP || mc.level.getBlockState(n).canBeReplaced() || mc.level.getBlockEntity(n) != null) continue; // never click a chest open
                Direction side = d.getOpposite();
                return new BlockHitResult(Vec3.atCenterOf(n).add(side.getStepX() * .5, side.getStepY() * .5, side.getStepZ() * .5), side, n, false);
            }
            return null;
        }
    }
}
