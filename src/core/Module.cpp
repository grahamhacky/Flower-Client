#include "core/Module.h"

#include <algorithm>
#include <cmath>
#include <cstdio>

#include <nlohmann/json.hpp>

namespace ns {

void Setting::set(float v) {
    if (!std::isfinite(v)) return;
    v = min + std::round((v - min) / step) * step;
    value.store(std::clamp(v, min, max), std::memory_order_relaxed);
}
std::string Setting::text() const {
    char b[32];
    std::snprintf(b, sizeof b, step < 1 ? "%.1f" : "%.0f", static_cast<double>(get()));
    return unit.empty() ? b : std::string(b) + (unit == "x" || unit == "%" ? "" : " ") + unit;
}

std::deque<Module>& modules() {
    static std::deque<Module> all;
    return all;
}
Module* find(std::string_view name) {
    for (auto& m : modules())
        if (m.name == name) return &m;
    return nullptr;
}

namespace {
Module& add(Cat c, char const* n, char const* d) { return modules().emplace_back(c, n, d); }
Module& keyed(Module& m, int key, bool hold = false) {
    m.key  = key;
    m.hold = hold;
    if (hold) m.remember = false;
    return m;
}
Module& troll(char const* n, char const* d, bool once) {
    auto& m    = add(Cat::Troll, n, d);
    m.once     = once;
    m.remember = false;
    return m;
}
} // namespace

Module& killAura = add(Cat::Combat, "Kill Aura", "Hits players near you.")
                       .number("Range", 4, 2, 7, .5f, "blocks").number("Hits per second", 6, 1, 15, 1)
                       .flag("Only if you can see them", true).flag("Picked in Troll only", false);
Module& triggerBot = add(Cat::Combat, "Trigger Bot", "Hits whoever you aim at.")
                         .number("Range", 4, 2, 7, .5f, "blocks").number("Hits per second", 8, 1, 15, 1)
                         .flag("Picked in Troll only", false);
Module& aimAssist = add(Cat::Combat, "Aim Assist", "Pulls your aim to players.")
                        .number("Strength", 4, 1, 10, 1).number("Range", 6, 3, 16, 1, "blocks")
                        .number("View angle", 60, 10, 180, 10, "deg").flag("Picked in Troll only", false);
Module& reach    = add(Cat::Combat, "Reach", "Click things further away.").number("Distance", 7, 5, 12, .5f, "blocks");
Module& velocity = add(Cat::Combat, "Velocity", "Hits don't knock you back.");

Module& sprint     = add(Cat::Movement, "Sprint", "Always runs when you walk.");
Module& speed      = add(Cat::Movement, "Speed", "Makes you faster.").number("Level", 3, 1, 10, 1);
Module& fly        = add(Cat::Movement, "Fly", "Double jump to fly.");
Module& highJump   = add(Cat::Movement, "High Jump", "Jump much higher.").number("Level", 3, 1, 10, 1);
Module& lowGravity = add(Cat::Movement, "Low Gravity", "Falls you down slowly.");
Module& noFall     = add(Cat::Movement, "No Fall", "No damage from falling.");

Module& esp = add(Cat::Visual, "ESP", "See players through walls.")
                  .flag("Names", true).flag("Health", true).flag("Distance", true).number("Range", 96, 16, 256, 16, "blocks");
Module& tracers = add(Cat::Visual, "Tracers", "Draws lines to players.").number("Range", 96, 16, 256, 16, "blocks");
Module& xray    = []() -> Module& {
    auto& m = keyed(add(Cat::Visual, "X-Ray", "Shows ores through walls."), 'X');
    m.number("Range", 16, 8, 32, 4, "blocks");
    for (auto& o : ores()) m.flag(o.setting, o.setting != std::string_view("Coal") && o.setting != std::string_view("Copper"));
    return m;
}();
Module& fullbright  = add(Cat::Visual, "Fullbright", "See in the dark.");
Module& zoom        = keyed(add(Cat::Visual, "Zoom", "Hold its key to zoom in."), 'C', true).number("Amount", 4, 2, 12, 1, "x");
Module& targetPanel = add(Cat::Visual, "Target Panel", "Health of the nearest player.").number("Range", 12, 4, 32, 2, "blocks");
Module& moduleList  = add(Cat::Visual, "Module List", "Shows what's switched on.");

Module& godMode   = add(Cat::Player, "God Mode", "Nothing can hurt you.");
Module& noHunger  = add(Cat::Player, "No Hunger", "Keeps your food bar full.");
Module& autoTotem = add(Cat::Player, "Auto Totem", "Totems go to your off hand.");
Module& autoHeal  = add(Cat::Player, "Regeneration", "Heals you all the time.").number("Level", 2, 1, 5, 1);

Module& scaffold   = add(Cat::World, "Scaffold", "Builds under your feet.").flag("Use up blocks", true).flag("Stop on sneak", true);
Module& fastBreak  = add(Cat::World, "Fast Break", "Mines much faster.").number("Level", 5, 1, 20, 1);
Module& alwaysDay  = add(Cat::World, "Always Day", "Keeps the sun up.");
Module& clearSkies = add(Cat::World, "Clear Skies", "Stops rain and storms.");

namespace {
[[maybe_unused]] bool const trolls = [] {
    troll("Launch", "Sends them flying. Soft landing.", true);
    troll("Fake Lightning", "A flash and a bang. Harmless.", true);
    troll("Creeper Hiss", "A hiss right behind them.", true);
    troll("Jump Scare", "A scream and a skull.", true);
    troll("Turn Around", "Spins them to face backwards.", true);
    troll("Butterfingers", "They drop what they hold.", true);
    troll("Bring", "Brings them to you.", true);
    troll("Go To", "Takes you to them.", true);
    troll("Swap Places", "You two trade spots.", true);
    troll("Chicken Rain", "It's raining chickens.", true);
    troll("Pig Ride", "Sits them on a pig.", true);
    troll("Fake Death", "Shows them \"You Died!\"", true);
    troll("Fake Ban", "Kicks them. They can rejoin.", true);
    troll("Shuffle", "Mixes up their hotbar.", true);
    troll("Freeze", "They can't walk or jump.", false);
    troll("Moon Gravity", "They float when they jump.", false);
    troll("Drunk", "Makes their screen wobble.", false);
    troll("Lights Out", "Darkness closes in on them.", false);
    troll("Footsteps", "Steps behind them.", false);
    troll("Cage", "Locks them in an ice box.", false);
    troll("Fake Diamonds", "Stone turns to diamond ore.", false);
    troll("Floor Is Lava", "The ground looks like magma.", false);
    troll("Pogo", "They can't stop bouncing.", false);
    troll("Levitate", "Floats them into the sky.", false);
    troll("Spin Cycle", "Keeps turning them round.", false);
    troll("Earthquake", "Shakes their view.", false);
    troll("Disco", "Sparkles and a tune.", false);
    troll("Cat Choir", "Meowing, from everywhere.", false);
    troll("Warden Near", "A heartbeat behind them.", false);
    troll("Tractor Beam", "Drags them towards you.", false);
    troll("Too Fast", "Far too much speed.", false);
    return true;
}();
} // namespace

std::vector<Ore> const& ores() {
    static std::vector<Ore> const all{
        {"Diamond",  0x4AEDD9, {"minecraft:diamond_ore", "minecraft:deepslate_diamond_ore"}},
        {"Debris",   0xB5674A, {"minecraft:ancient_debris"}},
        {"Emerald",  0x2BE070, {"minecraft:emerald_ore", "minecraft:deepslate_emerald_ore"}},
        {"Gold",     0xFFD83D, {"minecraft:gold_ore", "minecraft:deepslate_gold_ore", "minecraft:nether_gold_ore"}},
        {"Iron",     0xE0B090, {"minecraft:iron_ore", "minecraft:deepslate_iron_ore"}},
        {"Redstone", 0xFF3B30, {"minecraft:redstone_ore", "minecraft:lit_redstone_ore", "minecraft:deepslate_redstone_ore", "minecraft:lit_deepslate_redstone_ore"}},
        {"Lapis",    0x3F6BFF, {"minecraft:lapis_ore", "minecraft:deepslate_lapis_ore"}},
        {"Coal",     0x8A8A92, {"minecraft:coal_ore", "minecraft:deepslate_coal_ore"}},
        {"Copper",   0xE07B4F, {"minecraft:copper_ore", "minecraft:deepslate_copper_ore"}},
        {"Chests",   0xFFA640, {"minecraft:chest", "minecraft:trapped_chest", "minecraft:barrel", "minecraft:ender_chest", "minecraft:mob_spawner"}},
    };
    return all;
}

std::string saveText() {
    nlohmann::json j = nlohmann::json::object();
    for (auto& m : modules()) {
        nlohmann::json e{{"key", m.key.load()}};
        if (m.remember) e["on"] = m.on();
        for (auto& s : m.settings) e["settings"][s.name] = s.get();
        j[m.name] = e;
    }
    return j.dump(2);
}
void loadText(std::string const& text) {
    auto j = nlohmann::json::parse(text, nullptr, false);
    if (!j.is_object()) return;
    for (auto& m : modules()) {
        auto it = j.find(m.name);
        if (it == j.end() || !it->is_object()) continue;
        auto& e = *it;
        if (auto k = e.find("key"); k != e.end() && k->is_number_integer()) {
            int const v = k->get<int>();
            if (v >= 0 && v < 256) m.key = v;
        }
        if (auto o = e.find("on"); m.remember && o != e.end() && o->is_boolean()) m.set(o->get<bool>());
        auto all = e.find("settings");
        if (all == e.end() || !all->is_object()) continue;
        for (auto& s : m.settings)
            if (auto v = all->find(s.name); v != all->end() && v->is_number()) s.set(v->get<float>());
    }
}

std::string keyName(int vk) {
    if ((vk >= 'A' && vk <= 'Z') || (vk >= '0' && vk <= '9')) return std::string(1, static_cast<char>(vk));
    if (vk >= 0x70 && vk <= 0x87) return "F" + std::to_string(vk - 0x6F);
    if (vk >= 0x60 && vk <= 0x69) return "Num " + std::to_string(vk - 0x60);
    switch (vk) {
    case 0: return "";
    case 0x09: return "Tab";
    case 0x10: case 0xA0: case 0xA1: return "Shift";
    case 0x11: case 0xA2: case 0xA3: return "Ctrl";
    case 0x12: case 0xA4: case 0xA5: return "Alt";
    case 0x14: return "Caps";
    case 0x20: return "Space";
    case 0x21: return "Page Up";
    case 0x22: return "Page Down";
    case 0x23: return "End";
    case 0x24: return "Home";
    case 0x25: return "Left";
    case 0x26: return "Up";
    case 0x27: return "Right";
    case 0x28: return "Down";
    case 0x2D: return "Insert";
    case 0xBA: return ";";
    case 0xBB: return "=";
    case 0xBC: return ",";
    case 0xBD: return "-";
    case 0xBE: return ".";
    case 0xBF: return "/";
    case 0xC0: return "`";
    case 0xDB: return "[";
    case 0xDC: return "\\";
    case 0xDD: return "]";
    case 0xDE: return "'";
    default: return "Key " + std::to_string(vk);
    }
}

} // namespace ns
