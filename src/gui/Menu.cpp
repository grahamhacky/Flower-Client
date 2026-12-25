#include "gui/Menu.h"

#include "core/Friends.h"

#include <algorithm>
#include <cmath>

namespace ns::gui {

namespace {
constexpr float W = 580, H = 328, RAIL = 134, PAD = 16, GAP = 8, TW = (W - RAIL - PAD - 4 - GAP) / 2, TH = 44, HEAD = 58, SHEET = 244;

float ease(double t) {
    float const c = 1 - std::clamp(static_cast<float>(t), 0.f, 1.f);
    return 1 - c * c * c;
}
std::string plain(std::string_view s) {
    std::string o;
    for (char c : s)
        if (c != ' ' && c != '-') o += static_cast<char>(c >= 'A' && c <= 'Z' ? c + 32 : c);
    return o;
}
/// Shortens text so it fits, with dots at the end.
std::string fit(Canvas& g, std::string s, float size, float room) {
    if (g.measure(s, size) <= room) return s;
    while (!s.empty() && g.measure(s + "...", size) > room) {
        do s.pop_back();
        while (!s.empty() && (static_cast<unsigned char>(s.back()) & 0xC0) == 0x80); // never cut a letter in half
        if (!s.empty() && static_cast<unsigned char>(s.back()) >= 0xC0) s.pop_back();
    }
    return s + "...";
}
constexpr float small = .85f, title = 1.5f;
} // namespace

void Menu::open() {
    mOpen     = true;
    mOpenedAt = -1;
    mTilesOf  = -1;
    mBinding  = nullptr;
    mSliding  = nullptr;
    mMoving   = false;
    mX        = mWidth / 2;
    mY        = mHeight / 2;
}
void Menu::close() {
    if (!mOpen) return;
    mOpen      = false;
    mSheetOpen = false;
    mBinding   = nullptr;
    mSliding   = nullptr;
    mMoving    = false;
    mSearch.clear();
    mHits.clear();
    save();
}

float Menu::glide(std::string const& key, float want, float speed) {
    auto [it, fresh] = mAnim.try_emplace(key, want);
    float& v         = it->second;
    v += (want - v) * (1 - std::exp(-speed * mStep));
    if (std::abs(want - v) < .004f) v = want;
    return v;
}
bool Menu::over(float x, float y, float w, float h) const {
    return mReachable && !mMoving && !mSliding && mX >= x && mX < x + w && mY >= y && mY < y + h;
}
void  Menu::hit(float x, float y, float w, float h, std::function<void(int, float, float)> act) { mHits.push_back({x, y, w, h, std::move(act)}); }
float Menu::breath() const { return .875f + .125f * static_cast<float>(std::sin(mNow * 1.745)); }
float Menu::left() const { return std::round(std::clamp((mWidth - W) / 2 + offsetX, 0.f, std::max(0.f, mWidth - W))); }
float Menu::top() const { return std::round(std::clamp((mHeight - H) / 2 + offsetY, 0.f, std::max(0.f, mHeight - H))); }
void  Menu::flip(Module& m) {
    m.set(!m.on());
    save();
}
void Menu::closeSheet() {
    mSheetOpen = false;
    mBinding   = nullptr;
    save();
}
std::vector<Module*> Menu::shown() const {
    std::vector<Module*> l;
    std::string const    want = plain(mSearch);
    for (auto& m : modules())
        if (!want.empty() ? plain(m.name).find(want) != std::string::npos : mTab == catCount ? m.on() : static_cast<int>(m.cat) == mTab) l.push_back(&m);
    return l;
}

void Menu::draw(Canvas& g, double seconds) {
    if (!mOpen) return;
    if (mOpenedAt < 0) {
        mOpenedAt = seconds;
        mNow      = seconds;
    }
    mStep   = std::clamp(static_cast<float>(seconds - mNow), 0.f, .1f);
    mNow    = seconds;
    mWidth  = g.width;
    mHeight = g.height;
    mX      = std::clamp(mX, 0.f, mWidth);
    mY      = std::clamp(mY, 0.f, mHeight);
    mHits.clear();

    float const k = ease((seconds - mOpenedAt) / .22), x = left(), y = top() + std::round((1 - k) * 14);
    g.layer();
    g.rect(0, 0, mWidth, mHeight, Color(0x000000, .42f * k));
    g.glow(x, y, W, H, 14, 18, accent.fade(.5f * k * breath()));
    g.box(x, y, W, H, 14, window.fade(k), accent.fade(.62f));
    // Two lights that chase each other round the edge of the window.
    for (int i = 0; i < 2; ++i) {
        double const turn = std::fmod(seconds / 9 + i * .5, 1.0) * 2 * (W + H);
        float const  at   = static_cast<float>(turn);
        for (int s = 0; s < 4; ++s) {
            float const half = 16.f + 16.f * static_cast<float>(s);
            Color const c    = Color(0xFF9BD0, .32f * k);
            if (at < W) { float const a = std::max(14.f, at - half), b = std::min(W - 14, at + half); if (b > a) g.rect(x + a, y, b - a, .8f, c); }
            else if (at < W + H) { float const p = at - W, a = std::max(14.f, p - half), b = std::min(H - 14, p + half); if (b > a) g.rect(x + W - .8f, y + a, .8f, b - a, c); }
            else if (at < 2 * W + H) { float const p = 2 * W + H - at, a = std::max(14.f, p - half), b = std::min(W - 14, p + half); if (b > a) g.rect(x + a, y + H - .8f, b - a, .8f, c); }
            else { float const p = 2 * (W + H) - at, a = std::max(14.f, p - half), b = std::min(H - 14, p + half); if (b > a) g.rect(x, y + a, .8f, b - a, c); }
        }
    }
    hit(x, y, W, H, [](int, float, float) {});
    hit(x, y, W, HEAD - 6, [this, x, y](int b, float cx, float cy) {
        if (b != 0) return;
        mMoving = true;
        mGrabX  = cx - x;
        mGrabY  = cy - y;
    });

    float const out = glide("sheet", mSheetOpen ? 1.f : 0.f, 16);
    mReachable      = !mSheetOpen;
    rail(g, x, y, k);
    tiles(g, x + RAIL, y, k);
    mReachable = true;
    if (mSheet && out > .01f) {
        g.layer();
        g.round(x + .5f, y + .5f, W - 1, H - 1, 13.5f, Color(0x060406, .72f * out));
        if (mSheetOpen) hit(x, y, W, H, [this](int, float, float) { closeSheet(); });
        sheet(g, x + W - 8 - SHEET + std::round((1 - out) * 18), y + 8, out);
    }

    // The pointer. The game hides its own while you play.
    g.layer();
    for (int i = 0; i < 9; ++i) g.rect(mX - .8f, mY + i - .8f, std::min(i, 7) * .8f + 2.4f, 1.9f, Color(0x000000, .85f * k));
    for (int i = 0; i < 9; ++i) g.rect(mX, mY + i, std::min(i, 7) * .8f + .8f, 1, mix(white, accent2, i / 9.f).fade(k));
}

void Menu::rail(Canvas& g, float x, float y, float k) {
    g.glow(x + PAD + 6, y + 23, 70, 8, 4, 12, accent.fade(.42f * k * breath()));
    g.text("Nightshade", x + PAD, y + 21, title, white.fade(k));
    float const ry = y + HEAD, h = 30;
    int const   at = mSearch.empty() ? mTab : -1;
    if (at >= 0) {
        float const ty = ry + glide("tab", at * h + (at == catCount ? 8.f : 0.f), 18);
        g.glow(x + 8, ty, RAIL - 20, h - 3, 8, 7, accent.fade(.6f * k * breath()));
        g.box(x + 8, ty, RAIL - 20, h - 3, 8, lit.fade(k), accent);
    }
    for (int i = 0; i <= catCount; ++i) {
        float const cy = ry + i * h + (i == catCount ? 8.f : 0.f);
        int         on = 0;
        for (auto& m : modules())
            if (m.on() && (i == catCount || static_cast<int>(m.cat) == i)) ++on;
        char const* const name = i == catCount ? "Active" : catName[i];
        bool const        here = i == at, o = over(x + 8, cy, RAIL - 20, h - 3);
        Color const       c = (here || o ? white : soft).fade(k);
        g.icon(name, x + 17, cy + 6.5f, 14, here ? accent2.fade(k) : c);
        g.text(name, x + 38, cy + 9.5f, 1, c);
        if (on) {
            auto const n = std::to_string(on);
            g.text(n, x + RAIL - 22 - g.measure(n, small), cy + 10, small, accent2.fade(k));
        }
        hit(x + 8, cy, RAIL - 20, h, [this, i](int, float, float) {
            mTab = i;
            mSearch.clear();
            mScroll    = 0;
            mSheetOpen = false;
        });
    }
    bool const ok = friends.hosting();
    if (ok) g.glow(x + 18, y + H - 23, 6, 6, 3, 6, accent.fade(k * breath()));
    g.round(x + 18, y + H - 23, 6, 6, 3, (ok ? accent : soft).fade(k));
    g.text(ok ? "Ready" : "Locked here", x + 30, y + H - 24, small, soft.fade(k));
}

float Menu::chip(Canvas& g, std::string const& s, float x, float y, bool on, std::function<void()> act) {
    float const w = g.measure(s, 1) + 20;
    bool const  o = over(x, y, w, 19);
    if (on) g.glow(x, y, w, 19, 9, 6, accent.fade(.6f * breath()));
    g.round(x, y, w, 19, 9, on ? (o ? accent2 : accent) : o ? hair : field);
    g.text(s, x + 10, y + 5.5f, 1, white);
    hit(x, y, w, 19, [act = std::move(act)](int, float, float) { act(); });
    return x + w + 5;
}

float Menu::who(Canvas& g, float x, float y) {
    auto const l = friends.copy();
    if (!l.hosting || l.here.empty()) {
        g.text(l.hosting ? "Friends show up here when they join your world." : "Open a world of your own to use these.", x, y + 6, small, soft);
        return y + 19;
    }
    float const end = x + W - RAIL - PAD - 8;
    float       at  = chip(g, "Everyone", x, y, l.everyone, [] { friends.pickEveryone(); });
    int         hidden = 0;
    bool        second = false;
    auto        room   = [&](float w) {
        if (at + w <= end) return true;
        if (second) return false;
        second = true;
        at     = x;
        y += 23;
        return true;
    };
    bool any = false;
    for (auto& m : modules()) any |= m.cat == Cat::Troll && m.on();
    float const stop = any ? g.measure("Stop all", 1) + 25 : 0;
    for (auto& name : l.here) {
        auto const s = fit(g, name, 1, 110);
        if (!room(g.measure(s, 1) + 20 + (second ? stop + 30 : 0))) { ++hidden; continue; }
        at = chip(g, s, at, y, !l.everyone && l.picked.contains(name), [name] { friends.pick(name); });
    }
    if (hidden) {
        auto const s = "+" + std::to_string(hidden);
        g.text(s, at, y + 6, small, soft);
        at += g.measure(s, small) + 6;
    }
    if (any && room(stop)) chip(g, "Stop all", at, y, false, [] {
        for (auto& m : modules())
            if (m.cat == Cat::Troll) m.set(false);
    });
    if (!l.cheats) {
        y += 21;
        g.text("Some pranks need Cheats switched on in this world's settings.", x, y + 4, small, accent2);
    }
    return y + 19;
}

void Menu::tiles(Canvas& g, float x, float y, float k) {
    g.text(!mSearch.empty() ? "Results" : mTab == catCount ? "Active" : catName[mTab], x + 4, y + 21, title, white.fade(k));
    // Search: just start typing.
    float const fx = x + W - RAIL - PAD - 150, fy = y + 15, sk = glide("search", mSearch.empty() ? 0.f : 1.f, 16);
    g.glow(fx, fy, 150, 22, 11, 6, accent.fade(.5f * sk));
    g.box(fx, fy, 150, 22, 11, tile.fade(k), mix(hair, accent, sk));
    g.icon("Search", fx + 8, fy + 6, 10, soft.fade(k));
    g.text(mSearch.empty() ? "Type to search" : mSearch, fx + 23, fy + 7, 1, (mSearch.empty() ? soft : white).fade(k));
    if (!mSearch.empty() && std::fmod(mNow, 1.0) < .5) g.rect(fx + 24 + g.measure(mSearch, 1), fy + 6, 1, 10, accent);

    auto const list = shown();
    float      from = y + HEAD - 2;
    float const to  = y + H - 12;
    if (mSearch.empty() && mTab == static_cast<int>(Cat::Troll)) from = who(g, x + 4, y + HEAD - 6) + 7;
    if (list.empty()) {
        g.text(mSearch.empty() ? "Nothing is on yet." : "Nothing by that name.", x + 4, from + 8, 1, soft.fade(k));
        mMaxScroll = 0;
        return;
    }
    // Whole rows only: nothing is ever cut off, so nothing has to be clipped.
    int const rows = static_cast<int>((list.size() + 1) / 2), fits = std::max(1, static_cast<int>((to - from + GAP) / (TH + GAP)));
    mMaxScroll     = static_cast<float>(std::max(0, rows - fits));
    mScroll        = std::clamp(mScroll, 0.f, mMaxScroll);
    float const off = glide("scroll", mScroll, 20);
    int const   of  = mSearch.empty() ? mTab : 100;
    if (of != mTilesOf) {
        mTilesOf = of;
        mTilesAt = mNow;
        mAnim["scroll"] = mScroll;
    }
    for (std::size_t i = 0; i < list.size(); ++i) {
        Module&     m   = *list[i];
        float const row = static_cast<float>(i / 2) - off;
        float const vis = std::clamp(1 - std::max(-row, row - static_cast<float>(fits - 1)) * 1.6f, 0.f, 1.f); // fades at the ends
        float const a   = std::min(vis, ease((mNow - mTilesAt - (static_cast<double>(i) - 2 * std::floor(off)) * .03) / .28)) * k;
        if (a <= .02f) continue;
        float const tx = x + 4 + static_cast<float>(i % 2) * (TW + GAP), ty = from + 2 + row * (TH + GAP) + (1 - ease((mNow - mTilesAt) / .28)) * 10;
        bool const  usable = vis > .9f, gear = usable && over(tx + TW - 32, ty, 32, TH), o = usable && !gear && over(tx, ty, TW, TH);
        float const on = glide("on " + m.name, m.on() ? 1.f : 0.f, 12), lift = glide("lift " + m.name, o || gear ? 1.f : 0.f, 16);
        float const in = glide("in " + m.name, mPressed == m.name ? 1.f : 0.f, 30);
        g.glow(tx, ty, TW, TH, 10, 7, accent.fade(a * std::max(.75f * on * breath(), .32f * lift)));
        g.box(tx + in, ty + in, TW - 2 * in, TH - 2 * in, 10, mix(mix(tile, Color(0x1D151E), lift), mix(lit, Color(0x3D0924), lift), on).fade(a),
              mix(mix(hair, Color(0x9A1A5C), lift), accent, on));
        g.icon(m.name, tx + 12, ty + 14, 16, mix(Color(0xD8CBD4), Color(0xFF86C2), on).fade(a));
        Color const sub = mix(soft, Color(0xE5A9C7), on).fade(a);
        g.text(m.name, tx + 40, ty + 11, 1, white.fade(a));
        g.text(fit(g, m.desc, small, TW - 74), tx + 40, ty + 25, small, sub);
        if (int const vk = m.key.load()) {
            auto const  s  = keyName(vk);
            float const kx = tx + 46 + g.measure(m.name, 1), kw = g.measure(s, small) + 8;
            if (kx + kw < tx + TW - 34) {
                g.round(kx, ty + 9.5f, kw, 11, 3, Color(0x352D37, a));
                g.text(s, kx + 4, ty + 11.5f, small, sub);
            }
        }
        if (gear) g.round(tx + TW - 30, ty + 11, 22, 22, 7, Color(0x3A303B, a));
        for (int l = 0; l < 3; ++l) { // three little sliders
            float const ly = ty + 18 + static_cast<float>(l) * 4, knob = tx + TW - 24 + (l == 1 ? 1.5f : 6.f);
            Color const c = gear ? white.fade(a) : sub;
            g.rect(tx + TW - 24, ly, 10, .7f, c);
            g.rect(knob, ly - .8f, 1.6f, 2.3f, c);
        }
        if (usable) hit(tx, ty, TW, TH, [this, &m, tx](int b, float cx, float) {
            if (b == 0 && cx < tx + TW - 32) {
                mPressed = m.name;
                flip(m);
                return;
            }
            showSheet(m);
            if (b == 2) mBinding = &m;
        });
    }
    if (mMaxScroll > 0) {
        float const h = to - from, t = std::max(18.f, h * static_cast<float>(fits) / static_cast<float>(rows));
        g.round(x + W - RAIL - 8, from + (h - t) * off / mMaxScroll, 3, t, 1.5f, accent.fade(k));
    }
}

void Menu::button(Canvas& g, std::string const& key, std::string const& s, float x, float y, float w, float h, float on, std::function<void()> act) {
    float const lift = glide(key + " over", over(x, y, w, h) ? 1.f : 0.f, 16), in = glide(key + " in", mPressed == key ? .7f : 0.f, 30);
    g.glow(x, y, w, h, 8, 7, accent.fade(std::max(.7f * on * breath(), .4f * lift)));
    g.box(x + in, y + in, w - 2 * in, h - 2 * in, 8, mix(mix(field, hair, lift), mix(accent, accent2, lift), on), mix(mix(hair, accent, lift), Color(0xFF9BD0), on));
    g.text(s, x + (w - g.measure(s, 1)) / 2, y + h / 2 - 4, 1, white);
    hit(x, y, w, h, [this, key, act = std::move(act)](int b, float, float) {
        if (b != 0) return;
        mPressed = key;
        act();
    });
}

void Menu::toggle(Canvas& g, float x, float y, float k) {
    g.glow(x, y, 24, 14, 7, 5, accent.fade(.6f * k * breath()));
    g.round(x, y, 24, 14, 7, mix(track, accent, k));
    g.round(x + 2 + 10 * k, y + 2, 10, 10, 5, white);
}

void Menu::slide(float x) {
    if (mSliding) mSliding->set(mSliding->min + (mSliding->max - mSliding->min) * std::clamp((x - mSlideX) / mSlideW, 0.f, 1.f));
}

void Menu::sheet(Canvas& g, float x0, float y0, float k) {
    Module&     m = *mSheet;
    float const h = H - 16, x = x0 + PAD, w = SHEET - PAD * 2, r = x + w;
    float       y = y0 + 16;
    g.glow(x0, y0, SHEET, h, 11, 12, accent.fade(.45f * k * breath()));
    g.box(x0, y0, SHEET, h, 11, sheetColor.fade(k), accent.fade(.75f));
    if (k < .85f) return; // text can't fade with the box, so it comes once the box is there
    if (mSheetOpen) hit(x0, y0, SHEET, h, [](int, float, float) {});
    g.text(m.name, x, y + 2, title, white);
    bool const xo = over(r - 14, y - 4, 22, 22);
    if (xo) g.round(r - 14, y - 4, 22, 22, 11, hair);
    g.icon("Close", r - 9, y + 1, 12, xo ? white : soft);
    hit(r - 14, y - 4, 22, 22, [this](int, float, float) { closeSheet(); });
    y += 25;
    g.text(m.desc, x, y, small, soft);
    if (!m.settings.empty()) {
        float const ew = g.measure("Reset", small);
        bool const  eo = over(r - ew - 5, y - 4, ew + 10, 16);
        g.text("Reset", r - ew, y, small, eo ? white : soft);
        hit(r - ew - 5, y - 4, ew + 10, 16, [&m](int, float, float) {
            for (auto& s : m.settings) s.set(s.initial);
        });
    }
    y += 17;

    std::string const kn = mBinding == &m ? "Press a key" : m.key ? keyName(m.key) : "Set key";
    float const       kw = g.measure(kn, 1) + 20, bw = w - kw - 6;
    if (m.hold) button(g, "power", "Hold its key", x, y, bw, 26, glide("on " + m.name, m.on() ? 1.f : 0.f, 18), [] {});
    else button(g, "power", m.once ? "Do it" : m.on() ? "On" : "Turn on", x, y, bw, 26, glide("on " + m.name, m.on() ? 1.f : 0.f, 18), [this, &m] { flip(m); });
    button(g, "key", kn, r - kw, y, kw, 26, 0, [this, &m] { mBinding = &m; });
    y += 38;
    if (mBinding == &m) {
        g.text("Backspace for no key", x, y - 7, small, accent2);
        y += 7;
    }

    int         flags = 0, col = 0;
    float const half  = (w - 14) / 2;
    for (auto& s : m.settings) flags += s.kind == Setting::Kind::Switch;
    for (auto& s : m.settings) {
        std::string const id = m.name + "/" + s.name;
        if (s.kind == Setting::Kind::Number) {
            auto const t = s.text();
            g.text(s.name, x, y, 1, white);
            g.text(t, r - g.measure(t, 1), y, 1, soft);
            bool const  o  = over(x - 4, y - 3, w + 8, 25) || mSliding == &s;
            float const at = x + 5 + (w - 10) * glide(id, (s.get() - s.min) / (s.max - s.min), 40), big = glide(id + " big", o ? 6.f : 5.f, 24);
            g.round(x, y + 15, w, 4, 2, track);
            g.glow(x, y + 15, at - x, 4, 2, 4, accent.fade(.6f));
            g.round(x, y + 15, at - x, 4, 2, accent);
            g.round(at - big, y + 17 - big, 2 * big, 2 * big, big, white);
            hit(x - 4, y - 3, w + 8, 25, [this, &s, x, w](int b, float cx, float) {
                if (b == 1) return s.set(s.initial);
                if (b != 0) return;
                mSliding = &s;
                mSlideX  = x + 5;
                mSlideW  = w - 10;
                slide(cx);
            });
            y += 28;
        } else {
            bool const  two = flags > 4;
            float const cw = two ? half : w, bx = x + (two ? static_cast<float>(col) * (half + 14) : 0);
            g.text(fit(g, s.name, 1, cw - 28), bx, y + 3, 1, white);
            toggle(g, bx + cw - 24, y, glide(id, s.on() ? 1.f : 0.f, 18));
            hit(bx, y - 1, cw, 18, [&s](int b, float, float) {
                if (b == 0) s.set(s.on() ? 0.f : 1.f);
            });
            if (!two || col == 1) y += 20;
            col = two ? 1 - col : 0;
        }
    }
    sheetEnd = y - y0;
}

void Menu::mouseTo(float x, float y) {
    mX = std::clamp(x, 0.f, mWidth);
    mY = std::clamp(y, 0.f, mHeight);
    if (mSliding) slide(mX);
    if (mMoving) {
        float const a = (mWidth - W) / 2, b = (mHeight - H) / 2;
        offsetX = std::clamp(mX - mGrabX - a, -std::max(0.f, a), std::max(0.f, a));
        offsetY = std::clamp(mY - mGrabY - b, -std::max(0.f, b), std::max(0.f, b));
    }
}
void Menu::mouseMove(float dx, float dy) { mouseTo(mX + dx, mY + dy); }
void Menu::mouseDown(int button) {
    if (!mOpen) return;
    mBinding = nullptr;
    for (std::size_t i = mHits.size(); i-- > 0;) {
        auto const& h = mHits[i];
        if (mX < h.x || mX >= h.x + h.w || mY < h.y || mY >= h.y + h.h) continue;
        auto act = h.act; // it may change the list
        act(button, mX, mY);
        if (i > 1 && !mSliding) click();
        return;
    }
}
void Menu::mouseUp() {
    mPressed.clear();
    if (mSliding || mMoving) save();
    mSliding = nullptr;
    mMoving  = false;
}
void Menu::wheel(int notches) {
    if (!mSheetOpen) mScroll = std::clamp(mScroll - static_cast<float>(notches), 0.f, mMaxScroll);
}
bool Menu::key(int vk) {
    if (!mOpen) return false;
    if (mBinding) {
        if (vk != 0x1B) mBinding->key = vk == 0x08 || vk == 0x2E ? 0 : vk;
        mBinding = nullptr;
        save();
        return true;
    }
    if (vk == 0x1B) { // one step back at a time
        if (mSheetOpen) closeSheet();
        else if (!mSearch.empty()) mSearch.clear();
        else close();
        return true;
    }
    if (mSheetOpen) return true;
    if (vk == 0x0D && !mSearch.empty()) {
        if (auto l = shown(); !l.empty()) flip(*l.front());
        return true;
    }
    if (vk == 0x08 && !mSearch.empty()) {
        mSearch.pop_back();
        mScroll = 0;
        return true;
    }
    if (mSearch.size() < 16 && ((vk >= 'A' && vk <= 'Z') || (vk == 0x20 && !mSearch.empty()))) {
        mSearch += static_cast<char>(vk == 0x20 ? ' ' : vk + 32);
        mScroll = 0;
        return true;
    }
    return true;
}

} // namespace ns::gui
