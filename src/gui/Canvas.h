#pragma once
// The few things the menu needs from whatever draws it: the game, or the preview in tests/.
#include <string_view>

namespace ns::gui {

struct Color {
    float r = 1, g = 1, b = 1, a = 1;
    constexpr Color() = default;
    constexpr Color(unsigned rgb, float alpha = 1)
    : r(((rgb >> 16) & 255) / 255.f), g(((rgb >> 8) & 255) / 255.f), b((rgb & 255) / 255.f), a(alpha) {}
    constexpr Color fade(float k) const {
        Color c = *this;
        c.a *= k;
        return c;
    }
};
constexpr Color mix(Color x, Color y, float t) {
    Color c;
    c.r = x.r + (y.r - x.r) * t;
    c.g = x.g + (y.g - x.g) * t;
    c.b = x.b + (y.b - x.b) * t;
    c.a = x.a + (y.a - x.a) * t;
    return c;
}

class Canvas {
public:
    float width = 640, height = 360; // in canvas units
    float pixels = 3;                // screen pixels in one unit

    virtual ~Canvas()                                                            = default;
    virtual void  rect(float x, float y, float w, float h, Color c)              = 0;
    virtual void  text(std::string_view s, float x, float y, float size, Color c) = 0; // size 1 is the game's own text size
    virtual float measure(std::string_view s, float size)                        = 0;
    virtual void  layer()                                                        = 0; // later shapes go over earlier text

    /// Rows of a corner are merged until they differ by more than `slack` pixels: 0 is smooth, more is cheaper.
    void round(float x, float y, float w, float h, float r, Color c, int slack = 0);
    /// A rounded box with a hairline edge.
    void box(float x, float y, float w, float h, float r, Color fill, Color edge);
    /// Light spilling out from a rounded box. Draw it first.
    void glow(float x, float y, float w, float h, float r, float reach, Color c);
    void icon(std::string_view name, float x, float y, float size, Color c);
    void line(float x0, float y0, float x1, float y1, float thick, Color c);
};

} // namespace ns::gui
