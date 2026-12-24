package dev.flowerclient.dev;

import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.hud.Module;
import dev.flowerclient.hud.Modules;
import dev.flowerclient.screen.FlowerMenuScreen;
import dev.flowerclient.screen.HudEditorScreen;
import dev.flowerclient.title.FlowerTitleScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.KeyEvent;

/**
 * CI only (-Dflower.autotest=title|world): plays through the menus and the HUD in a real 1.21.11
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
        if (mode.equals("title")) { if (t > 230 && mc.level != null && mc.player != null) { if (j < 0) { j = 0; check("Continue opened the world", true); done(mc); } return; } if (mc.getOverlay() == null) title(mc, ++t); else if (t == 0) loading(mc); return; }
        if (mc.player == null || mc.level == null) return;
        world(mc, ++j);
    }

    private static float f(Minecraft mc) { return Math.min(mc.screen.width / 640f, mc.screen.height / 360f); }
    private static int L(Minecraft mc) { return (Math.round(mc.screen.width / f(mc)) - 580) / 2; }
    private static int Y(Minecraft mc) { return Math.max(12, (Math.round(mc.screen.height / f(mc)) - 326) / 2) + 34; }
    /** A real click at a place on the menu's canvas. */
    private static void click(Minecraft mc, int x, int y) {
        var e = new net.minecraft.client.input.MouseButtonEvent(x * f(mc), y * f(mc), new net.minecraft.client.input.MouseButtonInfo(0, 0));
        mc.screen.mouseClicked(e, false); mc.screen.mouseReleased(e);
    }

    private static int waited, taken;
    /** The loading screen, between frames, so what's on screen is finished. Runs until the title screen is up. */
    private static void loading(Minecraft mc) {
        int open = Math.round(dev.flowerclient.ui.Bloom.openness() * 100);
        if (waited++ % 3 == 0 && taken < 14 && open > taken * 7) { System.out.println("[flower-autotest] loading shot " + (char) ('a' + taken) + ", flower " + open + "% open"); shot(mc, "00-loading-" + (char) ('a' + taken++)); }
    }

    private static void title(Minecraft mc, int n) {
        switch (n) {
            case 2 -> shot(mc, "01a-title-first");
            case 40 -> {
                check("title screen is Flower's", mc.screen instanceof FlowerTitleScreen);
                check("exactly five things: " + Modules.ALL.stream().map(m -> m.id).toList(), Modules.ALL.stream().map(m -> m.id).toList().equals(java.util.List.of("effects", "cps", "clock", "ping", "coords")));
                Module a = Modules.get("coords"), b = Modules.get("ping"); // ci/run-client.sh starts this run with settings saved by 3.2
                check("untouched 3.2 settings get the new look", a.color == dev.flowerclient.ui.A.GO && a.back == Module.BACK && !a.placed);
                check("changed 3.2 settings are kept", b.color == 0xFF8FE09A && b.back == 40 && b.placed && b.ax == .5f && b.oy == -60 && !Modules.get("cps").enabled);
                check("the clock comes on", Modules.get("clock").enabled);
                b.resetLook(); b.placed = false; Modules.get("cps").setEnabled(true); Modules.save();
            }
            case 90 -> { shot(mc, "01-title"); check("the flower is open", dev.flowerclient.ui.Bloom.openness() > .98f); check("Continue offers the last world: " + ((FlowerTitleScreen) mc.screen).lastForTest(), ((FlowerTitleScreen) mc.screen).lastForTest().startsWith("World:")); }
            case 91 -> ((FlowerTitleScreen) mc.screen).nothingPlayedForTest();
            case 94 -> { key(mc, 264); }
            case 98 -> shot(mc, "01b-title-new-player");
            case 100 -> key(mc, 344);
            case 112 -> { check("right shift opens the menu", mc.screen instanceof FlowerMenuScreen); check("first-time hint is off after opening the menu", Modules.menuSeen()); shot(mc, "02-menu"); }
            case 113 -> { Module m = Modules.get("cps"); boolean was = m.enabled; click(mc, L(mc) + 262 - 20, Y(mc) + 47 + 14); check("clicking the switch turns CPS off", was && !m.enabled); click(mc, L(mc) + 262 - 20, Y(mc) + 47 + 14); check("and on again", m.enabled); }
            case 114 -> { Module m = Modules.get("cps"); int r = L(mc) + 580 - 14, y = Y(mc) + 96; click(mc, r - 40 - 118 + 100, y + 25 + 12); check("clicking the slider changes the size: " + m.scale, m.scale > 1.5f); click(mc, r - 20 * 3 + 10, y + 12); check("clicking a swatch changes the color", m.color == 0xFF8FE09A); }
            case 118 -> { shot(mc, "03-menu-changed"); Module m = Modules.get("cps"); click(mc, L(mc) + 580 - 40, Y(mc) + 278 - 20); check("Start over puts it back", m.scale == 1 && m.color == dev.flowerclient.ui.A.GO); }
            case 120 -> mc.setScreen(new CosmeticsScreen(new FlowerTitleScreen()));
            case 136 -> shot(mc, "04-wardrobe-title");
            case 139 -> mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(new FlowerTitleScreen(), mc.options));
            case 147 -> { shot(mc, "04c-options"); mc.setScreen(new net.minecraft.client.gui.screens.options.VideoSettingsScreen(mc.screen, mc, mc.options)); }
            case 156 -> { shot(mc, "04d-video"); mc.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new FlowerTitleScreen())); }
            case 166 -> { shot(mc, "04e-servers"); mc.setScreen(new HudEditorScreen(new FlowerTitleScreen())); }
            case 174 -> { shot(mc, "04i-editor-title"); mc.setScreen(new FlowerTitleScreen()); mc.reloadResourcePacks(); }
            case 180 -> check("reloading resources keeps the flower", mc.screen instanceof FlowerTitleScreen);
            case 199 -> { joined("{\"t\":" + System.currentTimeMillis() + ",\"place\":\"play.example.net\",\"kind\":\"server\"}\n"); mc.setScreen(new FlowerTitleScreen()); }
            case 203 -> { String l = ((FlowerTitleScreen) mc.screen).lastForTest(); check("Continue offers a server joined since: " + l, l.equals("Server:play.example.net")); joined(""); mc.setScreen(new FlowerTitleScreen()); }
            case 232 -> key(mc, 257);
            case 1200 -> { check("Continue opened the world", false); done(mc); }
            default -> {}
        }
    }

    private static void joined(String line) { try { java.nio.file.Files.writeString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("flowerclient/places.jsonl"), line); } catch (java.io.IOException e) { check("wrote places", false); } }

    private static void world(Minecraft mc, int n) {
        switch (n) {
            case 50 -> { mc.setScreen(null); Modules.forgetMenu(); }
            case 84 -> shot(mc, "00-hint");
            case 86 -> Modules.sawMenu();
            case 60 -> {
                for (String c : new String[]{"time set noon", "weather clear", "gamemode survival @a", "gamerule spawn_mobs false", "gamerule doMobSpawning false", "kill @e[type=!player]", "fill ~-8 200 ~-8 ~8 200 ~24 grass_block", "tp @a ~ 201 ~ 0 8", "give @a diamond_sword", "effect give @a speed 90 1", "effect give @a strength 26 1", "effect give @a night_vision infinite"}) cmd(mc, "execute as @a at @s run " + c);
            }
            case 138, 141, 144, 147 -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(0));
            case 149 -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
            case 150 -> { check("clicks counted: " + Modules.cpsForTest(), Modules.cpsForTest().equals("4 | 1")); check("potion list replaces Minecraft's", Modules.ownEffects()); shot(mc, "05-hud"); }
            case 480 -> shot(mc, "06-potion-ending");
            case 490 -> { Module m = Modules.get("coords"); m.key = 298; boolean was = m.enabled; Modules.pressed(mc, 298); check("toggle key flips it", m.enabled != was); Modules.pressed(mc, 298); m.key = 0; mc.setScreen(new FlowerMenuScreen(null)); }
            case 510 -> { shot(mc, "09-menu-ingame"); FlowerMenuScreen.pickForTest("effects"); }
            case 516 -> shot(mc, "09b-menu-potions");
            case 517 -> mc.setScreen(new HudEditorScreen(null));
            case 526 -> shot(mc, "10-editor");
            case 528 -> mc.setScreen(new CosmeticsScreen(null));
            case 548 -> shot(mc, "11-wardrobe");
            case 550 -> { mc.setScreen(null); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
            case 562 -> shot(mc, "12-third-person");
            case 564 -> mc.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
            case 580 -> { shot(mc, "13-pause"); for (Module m : Modules.ALL) m.setEnabled(false); mc.setScreen(null); mc.options.setCameraType(CameraType.FIRST_PERSON); }
            case 590 -> { check("Minecraft's own potion icons come back", !Modules.ownEffects()); shot(mc, "14-all-off"); for (Module m : Modules.ALL) m.setEnabled(true); Modules.save(); }
            case 592 -> { System.out.println("[flower-autotest] packs " + mc.getResourcePackRepository().getSelectedIds()); mc.player.setYRot(180); mc.player.setXRot(-22); }
            case 606 -> { shot(mc, "15-sky-day"); cmd(mc, "execute as @a at @s run time set midnight"); }
            case 640 -> { shot(mc, "16-sky-night"); mc.player.setXRot(25); }
            case 650 -> { shot(mc, "17-night"); mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)); }
            case 660 -> { shot(mc, "18-inventory"); done(mc); }
            default -> {}
        }
    }
}
