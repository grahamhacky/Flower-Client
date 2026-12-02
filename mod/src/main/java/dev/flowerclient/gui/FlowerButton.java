package dev.flowerclient.gui;

import dev.flowerclient.render.Fonts;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Glass button with a petal accent bar that grows on hover. Keeps vanilla keyboard nav and narration. */
public class FlowerButton extends ButtonWidget {
    public enum Style { GLASS, PRIMARY, CENTER }

    private static final int RADIUS = 5;

    private final Style style;
    private float hover;

    public FlowerButton(int x, int y, int w, int h, Text text, PressAction onPress, Style style) {
        super(x, y, w, h, text, onPress, DEFAULT_NARRATION_SUPPLIER);
        this.style = style;
    }

    public FlowerButton(int x, int y, int w, int h, Text text, PressAction onPress) {
        this(x, y, w, h, text, onPress, Style.GLASS);
    }

    @Override
    protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        boolean on = active && (isHovered() || isFocused());
        hover += ((on ? 1f : 0f) - hover) * 0.3f;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        String label = getMessage().getString();
        float a = alpha;
        TextRenderer tr = Fonts.strong();
        int ty = y + (h - Theme.line()) / 2;

        if (a <= 0.02f) return;

        if (style == Style.PRIMARY) {
            int top = Theme.lerpColor(0xFFF7B6CC, 0xFFFFD6E3, hover);
            int bottom = Theme.lerpColor(0xFFE85D8A, 0xFFF08CB0, hover);
            Theme.shadow(ctx, x, y, w, h, RADIUS);
            Theme.roundedGradient(ctx, x, y, w, h, RADIUS, Theme.withAlpha(top, a), Theme.withAlpha(bottom, a));
            Theme.sheen(ctx, x, y, w, RADIUS, Theme.withAlpha(0x70FFFFFF, a));
            Theme.textStrong(ctx, label, x + 12, ty, Theme.withAlpha(0xFF1A0A10, a));
            return;
        }

        int bgTop = Theme.lerpColor(0x12FFFFFF, 0x26FFFFFF, hover);
        int bgBot = Theme.lerpColor(0x08FFFFFF, 0x14FFFFFF, hover);
        Theme.roundedGradient(ctx, x, y, w, h, RADIUS,
                Theme.withAlpha(active ? bgTop : 0x0AFFFFFF, a), Theme.withAlpha(active ? bgBot : 0x04FFFFFF, a));
        Theme.roundedOutline(ctx, x, y, w, h, RADIUS, Theme.withAlpha(Theme.lerpColor(0x1EFFECF4, 0x70F4A6C0, hover), a));
        Theme.sheen(ctx, x, y, w, RADIUS, Theme.withAlpha(0x14FFFFFF, a));

        int bar = Math.round(7 + hover * 5);
        if (style != Style.CENTER) {
            Theme.roundedRect(ctx, x + 5, y + (h - bar) / 2, 2, bar, 1, Theme.withAlpha(Theme.ACCENT, a * (0.35f + 0.65f * hover)));
        }
        int col = active ? Theme.lerpColor(0xFFE9E0E4, 0xFFFFFFFF, hover) : 0xFF8A8086;
        if (style == Style.CENTER) {
            Theme.textScaled(ctx, tr, label, x + (w - Theme.widthStrong(label)) / 2, ty,
                    Theme.withAlpha(col, a), 1f);
        } else {
            int indent = 12 + Math.round(hover * 2);
            Theme.textScaled(ctx, tr, label, x + indent, ty, Theme.withAlpha(col, a), 1f);
        }
    }
}
