#pragma once
// Modules and their settings. Nothing here knows about Minecraft, so it can be tested on any computer.
// The menu writes these from the game's client thread while the world's server thread reads them, hence the atomics.
#include <atomic>
#include <deque>
#include <string>
#include <string_view>
#include <vector>

namespace ns {

enum class Cat { Combat, Movement, Visual, Player, World, Troll };
inline constexpr int         catCount = 6;
inline constexpr char const* catName[catCount]{"Combat", "Movement", "Visual", "Player", "World", "Troll"};

struct Setting {
    enum class Kind { Number, Switch };
    std::string        name, unit;
    Kind               kind;
    float              min, max, step, initial;
    std::atomic<float> value;

    Setting(std::string n, float v, float lo, float hi, float st, std::string u)
    : name(std::move(n)), unit(std::move(u)), kind(Kind::Number), min(lo), max(hi), step(st), initial(v), value(v) {}
    Setting(std::string n, bool v)
    : name(std::move(n)), kind(Kind::Switch), min(0), max(1), step(1), initial(v ? 1.f : 0.f), value(initial) {}

    void        set(float v);
    float       get() const { return value.load(std::memory_order_relaxed); }
    int         whole() const { return static_cast<int>(get() + (get() < 0 ? -.5f : .5f)); }
    bool        on() const { return get() > .5f; }
    std::string text() const;
};

struct Module {
    Cat                 cat;
    std::string         name, desc;
    bool                once     = false; // does its thing one time
    bool                hold     = false; // on only while its key is down
    bool                remember = true;  // saved between games
    std::atomic<bool>   active{false};
    std::atomic<int>    key{0}; // a Windows virtual key code, 0 for none
    std::deque<Setting> settings;

    Module(Cat c, std::string n, std::string d) : cat(c), name(std::move(n)), desc(std::move(d)) {}

    bool on() const { return active.load(std::memory_order_relaxed); }
    void set(bool v) { active.store(v, std::memory_order_relaxed); }

    Module&  number(std::string n, float v, float lo, float hi, float st, std::string u = "") {
        settings.emplace_back(std::move(n), v, lo, hi, st, std::move(u));
        return *this;
    }
    Module& flag(std::string n, bool v) {
        settings.emplace_back(std::move(n), v);
        return *this;
    }
    Setting& operator[](std::size_t i) { return settings[i]; }
};

std::deque<Module>& modules();
Module*             find(std::string_view name);

/// Text of the settings file, and back again. Bad or old files are read as far as they make sense.
std::string saveText();
void        loadText(std::string const& json);

std::string keyName(int vk);

// The ones the game code asks for by name.
extern Module &killAura, &triggerBot, &aimAssist, &reach, &velocity;
extern Module &sprint, &speed, &fly, &highJump, &lowGravity, &noFall;
extern Module &esp, &tracers, &xray, &fullbright, &zoom, &targetPanel, &moduleList;
extern Module &godMode, &noHunger, &autoTotem, &autoHeal;
extern Module &scaffold, &fastBreak, &alwaysDay, &clearSkies;

struct Ore {
    char const* setting;
    unsigned    color;
    std::vector<char const*> blocks;
};
std::vector<Ore> const& ores();

} // namespace ns
