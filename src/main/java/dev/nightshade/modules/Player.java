package dev.nightshade.modules;

import dev.nightshade.core.Client;
import dev.nightshade.core.Module;
import dev.nightshade.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

public final class Player {
    private Player() {}
    public static void add(List<Module> l) { l.addAll(List.of(new God(), new NoHunger(), new AutoTotem(), new AutoTool(), new ChestStealer())); }

    /** Back to what your game mode allows. Creative keeps flying. */
    static void restore(ServerPlayer p) {
        boolean flying = p.getAbilities().flying;
        p.gameMode.getGameModeForPlayer().updatePlayerAbilities(p.getAbilities());
        if (Client.get("fly").active()) p.getAbilities().mayfly = true; // Fly is still on, so stay in the air
        if (p.getAbilities().mayfly && flying) p.getAbilities().flying = true;
        p.onUpdateAbilities();
    }

    static class God extends Module {
        God() { super(Category.PLAYER, "God Mode", "No damage, and mobs ignore you."); }
        @Override protected void apply(ServerPlayer p) { if (!p.getAbilities().invulnerable) { p.getAbilities().invulnerable = true; p.onUpdateAbilities(); } }
        @Override protected void undo(ServerPlayer p) { restore(p); }
    }
    static class NoHunger extends Module {
        NoHunger() { super(Category.PLAYER, "No Hunger", "Your food bar stays full."); }
        @Override protected void apply(ServerPlayer p) { if (p.getFoodData().getFoodLevel() < 20) p.getFoodData().setFoodLevel(20); }
    }
    static class AutoTotem extends Module {
        AutoTotem() { super(Category.PLAYER, "Auto Totem", "Keeps a totem in your off hand."); }
        @Override public void tick(Minecraft mc) {
            var p = mc.player;
            if (p.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || p.containerMenu != p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty()) return;
            for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) {
                mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, i < 9 ? 36 + i : i, 40, ClickType.SWAP, p); // 40 is the off hand
                return;
            }
        }
    }
    static class AutoTool extends Module {
        private int before = -1;
        AutoTool() { super(Category.PLAYER, "Auto Tool", "Picks the fastest tool to mine."); }
        @Override public void tick(Minecraft mc) {
            var inv = mc.player.getInventory();
            boolean mining = mc.screen == null && mc.options.keyAttack.isDown() && mc.hitResult instanceof BlockHitResult r && r.getType() == HitResult.Type.BLOCK;
            if (!mining) { if (before >= 0 && !mc.options.keyAttack.isDown()) { inv.setSelectedSlot(before); before = -1; } return; }
            BlockState s = mc.level.getBlockState(((BlockHitResult) mc.hitResult).getBlockPos());
            int best = inv.getSelectedSlot(); float speed = speed(inv.getItem(best), s);
            for (int i = 0; i < 9; i++) { float v = speed(inv.getItem(i), s); if (v > speed) { speed = v; best = i; } }
            if (best == inv.getSelectedSlot()) return;
            if (before < 0) before = inv.getSelectedSlot();
            inv.setSelectedSlot(best);
        }
        private static float speed(ItemStack i, BlockState s) { return i.isEmpty() ? 1 : i.getDestroySpeed(s); }
        @Override protected void stopped(Minecraft mc) { before = -1; }
    }
    static class ChestStealer extends Module {
        final Setting.Num wait = num("Delay", 1, 0, 10, 1, "t");
        final Setting.Bool close = bool("Close if empty", true);
        private int next, open = -1;
        ChestStealer() { super(Category.PLAYER, "Chest Stealer", "Empties chests you open."); }
        @Override public void tick(Minecraft mc) {
            AbstractContainerMenu m = mc.player.containerMenu;
            int slots = m instanceof ChestMenu c ? c.getRowCount() * 9 : m instanceof ShulkerBoxMenu ? 27 : 0;
            if (slots == 0 || !(mc.screen instanceof AbstractContainerScreen<?>)) { open = -1; return; }
            if (open != m.containerId) { open = m.containerId; next = 4; } // the contents arrive a moment after the screen
            if (next-- > 0) return;
            next = (int) wait.get();
            for (int i = 0; i < slots; i++) if (m.getSlot(i).hasItem()) {
                ItemStack was = m.getSlot(i).getItem().copy();
                mc.gameMode.handleInventoryMouseClick(m.containerId, i, 0, ClickType.QUICK_MOVE, mc.player);
                if (!ItemStack.matches(was, m.getSlot(i).getItem())) return; // moved; otherwise no room for this one, try the next
            }
            if (close.get()) { boolean empty = true; for (int i = 0; i < slots; i++) empty &= !m.getSlot(i).hasItem(); if (empty) mc.player.closeContainer(); }
        }
    }
}
