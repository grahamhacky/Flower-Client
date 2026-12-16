package dev.flowerclient;

import dev.flowerclient.cosmetics.Cosmetics;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;

/** Not shipped: drives the game in CI and captures frames of the cosmetics for a preview video. */
public class RecordTest implements FabricClientGameTest {
    private static final Path OUT = Path.of(System.getProperty("flower.frames", "frames")).toAbsolutePath();
    private static final AtomicLong CLOCK = new AtomicLong(System.currentTimeMillis());
    private double cursor = 0;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        Cosmetics.clock = CLOCK::get;
        ctx.getInput().resizeWindow(1280, 720);
        // ---- title screen: boot sequence, then the menu
        ctx.waitFor(mc -> mc.gui.screen() instanceof dev.flowerclient.title.FlowerTitleBase, 2400);
        ctx.getInput().setCursorPos(1100, 650);
        frames(ctx, 70, false);
        for (int i = 0; i < 4; i++) { ctx.getInput().pressKey(264); frames(ctx, 16, false); }
        ctx.getInput().pressKey(265); ctx.getInput().pressKey(265); frames(ctx, 12, false);         // back to Cosmetics
        ctx.getInput().pressKey(257); frames(ctx, 40, true);                                         // open wardrobe from the menu
        ctx.getInput().pressKey(256); frames(ctx, 24, false);                                        // esc back to title
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getConnection().waitForChunksRender();
            for (String c : new String[]{"time set 6000", "weather clear", "gamerule doDaylightCycle false", "gamerule advance_time false"}) {
                try { sp.getServer().runCommand(c); } catch (Throwable ignored) {}
            }
            ctx.runOnClient(mc -> {
                Cosmetics.equip("cape", "bloom"); Cosmetics.equip("halo", "gold");
                Cosmetics.equip("trail", "petals"); Cosmetics.equip("tag", "prism");
            });
            ctx.waitTicks(20);

            // ---- wardrobe
            ctx.setScreen(() -> new CosmeticsScreen(null));
            ctx.waitTicks(2);
            frames(ctx, 30, true);
            for (int i = 0; i < 4; i++) { ctx.getInput().pressKey(264); frames(ctx, 22, true); }   // Ember, Void, Frost, Petal Rain
            for (int i = 0; i < 4; i++) ctx.getInput().pressKey(265);
            ctx.getInput().pressKey(257); frames(ctx, 10, true);                                       // equip Bloom
            ctx.getInput().pressKey(262); frames(ctx, 18, true);                                       // Halos
            ctx.getInput().pressKey(264); frames(ctx, 18, true);
            ctx.getInput().pressKey(264); frames(ctx, 18, true);
            ctx.getInput().pressKey(265); ctx.getInput().pressKey(265); ctx.getInput().pressKey(257);
            ctx.getInput().pressKey(262); frames(ctx, 14, true);                                       // Trails
            ctx.getInput().pressKey(262); frames(ctx, 10, true);                                       // Nametags
            for (int i = 0; i < 4; i++) { ctx.getInput().pressKey(264); frames(ctx, 16, true); }
            ctx.getInput().pressKey(265); ctx.getInput().pressKey(257); frames(ctx, 10, true);         // Prism
            ctx.setScreen(() -> null);

            // ---- in the world (third person)
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            ctx.getInput().lookAt(0f, 5f);
            frames(ctx, 50, false);
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            frames(ctx, 20, false);
            ctx.getInput().holdKey(o -> o.keyUp);
            frames(ctx, 70, false);
            ctx.getInput().releaseKey(o -> o.keyUp);
            frames(ctx, 20, false);
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            ctx.getInput().holdKey(o -> o.keyUp);
            frames(ctx, 50, false);
            ctx.getInput().releaseKey(o -> o.keyUp);
            frames(ctx, 20, false);
        }
    }

    private void frames(ClientGameTestContext ctx, int n, boolean moveCursor) {
        for (int i = 0; i < n; i++) {
            if (moveCursor) {
                cursor += 0.045;
                ctx.getInput().setCursorPos(640 + Math.sin(cursor) * 170, 330 + Math.sin(cursor * 0.7) * 60);
            }
            ctx.waitTick();
            CLOCK.addAndGet(50);
            ctx.takeScreenshot(TestScreenshotOptions.of("f").withDestinationDir(OUT));
        }
    }
}
