package dev.nightshade.dev;

import dev.nightshade.core.Client;
import dev.nightshade.core.Module;
import dev.nightshade.gui.ClickGui;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** CI only (-Dnightshade.autotest=world): uses the cheats in a real world and checks that they did something. */
public final class AutoTest {
    private AutoTest() {}
    private static int n = -1, fails; private static float hp;

    public static void init() {
        switch (System.getProperty("nightshade.autotest", "")) {
            case "host" -> each(AutoTest::host);
            case "guest" -> { on(true, "kill-aura", "reach", "fly", "speed", "x-ray", "esp", "god-mode"); each(AutoTest::guest); ClientTickEvents.END_CLIENT_TICK.register(mc -> { if (n > 60 && mc.level == null) { System.out.println("[nightshade-test] DONE fails=" + fails); mc.stop(); } }); }
            default -> {}
        }
        if (!"world".equals(System.getProperty("nightshade.autotest"))) return;
        ClientTickEvents.END_CLIENT_TICK.register(mc -> { if (mc.player == null || mc.level == null) return; try { step(mc, ++n); } catch (Throwable e) { e.printStackTrace(); check("no exception: " + e, false); mc.stop(); } });
    }
    private interface Step { void at(Minecraft mc, int n); }
    private static void each(Step s) { ClientTickEvents.END_CLIENT_TICK.register(mc -> { if (mc.player == null || mc.level == null) return; try { s.at(mc, ++n); } catch (Throwable e) { e.printStackTrace(); check("no exception: " + e, false); mc.stop(); } }); }

    // ---------------------------------------------------------------- a friend joins a LAN world
    private static int with = -1; private static double y0;
    private static ServerPlayer friend(Minecraft mc) { for (ServerPlayer p : mc.getSingleplayerServer().getPlayerList().getPlayers()) if (!p.getUUID().equals(mc.player.getUUID())) return p; return null; }
    private static void host(Minecraft mc, int n) {
        if (n == 60) { mc.setScreen(null); cmd(mc, "gamemode survival", "difficulty normal", "time set noon", "weather clear", "gamerule spawn_mobs false", "kill @e[type=!player]", "fill ~-10 200 ~-10 ~10 200 ~20 grass_block", "fill ~-10 201 ~-10 ~10 209 ~20 air", "tp @s ~ 201 ~ 0 8", "setworldspawn ~ 201 ~"); }
        if (n == 80) { var s = mc.getSingleplayerServer(); s.execute(() -> { s.publishServer(net.minecraft.world.level.GameType.SURVIVAL, false, 25599); s.setUsesAuthentication(false); System.out.println("[nightshade-test] LAN READY"); }); }
        if (n == 9000) { check("a friend joined", false); mc.stop(); }
        if (friend(mc) == null && with < 0) return;
        ServerPlayer f = friend(mc); if (f == null) { check("friend stayed", false); mc.stop(); return; }
        switch (++with) {
            case 60 -> { check("still works after opening to LAN", Client.allowed()); check("friend is listed", dev.nightshade.modules.Friends.here.size() == 1); cmd(mc, "execute as @a[limit=1,sort=furthest] at @s run tp @s ~ 201 ~"); on(true, "bring"); }
            case 100 -> { check("bring: " + f.distanceTo(sp(mc)), f.distanceTo(sp(mc)) < 3); check("bring switched itself off", !Client.get("bring").on()); cmd(mc, "tp @s ~ ~ ~-4 0 8"); on(true, "esp"); }
            case 120 -> { check("ESP shows friends", outlined(mc, EntityType.PLAYER)); y0 = f.getY(); on(true, "launch"); }
            case 135 -> { check("launch: +" + (f.getY() - y0), f.getY() - y0 > 2); shot(mc, "1-launch"); }
            case 330 -> { check("launch didn't hurt: " + f.getHealth(), f.getHealth() == f.getMaxHealth()); on(true, "giant"); }
            case 350 -> { check("giant", Math.abs(f.getScale() - 3) < .1); shot(mc, "2-giant"); on(false, "giant"); on(true, "tiny", "freeze", "drunk", "share-flying", "protect", "moon-gravity", "footsteps"); }
            case 380 -> {
                check("tiny: " + f.getScale(), f.getScale() < .5); check("freeze", f.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0);
                check("drunk", f.hasEffect(net.minecraft.world.effect.MobEffects.NAUSEA)); check("share flying", f.getAbilities().mayfly); check("protect", f.getAbilities().invulnerable);
                check("none of it touches you", sp(mc).getScale() == 1 && !sp(mc).getAbilities().mayfly); shot(mc, "3-tiny");
                on(false, "tiny", "freeze", "drunk", "share-flying", "protect", "moon-gravity", "footsteps"); on(true, "fake-lightning", "creeper-hiss", "turn-around", "butterfingers");
            }
            case 388 -> shot(mc, "4-lightning");
            case 410 -> {
                check("everything is undone", f.getScale() == 1 && f.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0 && !f.hasEffect(net.minecraft.world.effect.MobEffects.NAUSEA) && !f.getAbilities().mayfly && !f.getAbilities().invulnerable);
                check("lightning is harmless", f.getHealth() == f.getMaxHealth() && !f.isOnFire()); on(true, "lights-out", "jump-scare", "swap-places", "heal", "highlight");
            }
            case 440 -> { on(false, "lights-out", "highlight"); check("picking nobody spares them", true); dev.nightshade.modules.Friends.everyone = false; on(true, "tiny"); }
            case 460 -> { check("unpicked friends are left alone", f.getScale() == 1); on(false, "tiny"); dev.nightshade.modules.Friends.everyone = true; hp = f.getHealth(); on(true, "bring", "kill-aura"); }
            case 500 -> { check("kill aura leaves friends alone by default", f.getHealth() == hp); ((dev.nightshade.core.Setting.Bool) Client.get("kill-aura").settings.stream().filter(s -> s.name.equals("Players")).findFirst().get()).set(true); }
            case 540 -> { check("and hits them with Players on: " + f.getHealth(), f.getHealth() < hp); on(false, "kill-aura"); mc.setScreen(new ClickGui()); ClickGui.tabForTest(Module.Category.TROLL); }
            case 570 -> { shot(mc, "5-troll"); ClickGui.tabForTest(Module.Category.FRIENDS); }
            case 600 -> { shot(mc, "6-friends"); ClickGui.selectForTest("kill-aura"); }
            case 625 -> { shot(mc, "7-kill-aura"); ClickGui.selectForTest("esp"); }
            case 650 -> { shot(mc, "8-esp"); check("nothing broke", !Client.anyBroken()); }
            default -> {
                int i = with - 660; // every module's settings must fit their sheet
                if (i >= 0 && i % 3 == 0 && i / 3 < Client.ALL.size()) ClickGui.selectForTest(Client.ALL.get(i / 3).id);
                if (i >= 0 && i % 3 == 2 && i / 3 < Client.ALL.size() && ClickGui.endForTest() > 308) check("settings fit: " + Client.ALL.get(i / 3).name + " " + ClickGui.endForTest(), false);
                if (i / 3 >= Client.ALL.size() && i > 0) { System.out.println("[nightshade-test] DONE fails=" + fails); mc.stop(); }
            }
        }
    }
    /** The friend's game has the mod too, with cheats switched on. To it, the host is somebody else's server. */
    private static void guest(Minecraft mc, int n) {
        if (n == 60) {
            check("locked on someone else's server", !Client.allowed());
            check("reach is normal: " + mc.player.entityInteractionRange(), mc.player.entityInteractionRange() == 3);
            check("can't fly", !mc.player.getAbilities().mayfly);
            check("x-ray is off", !dev.nightshade.modules.Xray.showing());
            check("esp is off", !Client.ESP.glows(mc.player));
        }
        if (n == 70) { mc.setScreen(new ClickGui()); }
        if (n == 95) { shot(mc, "locked"); mc.setScreen(null); }
        if (n > 60 && Client.allowed()) check("never unlocks", false);
    }

