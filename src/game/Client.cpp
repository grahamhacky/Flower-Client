// Your side of the game: the menu, keys, and what's drawn on screen.
#include "core/Friends.h"
#include "core/Module.h"
#include "game/Shared.h"
#include "gui/Menu.h"

#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <map>
#include <optional>

#include "ll/api/event/EventBus.h"
#include "ll/api/event/client/ClientExitLevelEvent.h"
#include "ll/api/event/input/KeyInputEvent.h"
#include "ll/api/event/input/MouseInputEvent.h"
#include "ll/api/event/render/UIRenderEvent.h"
#include "ll/api/event/world/ClientLevelTickEvent.h"
#include "ll/api/memory/Hook.h"
#include "ll/api/service/Bedrock.h"

#include "mc/client/game/IClientInstance.h"
#include "mc/client/game/ClientInstance.h"
#include "mc/client/game/IMinecraftGame.h"
#include "mc/client/gui/CaretMeasureData.h"
#include "mc/client/gui/Font.h"
#include "mc/client/gui/FontHandle.h"
#include "mc/client/gui/FontRepository.h"
#include "mc/client/gui/GuiData.h"
#include "mc/client/gui/TextMeasureData.h"
#include "mc/client/gui/controls/VisualTree.h"
#include "mc/client/gui/screens/ScreenView.h"
#include "mc/client/player/LocalPlayer.h"
#include "mc/client/renderer/game/LevelRenderer.h"
#include "mc/client/renderer/game/LevelRendererPlayer.h"
#include "mc/client/renderer/screen/MinecraftUIRenderContext.h"
#include "mc/deps/core/math/Color.h"
#include "mc/deps/input/MouseAction.h"
#include "mc/deps/input/RectangleArea.h"
#include "mc/world/level/Level.h"

#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <Windows.h>

