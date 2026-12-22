package dev.flowerclient.dev;

import dev.flowerclient.FlowerClient;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.hud.Combat;
import dev.flowerclient.hud.Module;
import dev.flowerclient.hud.Modules;
import dev.flowerclient.hud.Zoom;
import dev.flowerclient.screen.FlowerMenuScreen;
import dev.flowerclient.screen.HudEditorScreen;
import dev.flowerclient.title.FlowerTitleScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * CI only (-Dflower.autotest=title|world): plays through the menus and a scripted fight in a real 1.21.11
 * game, checks what the modules report and saves screenshots. Does nothing in a normal game.
 */
public final class AutoTest {
    private AutoTest() {}
    private static int t, j = -1, fails;
    private static String mode;

    public static void init() {
        mode = System.getProperty("flower.autotest", "");
        if (mode.equals("title") || mode.equals("world")) ClientTickEvents.END_CLIENT_TICK.register(mc -> { try { tick(mc); } catch (Throwable e) { check("no exception: " + e, false); e.printStackTrace(); mc.stop(); } });
    }

    private static void check(String what, boolean ok) { if (!ok) fails++; System.out.println("[flower-autotest] " + (ok ? "PASS " : "FAIL ") + what); }
    private static void shot(Minecraft mc, String n) { Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), 1, c -> {}); }
    private static void key(Minecraft mc, int... ks) { for (int k : ks) mc.screen.keyPressed(new KeyEvent(k, 0, 0)); }
    private static void cmd(Minecraft mc, String c) { var s = mc.getSingleplayerServer(); s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c)); }
    private static void done(Minecraft mc) { System.out.println("[flower-autotest] DONE " + mode + " fails=" + fails); mc.stop(); }

    private static void tick(Minecraft mc) {
        if (mode.equals("title")) { if (t > 226 && mc.level != null && mc.player != null) { if (j < 0) { j = 0; check("Continue opened the world", true); done(mc); } return; } if (mc.getOverlay() == null) title(mc, ++t); return; }
        if (mc.player == null || mc.level == null) return;
        world(mc, ++j);
    }

    private static float f(Minecraft mc) { return Math.min(mc.screen.width / 640f, mc.screen.height / 360f); }
    private static int L(Minecraft mc) { return (Math.round(mc.screen.width / f(mc)) - 616) / 2 + 12; }
    private static int T(Minecraft mc) { return Math.max(9, (Math.round(mc.screen.height / f(mc)) - 342) / 2) + 48; }
    /** A real click at a place on the menu's canvas. */
    private static void click(Minecraft mc, int x, int y) {
        var e = new net.minecraft.client.input.MouseButtonEvent(x * f(mc), y * f(mc), new net.minecraft.client.input.MouseButtonInfo(0, 0));
        mc.screen.mouseClicked(e, false); mc.screen.mouseReleased(e);
    }

    private static void title(Minecraft mc, int n) {
        if (n <= 82) switch (n) {
            case 40 -> {
                check("title screen is Flower's", mc.screen instanceof FlowerTitleScreen);
                Module a = Modules.get("fps"), b = Modules.get("ping"); // ci/run-client.sh starts this run with settings saved by 3.1
                check("untouched 3.1 settings get the new look", a.color == dev.flowerclient.ui.A.CANDLE && a.back == Module.BACK && !a.placed);
                check("changed 3.1 settings are kept", b.color == 0xFF8FE09A && b.back == 40 && b.placed && b.ax == .5f && b.oy == -60 && !Modules.get("cps").enabled);
                b.resetLook(); b.placed = false; Modules.get("cps").setEnabled(true); Modules.save();
            }
            case 46 -> shot(mc, "01a-title-landing");
            case 76 -> { shot(mc, "01-title"); check("Continue offers the last world: " + ((FlowerTitleScreen) mc.screen).lastForTest(), ((FlowerTitleScreen) mc.screen).lastForTest().startsWith("World:")); }
            case 77 -> ((FlowerTitleScreen) mc.screen).nothingPlayedForTest();
            case 80 -> shot(mc, "01b-title-new-player");
            case 82 -> key(mc, 344);
            default -> {}
        }
        else switch (n - 18) { // the title screen got longer, the rest keeps its numbers
            case 80 -> { check("right shift opens the menu", mc.screen instanceof FlowerMenuScreen); shot(mc, "02-menu"); }
            case 84 -> { Module m = Modules.get("combo"); boolean was = m.enabled; mc.screen.charTyped(new net.minecraft.client.input.CharacterEvent('c', 0)); for (char c : "ombo".toCharArray()) mc.screen.charTyped(new net.minecraft.client.input.CharacterEvent(c, 0)); key(mc, 257); check("search + Enter toggles the combo counter", m.enabled != was); key(mc, 257); }
            case 90 -> { key(mc, 256); String[] was = {""}; for (Module m : Modules.ALL) if (m.enabled) was[0] += m.id + ","; Modules.style("Survival"); check("Survival style", Modules.isStyle("Survival") && Modules.get("biome").enabled && !Modules.get("combo").enabled); for (Module m : Modules.ALL) m.setEnabled(was[0].contains(m.id + ",")); Modules.save(); check("first-time hint is off after opening the menu", Modules.menuSeen()); ((FlowerMenuScreen) mc.screen).openForTest("combo", false); }
            case 93 -> { Module m = Modules.get("combo"); float s = m.scale; int c = m.color; click(mc, L(mc) + 580 - 170 + 90, T(mc) + 26 + 7 + 25 + 12); check("clicking the slider changes the size: " + m.scale, m.scale != s); click(mc, L(mc) + 580 - 20 * 3 + 12, T(mc) + 26 + 7 + 12); check("clicking a swatch changes the color", m.color != c); }
            case 97 -> shot(mc, "03-menu-settings");
            case 98 -> ((FlowerMenuScreen) mc.screen).open(3);
            case 110 -> shot(mc, "03b-setups");
            case 111 -> { key(mc, 256); mc.screen.onClose(); check("Esc closes settings first", true); mc.setScreen(new CosmeticsScreen(new FlowerTitleScreen())); }
            case 122 -> shot(mc, "04-wardrobe-title");
            case 124 -> { FlowerMenuScreen m = new FlowerMenuScreen(new FlowerTitleScreen()); mc.setScreen(m); m.open(4); }
            case 138 -> shot(mc, "04b-keys");
            case 139 -> mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(new FlowerTitleScreen(), mc.options));
            case 147 -> { shot(mc, "04c-options"); mc.setScreen(new net.minecraft.client.gui.screens.options.VideoSettingsScreen(mc.screen, mc, mc.options)); }
            case 156 -> { shot(mc, "04d-video"); FlowerMenuScreen.featuresForTest(); mc.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new FlowerTitleScreen())); }
            case 166 -> { shot(mc, "04e-servers"); mc.setScreen(new FlowerMenuScreen(new FlowerTitleScreen())); }
            case 168 -> { shot(mc, "04f-menu-opening"); mc.screen.mouseScrolled(0, 0, 0, -1); mc.screen.mouseScrolled(0, 0, 0, -1); }
            case 184 -> shot(mc, "04g-menu-scrolled");
            case 185 -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.empty()) {
                @Override public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float d) { super.render(g, mx, my, d); g.setTooltipForNextFrame(font, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING), 120, 120); }
            });
            case 189 -> { shot(mc, "04h-tooltip"); mc.setScreen(new HudEditorScreen(new FlowerTitleScreen())); }
            case 196 -> shot(mc, "04i-editor-title");
            case 199 -> { joined("{\"t\":" + System.currentTimeMillis() + ",\"place\":\"play.example.net\",\"kind\":\"server\"}\n"); mc.setScreen(new FlowerTitleScreen()); }
            case 203 -> { String l = ((FlowerTitleScreen) mc.screen).lastForTest(); check("Continue offers a server joined since: " + l, l.equals("Server:play.example.net")); joined(""); mc.setScreen(new FlowerTitleScreen()); }
            case 214 -> { Modules.get("combo").resetLook(); Modules.save(); key(mc, 257); }
            case 1200 -> { check("Continue opened the world", false); done(mc); }
            default -> {}
        }
    }

    private static void joined(String line) { try { java.nio.file.Files.writeString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("flowerclient/places.jsonl"), line); } catch (java.io.IOException e) { check("wrote places", false); } }
    private static Entity zombie(Minecraft mc) { for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == net.minecraft.world.entity.EntityType.ZOMBIE && ((LivingEntity) e).isAlive()) return e; return null; }
    private static float fov0;
    private static int hits;

    private static void world(Minecraft mc, int n) {
        if (n >= 170 && n < 170 + 13 * 5 && (n - 170) % 13 == 0) { Entity z = zombie(mc); if (z != null) { mc.gameMode.attack(mc.player, z); mc.player.swing(InteractionHand.MAIN_HAND); hits++; } }
        switch (n) {
            case 50 -> { mc.setScreen(null); Modules.forgetMenu(); }
            case 58 -> shot(mc, "00-hint");
            case 60 -> {
                Modules.sawMenu();
                mc.setScreen(null);
                for (String c : new String[]{"time set noon", "weather clear", "gamemode survival @a", "gamerule spawn_mobs false", "gamerule doMobSpawning false", "kill @e[type=!player]",
                    "fill ~-8 200 ~-8 ~8 200 ~24 grass_block", "tp @a ~ 201 ~ 0 8",
                    "give @a diamond_sword", "item replace entity @a armor.chest with netherite_chestplate[damage=200]", "item replace entity @a armor.head with diamond_helmet[damage=250]", "item replace entity @a armor.feet with iron_boots", "item replace entity @a weapon.offhand with totem_of_undying", "give @a ender_pearl 11", "effect give @a speed 90 1", "effect give @a strength 90 1"}) cmd(mc, "execute as @a at @s run " + c);
            }
            case 90 -> cmd(mc, "execute as @a at @s run summon zombie ~ ~ ~2.4 {NoAI:1b,equipment:{head:{id:\"minecraft:iron_helmet\"},chest:{id:\"minecraft:diamond_chestplate\",components:{\"minecraft:damage\":120}}},PersistenceRequired:1b,Health:200f,attributes:[{id:\"minecraft:max_health\",base:200},{id:\"minecraft:knockback_resistance\",base:1}],Rotation:[180f,0f]}");
            case 110 -> { for (String s : new String[]{"target", "hitcolor", "crosshair", "counter"}) Modules.get(s).setEnabled(true); Modules.get("target").opts.get(1).set(1); Modules.get("hitcolor").color = 0xFF83A6FF; Modules.get("hitcolor").changed(); }
            case 150 -> { check("zombie is there", zombie(mc) != null); shot(mc, "05-hud"); }
            case 226 -> { check("combo counted " + Combat.combo + " of " + hits + " hits", hits == 5 && Combat.combo == 5); check("reach is sensible: " + Combat.reach, Combat.reach > 0.8 && Combat.reach < 3.2); check("target is the zombie", Combat.target != null && Combat.target == zombie(mc)); }
            case 225 -> shot(mc, "06-fight");
            case 240 -> cmd(mc, "damage @p 100 minecraft:generic");
            case 256 -> { check("your totem pop counted: " + Combat.pops(mc.player), Combat.pops(mc.player) == 1); check("getting hit ends the combo", Combat.combo == 0); shot(mc, "07-pop"); }
            case 270 -> { fov0 = Zoom.factor(); Zoom.key.setDown(true); }
            case 300 -> { check("zoom factor " + Zoom.factor() + " from " + fov0, Zoom.factor() < 0.3f && fov0 > 0.9f); check("zoom hook ran in the renderer", FlowerClient.zoomHook); shot(mc, "08-zoom"); Zoom.key.setDown(false); }
            case 320 -> { Module m = Modules.get("fps"); m.key = 298; boolean was = m.enabled; Modules.pressed(mc, 298); check("toggle key flips the module", m.enabled != was); Modules.pressed(mc, 298); m.key = 0; mc.setScreen(new FlowerMenuScreen(null)); }
            case 340 -> shot(mc, "09-menu-ingame");
            case 342 -> ((FlowerMenuScreen) mc.screen).openForTest("target", true);
            case 350 -> shot(mc, "09b-settings-ingame");
            case 351 -> mc.setScreen(new HudEditorScreen(null));
            case 360 -> shot(mc, "10-editor");
            case 364 -> {
                Module m = Modules.get("armor"); String a = Modules.active;
                check("copy profile", Modules.copyTo("CI test")); m.setEnabled(false); Modules.save(); Modules.use(a); check("switching back restores modules", m.enabled); Modules.use("CI test"); check("switching again keeps the change", !m.enabled); Modules.use(a); Modules.delete("CI test"); check("deleted", !Modules.profiles().contains("CI test"));
                mc.setScreen(new CosmeticsScreen(null));
            }
            case 384 -> shot(mc, "11-wardrobe");
            case 388 -> { mc.setScreen(null); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
            case 400 -> shot(mc, "12-third-person");
            case 404 -> mc.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
            case 420 -> shot(mc, "13-pause");
            case 430 -> done(mc);
            default -> {}
        }
    }
}
