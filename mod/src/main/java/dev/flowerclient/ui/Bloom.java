package dev.flowerclient.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The Flower flower: a living bloom made of text characters, the same one as in the launcher (renderer/bloom.js holds
 * the same maths: keep the two in step). It opens while Minecraft loads, carries on into the title screen, and sits
 * dimmed behind the other menus. The whole grid is handed to the game as one piece.
 */
public final class Bloom implements GuiElementRenderState {
    private static final String GLYPHS = " .:-=+*xX#%@&8", WORDS = "#%@&8#@%";
    private static final int SHADES = 12; // how many of those are shades of the flower
    private static final String[] WORD = {
        "  ####################",
        "  ####################",
        "  ###             ####            ##                         ##              #",
        "  ###             ####        #########  ###   ###  ###  #########    ###########",
        "  ##########      ####       ##### ##### ###  ####  ### ####   ####   #####  #####",
        "  ###########     ####       ####    #### ### ####  ### ####    ####  ####    ####",
        "  ##########      ####       ###     #### ### ## ## ### ############  ####",
        "  ####            ####       ###     #### ### ## #####  ####          ####",
        "  ####             ####      ####   ##### #####  #####  ####          ####",
        "  ####             ######### ###########   ####  #####   ##########   ####",
        "  ###                #######   #######     ####   ####    #######     ####"
    };

    // ================================================================ the flower itself

    // front to back: petals in the ring, length, half width as a share of the length, resting angle
    private static final float[][] RINGS = {{7, .2f, .36f, 0}, {9, .38f, .3f, .2f}, {9, .6f, .29f, .55f}, {11, .82f, .235f, .1f}, {13, 1, .195f, .3f}};
    private static final int N = RINGS.length, T = 512;
    private static final float TAU = (float) Math.PI * 2;
    private static final float[] OUT = new float[T + 1], LIGHT = new float[T + 1], CREASE = new float[T + 1], EDGE = new float[T + 1];
    static {
        for (int i = 0; i <= T; i++) {
            float u = i / (float) T;
            OUT[i] = (float) (u < .6 ? Math.pow(u / .6, .78) : Math.pow(Math.max(0, 1 - Math.pow((u - .6) / .4, 1.7)), .72));
            LIGHT[i] = .015f + .985f * (float) Math.pow(u, 1.5); CREASE[i] = 1 - .34f * (float) Math.exp(-u * u * 40); EDGE[i] = 1 - .92f * smooth((u - .66f) / .34f);
        }
    }
    private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static float smooth(float v) { v = clamp(v); return v * v * (3 - 2 * v); }
    private static float back(float t) { t = clamp(t) - 1; return 1 + 2.1f * t * t * t + 1.1f * t * t; }
    private static float sin(double v) { return (float) Math.sin(v); }

    private static int cols, rows;
    private static int[] color = {};
    private static byte[] glyph = {};