namespace ns {
namespace {

using gui::Color;
gui::Menu menu;

double seconds() { return std::chrono::duration<double>(std::chrono::steady_clock::now().time_since_epoch()).count(); }

// ---------------------------------------------------------------- drawing with the game's own screen code

class GameCanvas final : public gui::Canvas {
    MinecraftUIRenderContext& mContext;
    Font&                     mFont;
    float                     mUnit; // game screen units in one of ours

public:
    GameCanvas(MinecraftUIRenderContext& context, Font& font, float screenW, float screenH, float unit, float pixelsPerScreenUnit)
    : mContext(context), mFont(font), mUnit(unit) {
        width  = screenW / unit;
        height = screenH / unit;
        pixels = std::max(.5f, unit * pixelsPerScreenUnit);
    }
    void rect(float x, float y, float w, float h, Color c) override {
        mContext.fillRectangle(RectangleArea{x * mUnit, (x + w) * mUnit, y * mUnit, (y + h) * mUnit}, mce::Color{c.r, c.g, c.b, 1.f}, std::clamp(c.a, 0.f, 1.f));
    }
    void text(std::string_view s, float x, float y, float size, Color c) override {
        if (s.empty() || c.a <= .04f) return;
        float const           scale = size * mUnit;
        TextMeasureData const how{scale, 0.f, false, false, false, ui::TextAlignment::Left};
        CaretMeasureData const caret{-1, false};
        mContext.drawText(mFont, RectangleArea{x * mUnit, (x + measure(s, size) + 4) * mUnit, y * mUnit, y * mUnit + 14 * scale},
                          std::string(s), mce::Color{c.r, c.g, c.b, 1.f}, std::clamp(c.a, 0.f, 1.f), ui::TextAlignment::Left, how, caret);
    }
    float measure(std::string_view s, float size) override { return static_cast<float>(mFont.getLineLength(s, 1.f, false)) * size; }
    void  layer() override { mContext.flushText(0, std::nullopt); }
};

// ---------------------------------------------------------------- players, as of the last two ticks

struct Seen {
    std::string name;
    Vec3        now{0, 0, 0}, before{0, 0, 0};
    float       height = 1.8f, away = 0;
    int         health = 0, most = 20;
};
std::vector<Seen>     seen;
double                tickAt    = 0;
float                 worldFov  = 70;
std::optional<double> zoomSince;

ClientInstance* client() {
    auto c = ll::service::getClientInstance();
    return c ? &*c : nullptr;
}
bool playing() {
    auto* c = client();
    return c && c->getLocalPlayer() && c->isInWorldAndNotShowingAnyMenuScreens();
}

void aim(LocalPlayer& you) {
    if (!aimAssist.on() || menu.isOpen()) return;
    Vec3 const  eye   = you.getHeadPos();
    Vec2 const  look  = you.getRotation();
    float       best  = aimAssist[2].get() / 2;
    float       turnX = 0, turnY = 0;
    for (auto& s : seen) {
        if (s.away > aimAssist[1].get() || (aimAssist[3].on() && !friends.wants(s.name))) continue;
        float const dx = s.now.x - eye.x, dy = s.now.y + s.height * .7f - eye.y, dz = s.now.z - eye.z;
        float const yaw   = std::atan2(-dx, dz) * 57.29578f, pitch = -std::atan2(dy, std::sqrt(dx * dx + dz * dz)) * 57.29578f;
        float const byYaw = std::remainder(yaw - look.y, 360.f), byPitch = pitch - look.x, off = std::hypot(byYaw, byPitch);
        if (off > best) continue;
        best  = off;
        turnX = byPitch;
        turnY = byYaw;
    }
    float const k   = std::min(.6f, aimAssist[0].get() * .05f);
    auto&       rot = *you.mBuiltInComponents->mActorRotationComponent;
    rot.mRot->x     = std::clamp(rot.mRot->x + turnX * k, -89.9f, 89.9f);
    rot.mRot->y     = rot.mRot->y + turnY * k;
}

void tick(Level& level) {
    auto* c   = client();
    auto* you = c ? c->getLocalPlayer() : nullptr;
    if (!you) return;
    {
        std::lock_guard l(shared.mutex);
        shared.you = you->getRealName();
    }
    // The one check everything hangs on: is the world being run by this very game?
    if (!ll::service::getServerInstance() || !ll::service::getLevel()) friends.leave();
    if (!friends.hosting()) {
        seen.clear();
        return;
    }
    std::vector<Seen> next;
    level.forEachPlayer([&](Player& p) {
        if (static_cast<Actor*>(&p) == static_cast<Actor*>(you) || !p.isAlive() || p.getDimensionId() != you->getDimensionId()) return true;
        Seen s;
        s.name   = p.getRealName();
        s.now    = p.getFeetPos();
        s.before = s.now;
        for (auto& old : seen)
            if (old.name == s.name) s.before = old.now;
        s.height = std::max(.6f, p.getHeadPos().y - s.now.y + .2f);
        s.away   = you->distanceTo(p.getPosition());
        s.health = p.getHealth();
        s.most   = std::max(1, p.getMaxHealth());
        next.push_back(std::move(s));
        return true;
    });
    std::sort(next.begin(), next.end(), [](auto& a, auto& b) { return a.away < b.away; });
    seen   = std::move(next);
    tickAt = seconds();
    aim(*you);
    if (sprint.on() && !you->isSneaking()) {
        static Vec3 last  = you->getFeetPos();
        Vec3 const  feet  = you->getFeetPos();
        float const yaw   = you->getRotation().y / 57.29578f, dx = feet.x - last.x, dz = feet.z - last.z;
        float const ahead = -std::sin(yaw) * dx + std::cos(yaw) * dz;
        last              = feet;
        if (ahead > .08f && ahead > .7f * std::hypot(dx, dz)) you->setSprinting(true); // forwards only, like the real thing
    }
}

// ---------------------------------------------------------------- what's drawn over the world

struct Eye {
    Vec3  at{0, 0, 0};
    float fx = 0, fy = 0, fz = 1, rx = -1, rz = 0, ux = 0, uy = 1, uz = 0, scale = 1, cx = 0, cy = 0;

