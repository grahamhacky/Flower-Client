package dev.flowerclient.dev;

import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.screen.FlowerMenuScreen;
import dev.flowerclient.screen.HudEditorScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;

import java.io.File;
import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * CI only (enabled with -Dflower.autotest=1): walks through Flower's screens and saves a screenshot of
 * each, then quits. Lets the build check the menus and HUD on a real 1.21.11 client without a person.
 */
public final class AutoTest {
    private AutoTest() {}

    private static int t, joined = -1;

    public static void init() {
        if (System.getProperty("flower.autotest", "").isEmpty()) return;
        ClientTickEvents.END_CLIENT_TICK.register(AutoTest::tick);
    }

    private static void tick(Minecraft mc) {
        t++;
        boolean worldRun = System.getProperty("flower.autotest").equals("world");
        if (mc.level == null && joined < 0) { if (!worldRun) title(mc); return; }
        if (mc.player == null) return;
        if (joined < 0) joined = t;
        int j = t - joined;
        switch (j) {
            case 200 -> { mc.setScreen(null); }
            case 220 -> shot(mc, "06-hud");
            case 230 -> mc.setScreen(new FlowerMenuScreen(null));
            case 260 -> shot(mc, "08-menu-ingame");
            case 270 -> mc.setScreen(new HudEditorScreen(null));
            case 300 -> shot(mc, "12-hud-editor");
            case 310 -> mc.setScreen(new PauseScreen(true));
            case 340 -> shot(mc, "09-pause");
            case 350 -> { mc.setScreen(null); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
            case 400 -> shot(mc, "10-third-person");
            case 410 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); mc.setScreen(new CosmeticsScreen(null)); }
            case 460 -> shot(mc, "11-wardrobe-ingame");
            case 470 -> mc.stop();
            default -> {}
        }
    }

    private static void title(Minecraft mc) {
        switch (t) {
            case 300 -> shot(mc, "01-title");
            case 330 -> shot(mc, "02-title-b");
            case 340 -> mc.setScreen(new FlowerMenuScreen(mc.screen));
            case 380 -> shot(mc, "03-menu");
            case 390 -> mc.setScreen(new CosmeticsScreen(null));
            case 440 -> shot(mc, "05-wardrobe");
            case 450 -> { if (System.getProperty("flower.autotest").equals("title")) mc.stop(); else mc.setScreen(new dev.flowerclient.title.FlowerTitleScreen()); }
            default -> {}
        }
    }

    /** Minecraft's own screenshot, found by reflection so its exact signature doesn't matter. */
    private static void shot(Minecraft mc, String name) {
        try {
            Class<?> cls = Class.forName("net.minecraft.client.Screenshot");
            Consumer<Object> done = c -> {};
            for (Method m : cls.getMethods()) {
                if (!m.getName().equals("grab")) continue;
                Class<?>[] p = m.getParameterTypes();
                Object[] args = new Object[p.length];
                boolean ok = true;
                for (int i = 0; i < p.length; i++) {
                    if (p[i] == File.class) args[i] = mc.gameDirectory;
                    else if (p[i] == String.class) args[i] = name + ".png";
                    else if (p[i] == int.class) args[i] = 1;
                    else if (Consumer.class.isAssignableFrom(p[i])) args[i] = done;
                    else if (p[i].isInstance(mc.getMainRenderTarget())) args[i] = mc.getMainRenderTarget();
                    else ok = false;
                }
                if (!ok) continue;
                m.invoke(null, args);
                System.out.println("[flower-autotest] shot " + name + " via " + m);
                return;
            }
            System.out.println("[flower-autotest] no usable Screenshot.grab");
        } catch (Throwable e) {
            System.out.println("[flower-autotest] shot failed: " + e);
        }
    }
}