    private static final int[] TINT = new int[256]; // base to tip
    static {
        float[][] st = {{0, 96, 8, 54}, {.36f, 150, 18, 82}, {.62f, 236, 62, 124}, {.84f, 255, 143, 166}, {1, 255, 236, 230}};
        for (int i = 0; i < 256; i++) {
            float u = i / 255f; int s = 1; while (u > st[s][0]) s++;
            float k = (u - st[s - 1][0]) / (st[s][0] - st[s - 1][0]); int c = 0;
            for (int q = 1; q < 4; q++) c = c << 8 | Math.round(st[s - 1][q] + (st[s][q] - st[s - 1][q]) * k);
            TINT[i] = c;
        }
    }
    private static int dim(int rgb, float k) { return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k); }

    private static void shade(float cw, float ch, float cx, float cy, float R, float t, float open, float bright) {
        float[] len = new float[N], wid = new float[N], rot = new float[N], lit = new float[N];
        for (int q = 0; q < N; q++) {
            float o = open * 1.4f - (N - 1 - q) * .1f, b = back(o >= 1 ? 1 : o * o * (3 - 2 * o));
            if (o < 0) b = back(0);
            lit[q] = .55f + .45f * smooth(o);
            len[q] = RINGS[q][1] * (.17f + .83f * b) * (1 + .028f * sin(t * .8 - q * .7)) * R;
            wid[q] = RINGS[q][2] * (.62f + .38f * b);
            rot[q] = RINGS[q][3] + t * .045f * (q % 2 == 1 ? 1 : .55f) + .05f * sin(t * .55 + q * .9) - (1 - clamp(o)) * (1.5f + q * .12f);
        }
        float reach = R * 1.13f, k = mouse > .01f ? mouse : 0;
        for (int j = 0, i = 0; j < rows; j++) {
            float y0 = (j + .5f) * ch - cy, sway = R * .012f * sin(t * 1.1 + y0 / R * 3.1);
            for (int c = 0; c < cols; c++, i++) {
                float x = (c + .5f) * cw - cx + sway, y = y0;
                if (k > 0) { // rings spreading from the mouse
                    float mx = x - (mouseX - cx), my = y - (mouseY - cy), d = (float) Math.sqrt(mx * mx + my * my) + .001f, a = k * R * .05f * sin(d / R * 19 - t * 8) * (float) Math.exp(-d / R * 3) / d;
                    x += mx * a; y += my * a;
                }
                float r = (float) Math.sqrt(x * x + y * y);
                glyph[i] = 0;
                if (r > reach) continue;
                float th = (float) Math.atan2(x, -y);
                for (int q = 0; q < N; q++) {
                    int n = (int) RINGS[q][0]; float step = TAU / n;
                    int p = Math.round((th - rot[q]) / step), id = Math.floorMod(p, n);
                    float away = th - rot[q] - p * step - .05f * sin(t * .9 + id * 2.3 + q), L = len[q] * (1 + .035f * sin(t * 1.25 + id * 1.7 + q * 2.1)), u = r * (float) Math.cos(away) / L;
                    if (u <= 0 || u >= 1) continue;
                    float v = r * sin(away) / L, e = Math.abs(v) / (wid[q] * OUT[(int) (u * T)]);
                    if (e >= 1) continue;
                    // lit from the upper left, darker down the crease, darker still at the edges so petals stand apart
                    float side = sin(th - away + .8) * (v > 0 ? -1 : 1), l = clamp(LIGHT[(int) (u * T)] * (1 + .2f * side) * CREASE[(int) (e * T)] * EDGE[(int) (e * T)] * lit[q] * 1.12f);
                    if (l >= .015f) { glyph[i] = (byte) Math.min(SHADES - 1, (int) (Math.pow(l, .7) * SHADES)); color[i] = dim(TINT[(int) (u * 255)], (.42f + .58f * l) * bright); }
                    break;
                }
            }
        }
    }

    // ================================================================ where it is and what it's doing

    private static float open, aim, atX = .775f, atY = .55f, atR = .6f, bright = 1, wordK, mouse, mouseX = -999, mouseY = -999;
    private static long last;
    private static final List<float[]> PETALS = new ArrayList<>(), BITS = new ArrayList<>();
    private static float cellW = 5, cellH = 9;

    /** Minecraft has started loading: back to a bud. */
    public static void bud() { open = aim = 0; wordK = 0; PETALS.clear(); }
    /** How far loading has got, 0 to 1. */
    public static void grow(float k) { aim = Math.max(aim, k); }
    /** How open it is, for the CI game test. */
    public static float openness() { return open; }
    /** Characters knocked off an edge, in GUI pixels. */
    public static void puff(float x, float y, float w, int n) {
        float s = (float) Minecraft.getInstance().getWindow().getGuiScale();
        for (int i = 0; i < n; i++) BITS.add(new float[]{(x + (float) Math.random() * w) * s, y * s, ((float) Math.random() - .5f) * 260, -60 - (float) Math.random() * 170, 0, .6f + (float) Math.random() * .6f, i, (float) Math.random()});
    }

    private static void put(int i, int j, int rgb, int n) { if (i < 0 || j < 0 || i >= cols || j >= rows) return; glyph[j * cols + i] = (byte) n; color[j * cols + i] = rgb; }

    /** The flower at full brightness on the right, with the word Flower: the loading screen and the title screen. */
    public static void front(GuiGraphics g, boolean word, float alpha) { draw(g, .775f, .55f, .6f, 1, word, alpha); }
    /** Dimmed in the corner, behind a menu. */
    public static void behind(GuiGraphics g) { aim = 1; draw(g, .93f, .72f, .8f, .2f, false, 1); }

    private static void draw(GuiGraphics g, float toX, float toY, float toR, float toBright, boolean word, float alpha) {
        Minecraft mc = Minecraft.getInstance();
        var win = mc.getWindow();
        int W = win.getWidth(), H = win.getHeight();
        if (W <= 0 || H <= 0 || alpha <= 0) return;
        long at = System.nanoTime(); // never moves far in one frame, so a slow moment while loading doesn't make it jump
        float dt = Math.min(.05f, (at - last) / 1e9f), t = at / 1_000_000 % 10_000_000 / 1000f, scale = (float) win.getGuiScale(); last = at;
        cellH = Math.max(7, Math.round(H / 88f)); cellW = Math.round(cellH * .6f);
        int nc = (int) Math.ceil(W / cellW), nr = (int) Math.ceil(H / cellH);
        if (nc != cols || nr != rows) { cols = nc; rows = nr; color = new int[nc * nr]; glyph = new byte[nc * nr]; }

        float e = 1 - (float) Math.exp(-dt * 4.5);
        atX += (toX - atX) * e; atY += (toY - atY) * e; atR += (toR - atR) * e; bright += (toBright - bright) * e;
        open += Math.max(-1.1f * dt, Math.min(.46f * dt, aim - open));
        float mx = (float) mc.mouseHandler.xpos() * W / Math.max(1, win.getScreenWidth()), my = (float) mc.mouseHandler.ypos() * H / Math.max(1, win.getScreenHeight());
        if (mouseX > -900) mouse = Math.min(1, mouse + (float) Math.hypot(mx - mouseX, my - mouseY) / 260);
        mouse *= (float) Math.exp(-dt * 1.7); mouseX = mx; mouseY = my;
        float R = Math.min(H, W * .72f) * atR, cx = W * atX - (mx / W - .5f) * 14, cy = H * atY - (my / H - .5f) * 10;
        shade(cellW, cellH, cx, cy, R, t, open, bright);

        // loose petals drifting off once it's open
        if (word && open > .9f && PETALS.size() < 16 && Math.random() < dt * 1.3) { double a = Math.random() * 6.3; PETALS.add(new float[]{cx + (float) Math.cos(a) * R * .8f, cy + (float) Math.sin(a) * R * .8f, 12 + (float) Math.random() * 16, (float) Math.random() * 6, 0}); }
        PETALS.removeIf(p -> p[4] > 11 || p[1] > H);
        for (float[] p : PETALS) {
            p[4] += dt; p[1] += p[2] * dt; p[0] -= (10 + 14 * sin(p[4] * 1.6 + p[3])) * dt;
            float k = Math.min(1, p[4] * 2) * Math.max(0, 1 - p[4] / 11) * bright; int i = Math.round(p[0] / cellW), j = Math.round(p[1] / cellH), s = sin(p[4] * 2.4 + p[3]) > 0 ? 1 : 0;
            put(i, j, dim(0xFF8FA6, k), 10); put(i + 1, j - s, dim(0xD25A7A, k), 7); put(i + 1 - s, j + 1, dim(0xA03258, k), 5);
        }
        // the word, typed in from the left, its letters always shuffling a little
        wordK += ((word && open > .3f ? 1 : 0) - wordK) * (1 - (float) Math.exp(-dt * (word ? 2.6f : 9)));
        if (wordK > .05f) for (int j = 0, X = Math.round(W * .034f / cellW), Y = wordTop(H); j < WORD.length; j++) for (int i = 0; i < WORD[j].length(); i++) {
            float edge = 85 * wordK * 1.06f;
            if (WORD[j].charAt(i) != '#' || i > edge) continue;
            float dx = (X + i) * cellW - mx, dy = (Y + j) * cellH - my, h = Math.max((float) Math.exp(-(dx * dx + dy * dy) / 5200), wordK < .97f ? Math.max(0, 1 - (edge - i) / 5) : 0);
            put(X + i, Y + j, 0xFF0000 | (int) (255 - 112 * h) << 8 | (int) (255 - 89 * h), GLYPHS.indexOf(WORDS.charAt((int) (i * 7 + j * 13 + (long) Math.floor(t * 1.6 + (i * 31 + j * 17) % 11 / 11f)) % WORDS.length())));
        }
        BITS.removeIf(b -> (b[4] += dt) > b[5]);
        for (float[] b : BITS) { b[3] += 340 * dt; b[0] += b[2] * dt; b[1] += b[3] * dt; float k = 1 - b[4] / b[5]; put(Math.round(b[0] / cellW), Math.round(b[1] / cellH), dim(A.mix(0xFF8FA6, 0xFFE9EC, b[7]) & 0xFFFFFF, k), 6 + (int) b[6] % 6); }

        TextureSetup atlas = atlas(mc);
        if (atlas == null) return;
        g.pose().pushMatrix(); g.pose().scale(1 / scale, 1 / scale);
        g.guiRenderState.submitGuiElement(new Bloom(g, atlas, W, H, alpha));
        g.pose().popMatrix();
    }
    private static int wordTop(int h) { return Math.round(h * .115f / cellH); }
    /** Where the word ends, as a share of the window's height, so the title screen can start below it. */
    public static float wordEnds() { int h = Math.max(1, Minecraft.getInstance().getWindow().getHeight()); return (wordTop(h) + WORD.length) * Math.max(7, Math.round(h / 88f)) / (float) h; }

    // ================================================================ handing it to the game

    private static TextureSetup atlas;
    private static boolean broken;
    /** The characters, read straight from the mod: resource packs aren't there yet while Minecraft loads. */
    private static TextureSetup atlas(Minecraft mc) {
        if (atlas != null || broken) return atlas;
        try (var in = Bloom.class.getResourceAsStream("/assets/flowerclient/textures/gui/glyphs.png")) {
            DynamicTexture t = new DynamicTexture(() -> "flower glyphs", NativeImage.read(in));
            atlas = TextureSetup.singleTexture(t.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        } catch (Exception e) { broken = true; org.slf4j.LoggerFactory.getLogger("FlowerClient").warn("No flower: {}", e.toString()); }
        return atlas;
    }

    private final TextureSetup texture;
    private final Matrix3x2f pose;
    private final ScreenRectangle bounds;
    private final int alpha;
    private Bloom(GuiGraphics g, TextureSetup texture, int w, int h, float alpha) {
        this.texture = texture; pose = new Matrix3x2f(g.pose()); bounds = new ScreenRectangle(0, 0, w, h).transformMaxBounds(pose); this.alpha = Math.round(255 * Math.min(1, alpha)) << 24;
    }
    @Override public void buildVertices(VertexConsumer c) {
        float n = GLYPHS.length();
        for (int j = 0, i = 0; j < rows; j++) for (int k = 0; k < cols; k++, i++) {
            int q = glyph[i];
            if (q == 0) continue;
            float x = k * cellW, y = j * cellH, u0 = (q + .02f) / n, u1 = (q + .98f) / n; int col = alpha | color[i];
            c.addVertexWith2DPose(pose, x, y).setUv(u0, 0).setColor(col);
            c.addVertexWith2DPose(pose, x, y + cellH).setUv(u0, 1).setColor(col);
            c.addVertexWith2DPose(pose, x + cellW, y + cellH).setUv(u1, 1).setColor(col);
            c.addVertexWith2DPose(pose, x + cellW, y).setUv(u1, 0).setColor(col);
        }
    }
    @Override public RenderPipeline pipeline() { return RenderPipelines.GUI_TEXTURED; }
    @Override public TextureSetup textureSetup() { return texture; }
    @Override public ScreenRectangle scissorArea() { return null; }
    @Override public ScreenRectangle bounds() { return bounds; }
}