    struct Point { float x, y, depth; };
    Point raw(float x, float y, float z) const {
        float const dx = x - at.x, dy = y - at.y, dz = z - at.z;
        float const d = dx * fx + dy * fy + dz * fz, r = dx * rx + dz * rz, u = dx * ux + dy * uy + dz * uz;
        float const k = scale / std::max(.05f, std::abs(d));
        return {cx + r * k, cy - u * k, d};
    }
};

Color healthColor(float k) { return k > .5f ? mix(Color(0xFFD23D), Color(0x3DF58B), k * 2 - 1) : mix(Color(0xFF3B4E), Color(0xFFD23D), k * 2); }
void  frame(gui::Canvas& g, float x0, float y0, float x1, float y1, float t, Color c) {
    if (x1 < 0 || y1 < 0 || x0 > g.width || y0 > g.height || x1 - x0 < .5f || y1 - y0 < .5f) return;
    g.rect(x0, y0, x1 - x0, t, c);
    g.rect(x0, y1 - t, x1 - x0, t, c);
    g.rect(x0, y0, t, y1 - y0, c);
    g.rect(x1 - t, y0, t, y1 - y0, c);
}

void overlay(gui::Canvas& g, IClientInstance& c, LocalPlayer& you) {
    auto* renderer = c.getLevelRenderer();
    if (!renderer || !renderer->mLevelRendererPlayer) return;
    Eye         eye;
    float const deg = 57.29578f;
    eye.at          = renderer->mLevelRendererPlayer->mCameraPos;
    float const pitch = you.getRotation().x / deg, yaw = you.getRotation().y / deg;
    eye.fx = -std::sin(yaw) * std::cos(pitch); eye.fy = -std::sin(pitch); eye.fz = std::cos(yaw) * std::cos(pitch);
    eye.rx = -std::cos(yaw); eye.rz = -std::sin(yaw);
    eye.ux = -std::sin(yaw) * std::sin(pitch); eye.uy = std::cos(pitch); eye.uz = std::cos(yaw) * std::sin(pitch);
    eye.cx = g.width / 2; eye.cy = g.height / 2;
    eye.scale = g.height / 2 / std::tan(std::clamp(worldFov, 1.f, 170.f) / 2 / deg);

    if (xray.on()) {
        std::lock_guard l(shared.mutex);
        for (auto it = shared.ores.rbegin(); it != shared.ores.rend(); ++it) { // nearest last, on top
            float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
            bool  front = true;
            for (int i = 0; i < 8 && front; ++i) {
                auto const p = eye.raw(static_cast<float>(it->x + (i & 1)), static_cast<float>(it->y + (i >> 1 & 1)), static_cast<float>(it->z + (i >> 2)));
                front = p.depth > .2f;
                x0 = std::min(x0, p.x); x1 = std::max(x1, p.x); y0 = std::min(y0, p.y); y1 = std::max(y1, p.y);
            }
            if (!front || x1 < 0 || y1 < 0 || x0 > g.width || y0 > g.height) continue;
            Color const col{ores()[static_cast<std::size_t>(it->kind)].color};
            g.rect(x0, y0, x1 - x0, y1 - y0, col.fade(.16f));
            frame(g, x0, y0, x1, y1, .6f, col.fade(.95f));
        }
    }
    float const part = std::clamp(static_cast<float>((seconds() - tickAt) * 20), 0.f, 1.f);
    for (auto it = seen.rbegin(); it != seen.rend(); ++it) {
        auto const& s = *it;
        float const x = s.before.x + (s.now.x - s.before.x) * part, y = s.before.y + (s.now.y - s.before.y) * part, z = s.before.z + (s.now.z - s.before.z) * part;
        if (tracers.on() && s.away <= tracers[0].get()) {
            auto p = eye.raw(x, y + s.height / 2, z);
            if (p.depth <= .1f) { // behind you: point the line the right way round, off the screen
                float const dx = -(p.x - eye.cx), dy = std::abs(p.y - eye.cy) + 40, reachOut = (g.width + g.height) / std::max(1.f, std::hypot(dx, dy));
                p.x = eye.cx - dx * reachOut;
                p.y = eye.cy + dy * reachOut;
            }
            g.line(eye.cx, g.height * .62f, p.x, p.y, .7f, gui::accent2.fade(.85f));
        }
        if (!esp.on() || s.away > esp[3].get()) continue;
        auto const low = eye.raw(x, y, z), high = eye.raw(x, y + s.height + .1f, z);
        if (low.depth < .3f || high.depth < .3f) continue;
        float const y0 = std::min(low.y, high.y), y1 = std::max(low.y, high.y), half = std::max(1.5f, .42f * eye.scale / std::max(low.depth, .3f)), mid = (low.x + high.x) / 2;
        frame(g, mid - half - .5f, y0 - .5f, mid + half + .5f, y1 + .5f, 1.6f, Color(0x000000, .5f));
        frame(g, mid - half, y0, mid + half, y1, .7f, gui::accent);
        float const k = std::clamp(static_cast<float>(s.health) / static_cast<float>(s.most), 0.f, 1.f);
        if (esp[1].on() && y1 - y0 > 4 && mid > -40 && mid < g.width + 40) {
            g.rect(mid - half - 3.4f, y0 - .3f, 1.8f, y1 - y0 + .6f, Color(0x000000, .6f));
            if (k > 0) g.rect(mid - half - 3.f, y1 - (y1 - y0) * k, 1, (y1 - y0) * k, healthColor(k));
        }
        std::string label = esp[0].on() ? s.name : "";
        if (esp[2].on()) label += (label.empty() ? "" : "  ") + std::to_string(static_cast<int>(s.away)) + "m";
        if (!label.empty() && mid > 0 && mid < g.width) {
            float const w = g.measure(label, .8f);
            g.round(mid - w / 2 - 3, y0 - 12, w + 6, 10, 3, Color(0x070508, .75f), 1);
            g.text(label, mid - w / 2, y0 - 10, .8f, gui::white);
        }
    }
}

void panels(gui::Canvas& g) {
    if (targetPanel.on() && !seen.empty() && seen.front().away <= targetPanel[0].get()) {
        auto const&       s  = seen.front();
        float const       k  = std::clamp(static_cast<float>(s.health) / static_cast<float>(s.most), 0.f, 1.f);
        auto const        hp = std::to_string(s.health) + " / " + std::to_string(s.most);
        float const       w = std::max(120.f, g.measure(s.name, 1) + g.measure(hp, .85f) + 32), x = (g.width - w) / 2, y = g.height * .68f;
        g.glow(x, y, w, 32, 8, 7, gui::accent.fade(.5f));
        g.box(x, y, w, 32, 8, gui::window, gui::accent);
        g.text(s.name, x + 10, y + 8, 1, gui::white);
        g.text(hp, x + w - 10 - g.measure(hp, .85f), y + 9, .85f, gui::soft);
        g.round(x + 10, y + 21, w - 20, 4, 2, gui::track);
        if (k > 0) g.round(x + 10, y + 21, (w - 20) * k, 4, 2, healthColor(k));
    }
    if (moduleList.on()) {
        std::vector<std::pair<float, std::string const*>> l;
        for (auto& m : modules())
            if (m.on() && &m != &moduleList) l.emplace_back(g.measure(m.name, .9f), &m.name);
        std::sort(l.begin(), l.end(), [](auto& a, auto& b) { return a.first > b.first; });
        float y = 4;
        for (auto& [w, name] : l) {
            g.rect(g.width - w - 12, y, w + 12, 11, Color(0x070508, .6f));
            g.rect(g.width - 1.5f, y, 1.5f, 11, gui::accent);
            g.text(*name, g.width - w - 7, y + 2, .9f, gui::accent2);
            y += 11;
        }
    }
}

void render(MinecraftUIRenderContext& context, ScreenView& view) {
    IClientInstance& c   = context.mClient;
    auto*            you = c.getLocalPlayer();
    if (!you) return;
    auto const& tree = view.mVisualTree;
    if (!tree || !std::string_view(*tree->mRootControlName).ends_with(".hud_screen")) return; // once a frame, not once a layer
    glm::vec2 const size = view.mSize;
    if (size.x < 1 || size.y < 1) return;
    auto const        fonts = c.getMinecraftGame_DEPRECATED().getFontRepository();
    auto const&       all   = *fonts->mLoadedFonts;
    std::size_t const id    = fonts->mDefaultFontId;
    if (id >= all.size()) return;
    float const inverse = c.getGuiData()->mInvGuiScale;
    // The menu is laid out for at least 640 by 360, and shrinks or grows to fit any GUI scale.
    float const unit = std::min(size.x / 640, size.y / 360);
    GameCanvas  g(context, *all[id].get(), size.x, size.y, unit, inverse > 0 ? 1 / inverse : 1);
    if (friends.hosting()) {
        overlay(g, c, *you);
        g.layer();
        panels(g);
    }
    menu.draw(g, seconds());
    g.layer();
}

// ---------------------------------------------------------------- keys and mouse

bool isMenuKey(int vk) {
    if (vk == VK_INSERT) return true;
    return vk == VK_RCONTROL || (vk == VK_CONTROL && (GetAsyncKeyState(VK_RCONTROL) & 0x8000));
}
bool down[256]{};

void onKey(ll::event::KeyInputEvent& e) {
    int const  vk     = e.keyCode();
    bool const press  = e.isDown();
    if (vk < 0 || vk > 255) return;
    bool const repeat = press && down[vk];
    down[vk]          = press;
    if (!press) { // releases always reach the game, so nothing gets stuck
        for (auto& m : modules())
            if (m.hold && m.key == vk) m.set(false);
        return;
    }
    if (menu.isOpen()) {
        if (isMenuKey(vk)) {
            if (!repeat) menu.close();
            return e.cancel();
        }
        if (vk == VK_F11 || vk == VK_F2) return;
        if (!(repeat && vk == VK_ESCAPE)) menu.key(vk);
        return e.cancel();
    }
    if (repeat || !playing()) return; // never while typing in chat
    if (isMenuKey(vk)) {
        menu.open();
        return e.cancel();
    }
    if (!friends.hosting()) return;
    for (auto& m : modules()) {
        if (m.key != vk) continue;
        if (m.hold) m.set(true);
        else {
            m.set(!m.on());
            menu.save();
        }
    }
}

float lastX = -1, lastY = -1, unitsPerPixel = 1.f / 3;
void  onMouse(ll::event::MouseInputEvent& e) {
    if (!menu.isOpen()) return;
    int const action = e.actionButtonId();
    if (action == MouseAction::ActionMove || action == MouseAction::ActionMoveRelative) {
        // While you play the game reports movement, not a place, so the menu keeps a pointer of its own.
        float dx = e.dx(), dy = e.dy();
        if (dx == 0 && dy == 0 && lastX >= 0 && action == MouseAction::ActionMove) {
            dx = static_cast<float>(e.x()) - lastX;
            dy = static_cast<float>(e.y()) - lastY;
        }
        lastX = e.x();
        lastY = e.y();
        menu.mouseMove(dx * unitsPerPixel, dy * unitsPerPixel);
        return e.cancel();
    }
    if (action == MouseAction::ActionWheel) {
        if (e.buttonData() != 0) menu.wheel(e.buttonData() > 0 ? 1 : -1);
        return e.cancel();
    }
    if (e.buttonData() == MouseAction::DataUp) return menu.mouseUp(); // let the game see the release
    if (action >= MouseAction::ActionLeft && action <= MouseAction::ActionMiddle) menu.mouseDown(action - MouseAction::ActionLeft);
    e.cancel();
}

// ---------------------------------------------------------------- hooks

LL_TYPE_INSTANCE_HOOK(ReachHook, ll::memory::HookPriority::Normal, LocalPlayer, &LocalPlayer::getPickRange, float) {
    float const usual = origin();
    return reach.on() && friends.hosting() ? std::max(usual, reach[0].get()) : usual;
}
LL_TYPE_INSTANCE_HOOK(FovHook, ll::memory::HookPriority::Normal, LevelRendererPlayer, &LevelRendererPlayer::getFov, float, float a, bool variable) {
    float fov = origin(a, variable);
    if (zoom.on() && friends.hosting() && !menu.isOpen()) {
        if (!zoomSince) zoomSince = seconds();
        float const t = std::clamp(static_cast<float>((seconds() - *zoomSince) / .15), 0.f, 1.f);
        fov /= 1 + (zoom[0].get() - 1) * t * (2 - t);
    } else zoomSince.reset();
    if (variable) worldFov = fov; // the other call is for your hand
    return fov;
}

ll::event::ListenerPtr listeners[5];

} // namespace

void client::start() {
    auto& bus    = ll::event::EventBus::getInstance();
    listeners[0] = bus.emplaceListener<ll::event::AfterUIRenderEvent>([](auto& e) {
        if (menu.isOpen() && !playing()) menu.close(); // chat, a chest or the pause screen came up
        auto&       context = e.uiRenderContext();
        auto&       view    = e.screenView();
        float const inverse = static_cast<IClientInstance&>(context.mClient).getGuiData()->mInvGuiScale;
        glm::vec2 const size = view.mSize;
        if (size.x > 1 && size.y > 1 && inverse > 0) unitsPerPixel = inverse / std::min(size.x / 640, size.y / 360);
        render(context, view);
    });
    listeners[1] = bus.emplaceListener<ll::event::KeyInputEvent>([](auto& e) { onKey(e); });
    listeners[2] = bus.emplaceListener<ll::event::MouseInputEvent>([](auto& e) { onMouse(e); });
    listeners[3] = bus.emplaceListener<ll::event::ClientLevelTickEvent>([](auto& e) { tick(e.level()); });
    listeners[4] = bus.emplaceListener<ll::event::ClientExitLevelEvent>([](auto&) {
        friends.leave();
        seen.clear();
        menu.close();
    });
    ReachHook::hook();
    FovHook::hook();
}
void client::stop() {
    menu.close();
    for (auto& l : listeners) ll::event::EventBus::getInstance().removeListener(l);
    ReachHook::unhook();
    FovHook::unhook();
}
void setSave(std::function<void()> save) { menu.save = std::move(save); }

} // namespace ns
