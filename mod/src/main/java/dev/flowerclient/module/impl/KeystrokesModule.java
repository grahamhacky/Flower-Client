package dev.flowerclient.module.impl;

import dev.flowerclient.gui.Theme;
import dev.flowerclient.module.HudModule;
import dev.flowerclient.module.ModuleManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;

/** WASD + mouse + space. Keys are glass tiles that fill with the accent colour when pressed. */
public class KeystrokesModule extends HudModule {
    private static final int K = 18, G = 2, M = 17, SP = 8;
    private static final int DARK = 0xFF1A1418;
    private final float[] glow = new float[7];

    public KeystrokesModule() {
        super("Keystrokes", "WASD, mouse and space display", true, 0, 0);
        background = false;
    }

    @Override public int width(MinecraftClient mc) { return K * 3 + G * 2; }
    @Override public int height(MinecraftClient mc) { return K * 2 + G + G + M + G + SP; }

    @Override
    public void render(DrawContext ctx, MinecraftClient mc) {
        var o = mc.options;
        int w = width(mc);
        key(ctx, o.forwardKey, K + G, 0, K, K, "W");
        key(ctx, o.leftKey, 0, K + G, K, K, "A");
        key(ctx, o.backKey, K + G, K + G, K, K, "S");
        key(ctx, o.rightKey, (K + G) * 2, K + G, K, K, "D");
        int my = (K + G) * 2, mw = (w - G) / 2;
        mouse(ctx, 4, o.attackKey, 0, my, mw, ModuleManager.CPS.leftCps(), "LMB");
        mouse(ctx, 5, o.useKey, mw + G, my, w - mw - G, ModuleManager.CPS.rightCps(), "RMB");
        int sy = my + M + G;
        tile(ctx, 6, o.jumpKey, 0, sy, w, SP);
        int bar = w / 3;
        ctx.fill(bar, sy + SP / 2, w - bar, sy + SP / 2 + 1, glow[6] > 0.5f ? DARK : 0xCCF5EEF1);
    }

    private int tile(DrawContext ctx, int i, KeyBinding kb, int x, int y, int w, int h) {
        glow[i] += ((kb.isPressed() ? 1f : 0f) - glow[i]) * 0.4f;
        float g = glow[i];
        int top = Theme.lerpColor(Theme.HUD_TOP, Theme.lerpColor(Theme.hudAccent, 0xFFFFFFFF, 0.22f), g);
        int bot = Theme.lerpColor(Theme.HUD_BOT, Theme.hudAccent, g);
        Theme.roundedRect(ctx, x, y, w, h, 3, 0x33000000);
        Theme.roundedGradient(ctx, x, y, w, h, 3, top, bot);
        Theme.roundedOutline(ctx, x, y, w, h, 3, g > 0.5f ? 0x00000000 : Theme.GLASS_EDGE);
        Theme.sheen(ctx, x, y, w, 3, Theme.withAlpha(0xFFFFFFFF, 0.10f + 0.26f * g));
        return g > 0.5f ? DARK : Theme.INK;
    }

    private void key(DrawContext ctx, KeyBinding kb, int x, int y, int w, int h, String label) {
        int col = tile(ctx, index(kb), kb, x, y, w, h);
        Theme.textStrong(ctx, label, x + (w - Theme.widthStrong(label)) / 2, y + (h - Theme.line()) / 2, col);
    }

    private int index(KeyBinding kb) {
        var o = MinecraftClient.getInstance().options;
        if (kb == o.forwardKey) return 0;
        if (kb == o.leftKey) return 1;
        if (kb == o.backKey) return 2;
        if (kb == o.rightKey) return 3;
        return 6;
    }

    private void mouse(DrawContext ctx, int i, KeyBinding kb, int x, int y, int w, int cps, String label) {
        int col = tile(ctx, i, kb, x, y, w, M);
        String text = cps > 0 ? cps + " cps" : label;
        Theme.textStrong(ctx, text, x + (w - Theme.widthStrong(text)) / 2, y + (M - Theme.line()) / 2, col);
    }
}
