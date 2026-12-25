#include "gui/Canvas.h"

#include "gui/Icons.h"

#include <algorithm>
#include <cmath>
#include <string>
#include <unordered_map>

namespace ns::gui {

namespace {
/// How far a round corner is set in, in whole pixels, for a row this many pixels from the edge.
int inset(int row, int radius) {
    float const d = static_cast<float>(radius) - static_cast<float>(row) - .5f;
    return static_cast<int>(std::lround(static_cast<float>(radius) - std::sqrt(std::max(0.f, static_cast<float>(radius * radius) - d * d))));
}
} // namespace

void Canvas::round(float x, float y, float w, float h, float r, Color c, int slack) {
    if (w <= 0 || h <= 0 || c.a <= .004f) return;
    r             = std::min(r, std::min(w, h) / 2);
    int const rad = static_cast<int>(std::lround(r * pixels));
    float const p = 1 / pixels;
    if (rad <= 0) return rect(x, y, w, h, c);
    // Rows that are set in by the same amount become one rectangle.
    for (int from = 0; from < rad;) {
        int const in = inset(from, rad);
        int       to = from + 1;
        while (to < rad && in - inset(to, rad) <= slack) ++to;
        float const sx = static_cast<float>(in) * p, rh = static_cast<float>(to - from) * p;
        rect(x + sx, y + static_cast<float>(from) * p, w - 2 * sx, rh, c);
        rect(x + sx, y + h - static_cast<float>(to) * p, w - 2 * sx, rh, c);
        from = to;
    }
    float const edge = static_cast<float>(rad) * p;
    if (h > 2 * edge) rect(x, y + edge, w, h - 2 * edge, c);
}

void Canvas::box(float x, float y, float w, float h, float r, Color fill, Color edge) {
    float const t = std::max(1.f, std::round(pixels / 2)) / pixels;
    // The edge sits under an opaque-enough fill, so see-through edges are mixed into it first.
    Color solid = mix(fill, edge, edge.a);
    solid.a     = fill.a;
    round(x, y, w, h, r, solid);
    round(x + t, y + t, w - 2 * t, h - 2 * t, std::max(0.f, r - t), fill);
}

void Canvas::glow(float x, float y, float w, float h, float r, float reach, Color c) {
    if (c.a <= .01f) return;
    int const steps = reach > 9 ? 5 : 3;
    for (int i = steps; i > 0; --i) {
        float const k = static_cast<float>(i) / steps, s = reach * k;
        round(x - s, y - s, w + 2 * s, h + 2 * s, r + s, c.fade((steps == 5 ? .30f : .42f) * (1.15f - k)), std::max(2, static_cast<int>(pixels)));
    }
}

void Canvas::icon(std::string_view name, float x, float y, float size, Color c) {
    static std::unordered_map<std::string, IconEntry const*> const byName = [] {
        std::unordered_map<std::string, IconEntry const*> m;
        for (int i = 0; i < iconCount; ++i) m.emplace(icons[i].name, &icons[i]);
        return m;
    }();
    auto it = byName.find(std::string(name));
    if (it == byName.end() || c.a <= .01f) return;
    float const p = size / static_cast<float>(iconSize);
    for (int i = 0; i < it->second->count; ++i) {
        auto const& r = iconRuns[it->second->first + i];
        rect(x + r.x * p, y + r.y * p, r.length * p, p, c.fade(r.strength / 3.f));
    }
}

void Canvas::line(float x0, float y0, float x1, float y1, float thick, Color c) {
    // Slanted lines are made of short steps, cut at the edge of the screen first so none are wasted.
    float dx = x1 - x0, dy = y1 - y0, from = 0, to = 1;
    auto  cut = [&](float p, float q) {
        if (p == 0) return q >= 0;
        float const t = q / p;
        if (p < 0) from = std::max(from, t);
        else to = std::min(to, t);
        return from <= to;
    };
    if (!cut(-dx, x0) || !cut(dx, width - x0) || !cut(-dy, y0) || !cut(dy, height - y0)) return;
    float const ax = x0 + dx * from, ay = y0 + dy * from, bx = x0 + dx * to, by = y0 + dy * to;
    dx = bx - ax;
    dy = by - ay;
    bool const flat = std::abs(dx) > std::abs(dy);
    int const  n    = std::clamp(static_cast<int>(std::min(std::abs(dx), std::abs(dy)) * pixels / std::max(1.f, thick * pixels * .5f)) + 1, 1, 160);
    for (int i = 0; i < n; ++i) {
        float const a = static_cast<float>(i) / static_cast<float>(n), b = static_cast<float>(i + 1) / static_cast<float>(n), m = (a + b) / 2;
        if (flat) rect(std::min(ax + dx * a, ax + dx * b), ay + dy * m - thick / 2, std::abs(dx) / static_cast<float>(n), thick, c);
        else rect(ax + dx * m - thick / 2, std::min(ay + dy * a, ay + dy * b), thick, std::abs(dy) / static_cast<float>(n), c);
    }
}

} // namespace ns::gui
