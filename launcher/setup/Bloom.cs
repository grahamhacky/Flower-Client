using System;

/// The Flower flower, for the installer: the same maths as renderer/bloom.js and the mod's ui/Bloom.java.
/// Keep the three in step. Each cell of the grid gets a character (0 is empty) and a colour.
static class Bloom {
    public const string Glyphs = " .:-=+*xX#%@&8";
    const int Shades = 12;
    // front to back: petals in the ring, length, half width as a share of the length, resting angle
    static readonly float[][] Rings = { new[]{7, .2f, .36f, 0}, new[]{9, .38f, .3f, .2f}, new[]{9, .6f, .29f, .55f}, new[]{11, .82f, .235f, .1f}, new[]{13, 1, .195f, .3f} };
    const int N = 5, T = 512;
    const float Tau = (float)(Math.PI * 2);
    static readonly float[] Out = new float[T + 1], Light = new float[T + 1], Crease = new float[T + 1], Edge = new float[T + 1];
    static readonly int[] Tint = new int[256];
    static readonly byte[] Glyph = new byte[256];

    static Bloom() {
        for (int i = 0; i <= T; i++) {
            double u = i / (double)T;
            Out[i] = (float)(u < .6 ? Math.Pow(u / .6, .78) : Math.Pow(Math.Max(0, 1 - Math.Pow((u - .6) / .4, 1.7)), .72));
            Light[i] = (float)(.015 + .985 * Math.Pow(u, 1.5)); Crease[i] = (float)(1 - .34 * Math.Exp(-u * u * 40)); Edge[i] = 1 - .92f * Smooth((float)((u - .66) / .34));
        }
        float[][] st = { new[]{0f, 96, 8, 54}, new[]{.36f, 150, 18, 82}, new[]{.62f, 236, 62, 124}, new[]{.84f, 255, 143, 166}, new[]{1f, 255, 236, 230} };
        for (int i = 0; i < 256; i++) {
            float u = i / 255f; int s = 1; while (u > st[s][0]) s++;
            float k = (u - st[s - 1][0]) / (st[s][0] - st[s - 1][0]); int c = 0;
            for (int q = 1; q < 4; q++) c = c << 8 | (int)Math.Round(st[s - 1][q] + (st[s][q] - st[s - 1][q]) * k);
            Tint[i] = c;
            Glyph[i] = (byte)Math.Min(Shades - 1, (int)(Math.Pow(i / 255.0, .7) * Shades));
        }
    }
    public static float Clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    public static float Smooth(float v) { v = Clamp(v); return v * v * (3 - 2 * v); }
    static float Back(float t) { t = Clamp(t) - 1; return 1 + 2.1f * t * t * t + 1.1f * t * t; }
    static float Sin(double v) { return (float)Math.Sin(v); }
    public static int Dim(int rgb, float k) { return (int)((rgb >> 16 & 255) * k) << 16 | (int)((rgb >> 8 & 255) * k) << 8 | (int)((rgb & 255) * k); }

    public static void Shade(byte[] glyph, int[] color, int cols, int rows, float cw, float ch, float cx, float cy, float R, float t, float open, float bright, float mouseX, float mouseY, float mouse) {
        var len = new float[N]; var wid = new float[N]; var rot = new float[N]; var lit = new float[N];
        for (int q = 0; q < N; q++) {
            float o = open * 1.4f - (N - 1 - q) * .1f, b = o < 0 ? Back(0) : Back(o >= 1 ? 1 : o * o * (3 - 2 * o));
            lit[q] = .55f + .45f * Smooth(o);
            len[q] = Rings[q][1] * (.17f + .83f * b) * (1 + .028f * Sin(t * .8 - q * .7)) * R;
            wid[q] = Rings[q][2] * (.62f + .38f * b);
            rot[q] = Rings[q][3] + t * .045f * (q % 2 == 1 ? 1 : .55f) + .05f * Sin(t * .55 + q * .9) - (1 - Clamp(o)) * (1.5f + q * .12f);
        }
        float reach = R * 1.13f, k = mouse > .01f ? mouse : 0;
        for (int j = 0, i = 0; j < rows; j++) {
            float y0 = (j + .5f) * ch - cy, sway = R * .012f * Sin(t * 1.1 + y0 / R * 3.1);
            for (int c = 0; c < cols; c++, i++) {
                glyph[i] = 0;
                float x = (c + .5f) * cw - cx + sway, y = y0;
                if (x * x + y * y > reach * reach * 1.1f) continue;
                if (k > 0) { // rings spreading from the mouse
                    float mx = x - (mouseX - cx), my = y - (mouseY - cy), d = (float)Math.Sqrt(mx * mx + my * my) + .001f, a = k * R * .05f * Sin(d / R * 19 - t * 8) * (float)Math.Exp(-d / R * 3) / d;
                    x += mx * a; y += my * a;
                }
                float r = (float)Math.Sqrt(x * x + y * y);
                if (r > reach) continue;
                float th = (float)Math.Atan2(x, -y);
                for (int q = 0; q < N; q++) {
                    int n = (int)Rings[q][0]; float step = Tau / n;
                    int p = (int)Math.Floor((th - rot[q]) / step + .5f), id = ((p % n) + n) % n;
                    float away = th - rot[q] - p * step - .05f * Sin(t * .9 + id * 2.3 + q), L = len[q] * (1 + .035f * Sin(t * 1.25 + id * 1.7 + q * 2.1)), u = r * (float)Math.Cos(away) / L;
                    if (u <= 0 || u >= 1) continue;
                    float v = r * Sin(away) / L, e = Math.Abs(v) / (wid[q] * Out[(int)(u * T)]);
                    if (e >= 1) continue;
                    float side = Sin(th - away + .8) * (v > 0 ? -1 : 1), l = Clamp(Light[(int)(u * T)] * (1 + .2f * side) * Crease[(int)(e * T)] * Edge[(int)(e * T)] * lit[q] * 1.12f);
                    if (l >= .015f) { glyph[i] = Glyph[(int)(l * 255)]; color[i] = Dim(Tint[(int)(u * 255)], (.42f + .58f * l) * bright); }
                    break;
                }
            }
        }
    }
}