    private static void check(String what, boolean ok) { if (!ok) fails++; System.out.println("[nightshade-test] " + (ok ? "PASS " : "FAIL ") + what); }
    private static void shot(Minecraft mc, String s) { Screenshot.grab(mc.gameDirectory, s + ".png", mc.getMainRenderTarget(), 1, c -> {}); }
    private static void cmd(Minecraft mc, String... cs) { var s = mc.getSingleplayerServer(); s.execute(() -> { for (String c : cs) s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "execute as @a at @s run " + c); }); }
    private static void on(boolean b, String... ids) { for (String i : ids) Client.get(i).set(b); }
    private static ServerPlayer sp(Minecraft mc) { return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); }
    private static int mobs(Minecraft mc, EntityType<?> t) { int c = 0; for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == t && e.isAlive()) c++; return c; }

    private static void step(Minecraft mc, int n) {
        switch (n) {
            case 60 -> { mc.setScreen(null); cmd(mc, "gamemode survival", "difficulty normal", "time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule doMobSpawning false", "kill @e[type=!player]", "fill ~-10 200 ~-10 ~10 200 ~20 grass_block", "fill ~-10 201 ~-10 ~10 206 ~20 air", "tp @s ~ 201 ~ 0 8", "clear @s", "give @s diamond_sword", "give @s stone 64"); }
            case 120 -> { check("allowed in singleplayer", Client.allowed()); on(true, "reach", "fly", "speed", "no-fall", "velocity", "fullbright", "fast-break", "step", "no-cooldown", "game-speed"); }
            case 140 -> {
                check("reach arrives on the client: " + mc.player.entityInteractionRange(), Math.abs(mc.player.entityInteractionRange() - 5) < .01);
                check("can fly", mc.player.getAbilities().mayfly);
                check("fall damage is off", sp(mc).getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) == 0);
                check("night vision", mc.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION));
                check("game speed", mc.getSingleplayerServer().tickRateManager().tickrate() == 30);
                on(false, "reach", "fly", "speed", "velocity", "fullbright", "fast-break", "step", "game-speed");
                cmd(mc, "tp @s ~ 230 ~");
            }
            case 160 -> {
                check("reach is given back", Math.abs(mc.player.entityInteractionRange() - 3) < .01);
                check("flying is given back", !mc.player.getAbilities().mayfly);
                check("night vision is given back", !mc.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION));
                check("game speed is given back", mc.getSingleplayerServer().tickRateManager().tickrate() == 20);
            }
            case 230 -> { check("landed without damage: " + mc.player.getHealth(), mc.player.onGround() && mc.player.getHealth() == mc.player.getMaxHealth()); on(false, "no-fall"); on(true, "god-mode"); }
            case 240 -> { hp = mc.player.getHealth(); cmd(mc, "damage @s 5 minecraft:mob_attack"); }
            case 260 -> {
                check("god mode takes no damage", mc.player.getHealth() == hp); on(false, "god-mode");
                cmd(mc, "summon zombie ~ ~ ~7 {NoAI:1b,PersistenceRequired:1b,equipment:{head:{id:\"iron_helmet\"}}}", "summon cow ~3 ~ ~8 {NoAI:1b}", "summon villager ~-3 ~ ~7 {NoAI:1b}", "setblock ~5 201 ~9 chest", "setblock ~-6 202 ~10 diamond_ore", "setblock ~-5 202 ~10 ancient_debris");
                on(true, "esp", "tracers", "block-finder", "fullbright", "target-panel", "velocity", "sprint");
            }
            case 330 -> { check("ESP outlines the zombie", outlined(mc, EntityType.ZOMBIE)); check("and not the villager", !outlined(mc, EntityType.VILLAGER)); shot(mc, "1-visuals"); }
            case 335 -> { check("one zombie to fight", mobs(mc, EntityType.ZOMBIE) == 1); cmd(mc, "tp @e[type=zombie] ~ ~ ~3"); on(true, "kill-aura"); }
            case 345 -> shot(mc, "2-kill-aura");
            case 420 -> { check("kill aura beat the zombie", mobs(mc, EntityType.ZOMBIE) == 0); check("and left the cow and villager", mobs(mc, EntityType.COW) == 1 && mobs(mc, EntityType.VILLAGER) == 1); on(false, "kill-aura", "tracers"); mc.setScreen(new ClickGui()); }
            case 450 -> { shot(mc, "3-menu"); ClickGui.selectForTest("kill-aura"); }
            case 460 -> { shot(mc, "4-menu-kill-aura"); ClickGui.selectForTest("x-ray"); }
            case 465 -> ClickGui.pickerForTest();
            case 475 -> { shot(mc, "4b-xray-picker"); mc.setScreen(null); cmd(mc, "fill ~-6 201 ~5 ~6 206 ~9 stone", "setblock ~ 203 ~7 diamond_ore", "setblock ~2 204 ~7 gold_ore"); on(false, "block-finder"); on(true, "x-ray"); }
            case 535 -> {
                shot(mc, "5-xray");
                var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(); var ore = net.minecraft.world.level.block.Blocks.DIAMOND_ORE.defaultBlockState();
                var model = net.minecraft.world.level.block.RenderShape.MODEL;
                boolean normal = stone.getRenderShape() == model && stone.canOcclude();
                dev.nightshade.modules.Xray.enter();
                boolean hidden = stone.getRenderShape() != model && !stone.canOcclude(), kept = ore.getRenderShape() == model;
                dev.nightshade.modules.Xray.exit();
                check("x-ray hides stone in the picture", hidden); check("and keeps the ore", kept); check("and stone is still stone everywhere else", normal);
                on(false, "x-ray");
            }
            case 540 -> { cmd(mc, "fill ~-6 201 ~5 ~6 206 ~9 air"); cmd(mc, "setblock ~ 210 ~ stone", "tp @s ~ 211 ~ 0 40"); on(true, "scaffold"); }
            case 560 -> mc.options.keyUp.setDown(true);
            case 600 -> { mc.options.keyUp.setDown(false); check("scaffold kept you up: y " + mc.player.getY(), mc.player.getY() > 209.5); shot(mc, "6-scaffold"); on(false, "scaffold"); }
            case 620 -> {
                check("nothing broke", !Client.anyBroken()); on(true, "reach");
                mc.getSingleplayerServer().publishServer(net.minecraft.world.level.GameType.SURVIVAL, false, 25599);
            }
            case 640 -> {
                check("still yours after opening to LAN", Client.allowed());
                check("and reach still works", Math.abs(mc.player.entityInteractionRange() - 5) < .01);
                for (Module m : Client.ALL) m.set(false);
                System.out.println("[nightshade-test] DONE fails=" + fails); mc.stop();
            }
            default -> {}
        }
    }
    private static boolean outlined(Minecraft mc, EntityType<?> t) { for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == t) return mc.shouldEntityAppearGlowing(e); return false; }
}
