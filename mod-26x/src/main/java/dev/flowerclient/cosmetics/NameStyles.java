package dev.flowerclient.cosmetics;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Nametag styles. Built every frame, so the colours can move. */
public final class NameStyles {
    private NameStyles() {}

    private static final String GLITCH = "!<>-_/[]{}=+*^?#%";

    public static Component apply(String style, String name) {
        if (style == null || "none".equals(style)) return null;
        long now = System.currentTimeMillis();
        MutableComponent out = Component.empty();
        out.append(Component.literal("✿ ").withColor(0xE8577E));
        switch (style) {
            case "plain" -> out.append(Component.literal(name).withColor(0xEFE7DF));
            case "rose" -> out.append(Component.literal(name).withColor(0xF08EAB));
            case "gilded" -> {
                for (int i = 0; i < name.length(); i++) {
                    double t = 0.5 + 0.5 * Math.sin(now / 260.0 - i * 0.55);
                    out.append(Component.literal(String.valueOf(name.charAt(i))).withColor(mix(0xE0B04A, 0xFFF3C4, t)));
                }
            }
            case "prism" -> {
                for (int i = 0; i < name.length(); i++) {
                    float hue = (float) (((now / 1600.0) + i * 0.08) % 1.0);
                    out.append(Component.literal(String.valueOf(name.charAt(i))).withColor(hsv(hue, 0.55f, 1f)));
                }
            }
            case "glitch" -> {
                String shown = name;
                long slot = now / 420;
                if ((now % 420) < 90 && name.length() > 0 && (slot * 2654435761L & 1) == 0) {
                    int idx = (int) Math.floorMod(slot * 31, name.length());
                    char g = GLITCH.charAt((int) Math.floorMod(slot * 7, GLITCH.length()));
                    shown = name.substring(0, idx) + g + name.substring(idx + 1);
                }
                out.append(Component.literal(shown).withColor(0x8FBF8A));
            }
            default -> out.append(Component.literal(name));
        }
        return out;
    }

    private static int mix(int a, int b, double t) {
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static int hsv(float h, float s, float v) {
        int i = (int) (h * 6);
        float f = h * 6 - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        float r, g, b;
        switch (i % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }
}
