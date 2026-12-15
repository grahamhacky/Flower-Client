package dev.flowerclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Shared Flower HUD rendering for the 26.x builds.
 *
 * The HUD element API changed arity across 26.x (26.1–26.3 pass a DeltaTracker,
 * 26.4+ don't), so the per-version entry points live in src/variant-old and
 * src/variant-new and both delegate to {@link #draw}, which is identical everywhere.
 */
public final class FlowerHud {
    public static final String MOD_ID = "flowerclient";
    public static final String NAME = "Flower Client";

    private static final int LABEL = 0xFFF4A6C0; // rose accent (ARGB)
    private static final int VALUE = 0xFFFFFFFF; // white (ARGB)
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("h:mm a");
    private static final String[] DIRS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    private FlowerHud() {}

    public static void draw(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Font font = mc.font;
        int x = 4;
        int y = 4;

        y = line(graphics, font, x, y, "FPS ", mc.getFps() + "");

        BlockPos pos = mc.player.blockPosition();
        y = line(graphics, font, x, y, "XYZ ", pos.getX() + " " + pos.getY() + " " + pos.getZ());

        float yaw = mc.player.getYRot() % 360;
        if (yaw < 0) yaw += 360;
        y = line(graphics, font, x, y, "Facing ", DIRS[Math.round(yaw / 45f) % 8]);

        Vec3 v = mc.player.getDeltaMovement();
        double bps = Math.sqrt(v.x * v.x + v.z * v.z) * 20.0;
        y = line(graphics, font, x, y, "Speed ", String.format("%.1f b/s", bps));

        line(graphics, font, x, y, "", LocalTime.now().format(CLOCK));
    }

    /** Draws "label value" and returns the next y. */
    private static int line(GuiGraphicsExtractor g, Font font, int x, int y, String label, String value) {
        int cx = x;
        if (!label.isEmpty()) {
            g.text(font, label, cx, y, LABEL, true);
            cx += font.width(label);
        }
        g.text(font, value, cx, y, VALUE, true);
        return y + font.lineHeight + 2;
    }
}
