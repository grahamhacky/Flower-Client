package dev.flowerclient.ui;

import net.minecraft.client.gui.GuiGraphics;

/**
 * The FLOWER wordmark, built from blocks like the Minecraft logo: each letter is a 5x7 grid of
 * amethyst cubes with a lit top face, a shaded side and a deep shadow behind.
 */
public final class Logo {
    private Logo() {}

    private static final String[] F = {"#####", "#....", "#....", "####.", "#....", "#....", "#...."};
    private static final String[] L = {"#....", "#....", "#....", "#....", "#....", "#....", "#####"};
    private static final String[] O = {".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."};
    private static final String[] W = {"#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#"};
    private static final String[] E = {"#####", "#....", "#....", "####.", "#....", "#....", "#####"};
    private static final String[] R = {"####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"};
    private static final String[][] WORD = {F, L, O, W, E, R};

    /** Width in pixels for a given cube size. */
    public static int width(int cube) { return (WORD.length * 6 - 1) * cube; }
    public static int height(int cube) { return 7 * cube; }

    public static void draw(GuiGraphics g, int x, int y, int cube, float alpha, long now) {
        int depth = Math.max(1, cube / 2);
        // pass 1: extruded shadow
        for (int li = 0; li < WORD.length; li++) {
            String[] glyph = WORD[li];
            for (int r = 0; r < 7; r++) for (int c = 0; c < 5; c++) {
                if (glyph[r].charAt(c) != '#') continue;
                int px = x + (li * 6 + c) * cube, py = y + r * cube;
                g.fill(px + depth, py + depth, px + cube + depth, py + cube + depth, Ench.a(0xFF1A0B2E, alpha));
                g.fill(px + depth * 2, py + depth * 2, px + cube + depth * 2, py + cube + depth * 2, Ench.a(0x80000000, alpha));
            }
        }
        // pass 2: the faces, shaded top to bottom, with a glint passing through
        double sweep = (now % 4200) / 4200.0 * 1.6 - 0.3;
        for (int li = 0; li < WORD.length; li++) {
            String[] glyph = WORD[li];
            for (int r = 0; r < 7; r++) for (int c = 0; c < 5; c++) {
                if (glyph[r].charAt(c) != '#') continue;
                int px = x + (li * 6 + c) * cube, py = y + r * cube;
                int face = Ench.mix(0xFFE2C4FF, 0xFF7A3CFF, r / 6f);
                double u = (li * 6 + c + r * 0.6) / (WORD.length * 6.0);
                double k = Math.max(0, 1 - Math.abs(u - sweep) * 9);
                if (k > 0) face = Ench.mix(face, 0xFFFFE9FB, (float) k * 0.85f);
                g.fill(px, py, px + cube, py + cube, Ench.a(face, alpha));
                if (cube >= 3) {
                    g.fill(px, py, px + cube, py + 1, Ench.a(0x70FFFFFF, alpha));
                    g.fill(px, py + cube - 1, px + cube, py + cube, Ench.a(0x50000000, alpha));
                    g.fill(px + cube - 1, py, px + cube, py + cube, Ench.a(0x38000000, alpha));
                }
            }
        }
    }
}
