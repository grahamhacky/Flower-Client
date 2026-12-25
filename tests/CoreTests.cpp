// Checks the menu, settings and saving without Minecraft, and writes what each page draws for tests/preview.py.
#include "core/Friends.h"
#include "core/Module.h"
#include "gui/Icons.h"
#include "gui/Menu.h"

#include <cstdio>
#include <fstream>
#include <set>

using namespace ns;
using namespace ns::gui;

static int bad = 0;
#define CHECK(x) do { if (!(x)) { std::printf("FAIL line %d: %s\n", __LINE__, #x); ++bad; } } while (0)

struct Recorder : Canvas {
    std::ofstream out;
    int           rects = 0;
    float         lowest = 0;
    explicit Recorder(std::string const& file) : out(file) {}
    void rect(float x, float y, float w, float h, Color c) override {
        ++rects;
        if (!(w > 0 && h > 0)) { std::printf("FAIL empty rectangle %g x %g\n", w, h); ++bad; }
        out << "R " << x << ' ' << y << ' ' << w << ' ' << h << ' ' << c.r << ' ' << c.g << ' ' << c.b << ' ' << c.a << '\n';
    }
    void text(std::string_view s, float x, float y, float size, Color c) override {
        if (x + measure(s, size) > width + 1) { std::printf("FAIL text off screen: %s\n", std::string(s).c_str()); ++bad; }
        out << "T " << x << ' ' << y << ' ' << size << ' ' << c.r << ' ' << c.g << ' ' << c.b << ' ' << c.a << ' ' << s << '\n';
    }
    float measure(std::string_view s, float size) override { // Minecraft's own letter widths
        float w = 0;
        for (char c : s) w += std::string_view("i!,.:;|'").contains(c) ? 2.f : c == 'l' ? 3.f : std::string_view(" tI[]").contains(c) ? 4.f : std::string_view("fk\"(){}<>").contains(c) ? 5.f : 6.f;
        return w * size;
    }
    void layer() override { out << "L\n"; }
};

static int page(Menu& m, std::string const& name, double& t) {
    int n = 0;
    for (int i = 0; i < 40; ++i) { Recorder r(name + ".txt"); m.draw(r, t += .05); n = r.rects; }
    return n;
}

int main() {
    std::set<std::string> names;
    for (auto& m : modules()) {
        CHECK(names.insert(m.name).second);
        bool icon = false;
        for (int i = 0; i < iconCount; ++i) icon |= m.name == icons[i].name;
        CHECK(icon);
        for (auto& s : m.settings) CHECK(s.get() >= s.min && s.get() <= s.max);
    }
    std::printf("%zu modules\n", modules().size());
    CHECK(xray.key == 'X' && zoom.key == 'C' && zoom.hold);

    // saving
    killAura.set(true); killAura[0].set(99); CHECK(killAura[0].get() == 7);
    killAura[1].set(9); fly.key = 'G'; find("Freeze")->set(true);
    auto const text = saveText();
    killAura.set(false); killAura[1].set(1); fly.key = 0; find("Freeze")->set(false);
    loadText(text);
    CHECK(killAura.on() && killAura[1].get() == 9 && fly.key == 'G');
    CHECK(!find("Freeze")->on()); // pranks never come back by themselves
    loadText("not json"); loadText("[]"); loadText(R"({"Fly":5,"Speed":{"on":"yes","key":9999,"settings":{"Level":"high"}},"Reach":{"settings":{"Distance":1e40}}})");
    CHECK(killAura.on() && speed[0].get() == 3 && speed.key == 0 && reach[0].get() <= reach[0].max);
    killAura.set(false); fly.key = 0; for (auto& s : killAura.settings) s.set(s.initial);

    // who gets pranked
    friends.update({"Sam", "Player615"}, true);
    CHECK(friends.wants("Sam")); friends.pick("Sam"); CHECK(friends.wants("Sam") && !friends.wants("Player615"));
    friends.pickEveryone(); CHECK(friends.wants("Player615"));

    // the menu
    Menu m; double t = 100; int saves = 0; m.save = [&] { ++saves; };
    m.open(); fullbright.set(true); esp.set(true); xray.set(true); killAura.set(true); sprint.set(true);
    int most = 0;
    for (int c = 0; c < catCount; ++c) { m.show(static_cast<Cat>(c)); int const n = page(m, std::string("page-") + catName[c], t); most = std::max(most, n); }
    for (auto& mod : modules()) {
        m.showSheet(mod); most = std::max(most, page(m, "sheet-" + std::string(&mod == &xray ? "xray" : &mod == &killAura ? "aura" : "other"), t));
        if (m.sheetEnd > 312) { std::printf("FAIL %s settings end at %g\n", mod.name.c_str(), m.sheetEnd); ++bad; }
    }
    std::printf("at most %d rectangles in a frame\n", most);
    CHECK(m.key(0x1B)); CHECK(m.isOpen()); page(m, "other", t);

    // clicking: first Combat tile, then its slider button, then a drag
    m.show(Cat::Combat); page(m, "other", t); killAura.set(false);
    float const x0 = 30, y0 = 16; // where a 580x328 window lands on 640x360
    m.mouseTo(x0 + 134 + 60, y0 + 58 + 20); m.mouseDown(0); m.mouseUp(); CHECK(killAura.on());
    m.mouseDown(0); m.mouseUp(); CHECK(!killAura.on());
    m.mouseDown(1); page(m, "other", t); CHECK(!killAura.on()); // right click opens settings
    m.key(0x1B); page(m, "other", t);
    for (int k : {'F', 'L', 'Y'}) m.key(k);
    page(m, "search", t); m.key(0x0D); CHECK(fly.on()); fly.set(false);
    m.key(0x1B); CHECK(m.isOpen()); m.key(0x1B); CHECK(!m.isOpen()); CHECK(saves > 3);
    m.open(); page(m, "other", t); m.mouseTo(x0 + 200, y0 + 5); m.mouseDown(0); m.mouseMove(-500, -500); m.mouseUp(); page(m, "other", t);
    CHECK(m.offsetX == -30 && m.offsetY == -16);
    std::printf(bad ? "%d problems\n" : "all checks passed\n", bad);
    return bad ? 1 : 0;
}
