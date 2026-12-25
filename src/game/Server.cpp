// Everything that changes something in the world. It runs on the server inside your own game, which only exists
// while you host a world. On a server you join there is no such thing, so none of this can do anything there.
#include "core/Friends.h"
#include "core/Module.h"
#include "game/Shared.h"

#include <algorithm>
#include <array>
#include <cmath>
#include <functional>
#include <map>
#include <random>
#include <set>
#include <unordered_map>

#include "ll/api/event/EventBus.h"
#include "ll/api/event/entity/ActorHurtEvent.h"
#include "ll/api/event/world/ServerLevelTickEvent.h"
#include "ll/api/memory/Hook.h"
#include "ll/api/service/Bedrock.h"

#include "mc/deps/ecs/gamerefs_entity/EntityContext.h"
#include "mc/deps/shared_types/legacy/actor/ActorDamageCause.h"
#include "mc/network/packet/UpdateBlockPacket.h"
#include "mc/server/ServerLevel.h"
#include "mc/server/ServerPlayer.h"
#include "mc/server/commands/CommandContext.h"
#include "mc/server/commands/CommandPermissionLevel.h"
#include "mc/server/commands/CurrentCmdVersion.h"
#include "mc/server/commands/MinecraftCommands.h"
#include "mc/server/commands/ServerCommandOrigin.h"
#include "mc/deps/core/utility/MCRESULT.h"
#include "mc/world/Minecraft.h"
#include "mc/world/actor/ActorDamageSource.h"
#include "mc/world/actor/ActorHurtResult.h"
#include "mc/world/actor/player/AbilitiesIndex.h"
#include "mc/world/actor/player/Inventory.h"
#include "mc/world/actor/player/Player.h"
#include "mc/world/effect/EffectDuration.h"
#include "mc/world/effect/MobEffectIds.h"
#include "mc/world/effect/MobEffectInstance.h"
#include "mc/world/item/ItemStack.h"
#include "mc/world/level/BlockSource.h"
#include "mc/world/level/Level.h"
#include "mc/world/level/block/Block.h"
#include "mc/world/level/block/BlockChangeContext.h"
#include "mc/world/phys/HitResult.h"

namespace ns {
namespace {

using Cause = SharedTypes::Legacy::ActorDamageCause;

std::mt19937 rng{std::random_device{}()};
int          roll(int n) { return static_cast<int>(rng() % static_cast<unsigned>(n)); }
float        rollf(float lo, float hi) { return std::uniform_real_distribution<float>(lo, hi)(rng); }

struct Now {
    Level&               level;
    Player&              you;
    std::vector<Player*> others;
    unsigned             tick;
};

// ---------------------------------------------------------------- commands

std::string inQuotes(std::string const& name) {
    std::string s = "\"";
    for (char c : name)
        if (c != '"' && c != '\\' && c != '\n') s += c;
    return s + '"';
}
void command(Now const& n, std::string const& text) {
    auto mc = ll::service::getMinecraft(false);
    if (!mc || !mc->mCommands) return;
    CommandContext context(
        text,
        std::make_unique<ServerCommandOrigin>("Nightshade", static_cast<ServerLevel&>(n.level), CommandPermissionLevel::Owner, n.you.getDimensionId()),
        static_cast<int>(CurrentCmdVersion::Latest)
    );
    mc->mCommands->executeCommand(context, true);
}
/// Runs a command as a player and where they are.
void as(Now const& n, Player& p, std::string const& text) { command(n, "execute as " + inQuotes(p.getRealName()) + " at @s run " + text); }
/// A sound only they hear, from just behind them.
void behind(Now const& n, Player& p, std::string const& sound, float volume = 1, float pitch = 1) {
    as(n, p, "playsound " + sound + " @s ^ ^ ^-2.5 " + std::to_string(volume) + " " + std::to_string(pitch));
}

// ---------------------------------------------------------------- effects

struct Dose { MobEffectIds id; int level; unsigned until; };
/// Effects this mod gave, so it only ever takes its own away again.
std::map<std::pair<std::string, int>, Dose> doses;

void give(Player& p, MobEffectIds id, int level, int ticks) {
    EffectDuration length{};
    length.mValue = ticks;
    MobEffectInstance e(static_cast<uint>(id), length);
    e.mAmplifier     = level;
    e.mEffectVisible = false;
    p.addEffect(e);
}
/// Keeps an effect going while `on`, and removes it when it's switched off.
void keep(Now const& n, Player& p, MobEffectIds id, int level, bool on, std::string const& why) {
    std::pair<std::string, int> const key{p.getRealName() + '\n' + why, static_cast<int>(id)};
    auto                              it = doses.find(key);
    if (!on) {
        if (it == doses.end()) return;
        p.removeEffect(static_cast<int>(id));
        doses.erase(it);
        return;
    }
    if (it != doses.end() && it->second.level == level && n.tick < it->second.until) return;
    if (it != doses.end() && it->second.level != level) p.removeEffect(static_cast<int>(id));
    give(p, id, level, 600); // topped up long before it ends: Night Vision flickers near its end
    doses[key] = {id, level, n.tick + 200};
}

// ---------------------------------------------------------------- blocks only they see

struct Spot {
    int  x, y, z;
    auto operator<=>(Spot const&) const = default;
};
using Look = std::map<Spot, Block const*>;

void show(Player& p, Spot s, Block const& b) {
    UpdateBlockPacket packet;
    packet.mPos         = BlockPos{s.x, s.y, s.z};
    packet.mLayer       = 0;
    packet.mUpdateFlags = 3;
    packet.mRuntimeId   = b.mNetworkId;
    packet.sendTo(p);
}
Spot spotOf(Player& p) {
    auto const b = p.getFeetBlockPos();
    return {b.x, b.y, b.z};
}
Block const* named(char const* name) {
    auto b = Block::tryGetFromRegistry(HashedString(name));
    return b ? &*b : nullptr;
}

// ---------------------------------------------------------------- pranks

void toss(Player& p, int ticks) { give(p, MobEffectIds::Levitation, 30, ticks); }
void soft(Player& p) { give(p, MobEffectIds::SlowFalling, 0, 240); }
void move(Player& p, Player& to) { p.teleport(to.getFeetPos(), to.getDimensionId(), to.getRotation()); }
void turn(Now const& n, Player& p, float yaw, float pitch) { as(n, p, "tp @s ~ ~ ~ ~" + std::to_string(yaw) + " ~" + std::to_string(pitch)); }

constexpr char const* propName = "Nightshade";
unsigned              propsUntil = 0;
void                  props(Now const& n, unsigned ticks) { propsUntil = std::max(propsUntil, n.tick + ticks); }
void                  removeProps(Level& level) {
    propsUntil = 0;
    for (Actor* a : level.getRuntimeActorList())
        if (a && !a->isPlayer() && a->getNameTag() == propName) a->despawn();
}

struct Prank {
    std::function<void(Now const&, Player&)> act; // once, or every tick while it's on
    std::function<void(Now const&, Player&)> end;
    std::set<std::string>                    touched;
};

/// Tells one player that some blocks look different. The world never changes, and the truth is sent when it stops.
Prank illusion(std::function<void(Player&, Spot start, BlockSource&, Look&)> look) {
    struct Memory {
        std::map<std::string, Look> sent;
        std::map<std::string, Spot> start;
    };
    auto memory = std::make_shared<Memory>();
    return {
        [memory, look = std::move(look)](Now const& n, Player& p) {
            auto const name        = p.getRealName();
            bool const first       = !memory->sent.contains(name);
            auto const [start, ok] = memory->start.try_emplace(name, spotOf(p));
            if (!first && n.tick % 10 != 0) return;
            BlockSource& region = p.getDimensionBlockSource();
            Look         now;
            look(p, start->second, region, now);
            auto& old = memory->sent[name];
            for (auto& [s, b] : old)
                if (!now.contains(s)) show(p, s, region.getBlock(BlockPos{s.x, s.y, s.z}));
            for (auto& [s, b] : now) show(p, s, *b); // every time: the game puts the real block back when they click it
            old = std::move(now);
        },
        [memory](Now const&, Player& p) {
            auto const name = p.getRealName();
            memory->start.erase(name);
            auto it = memory->sent.find(name);
            if (it == memory->sent.end()) return;
            for (auto& [s, b] : it->second) show(p, s, p.getDimensionBlockSource().getBlock(BlockPos{s.x, s.y, s.z}));
            memory->sent.erase(it);
        },
        {}
    };
}
Prank effects(std::string name, std::vector<std::pair<MobEffectIds, int>> which, bool landSoftly = false) {
    return {
        [name, which](Now const& n, Player& p) { for (auto& [id, level] : which) keep(n, p, id, level, true, name); },
        [name, which, landSoftly](Now const& n, Player& p) {
            for (auto& [id, level] : which) keep(n, p, id, level, false, name);
            if (landSoftly) soft(p);
        },
        {}
    };
}
Prank just(std::function<void(Now const&, Player&)> act, std::function<void(Now const&, Player&)> end = {}) { return {std::move(act), std::move(end), {}}; }

std::map<std::string, Prank>& pranks() {
    static std::map<std::string, Prank> all{
        {"Launch", just([](Now const&, Player& p) { toss(p, 14); soft(p); })},
        {"Fake Lightning", just([](Now const& n, Player& p) {
            as(n, p, "camera @s fade time 0 0.05 0.6 color 255 255 255");
            behind(n, p, "ambient.weather.thunder");
            behind(n, p, "random.explode", .6f);
        })},
        {"Creeper Hiss", just([](Now const& n, Player& p) { behind(n, p, "random.fuse"); })},
        {"Jump Scare", just([](Now const& n, Player& p) {
            as(n, p, "titleraw @s times 0 25 10");
            as(n, p, R"(titleraw @s title {"rawtext":[{"text":"§4§l☠"}]})");
            behind(n, p, "mob.elderguardian.curse");
            behind(n, p, "mob.ghast.scream");
        })},
        {"Turn Around", just([](Now const& n, Player& p) { turn(n, p, 180, 0); })},
        {"Butterfingers", just([](Now const&, Player& p) { p.getInventory().dropSlot(p.getSelectedItemSlot(), false, true, false); p.refreshInventory(); })},
        {"Bring", just([](Now const& n, Player& p) { move(p, n.you); })},
        {"Go To", just([](Now const& n, Player& p) { move(n.you, p); })},
        {"Swap Places", just([](Now const& n, Player& p) {
            Vec3 const at = n.you.getFeetPos(); Vec2 const look = n.you.getRotation(); auto const dim = n.you.getDimensionId();
            move(n.you, p); p.teleport(at, dim, look);
        })},
        {"Chicken Rain", just([](Now const& n, Player& p) {
            for (int i = 0; i < 20; ++i) as(n, p, std::string("summon chicken ") + propName + " ~" + std::to_string(rollf(-4, 4)) + " ~" + std::to_string(rollf(6, 12)) + " ~" + std::to_string(rollf(-4, 4)));
            props(n, 200);
        })},
        {"Pig Ride", just([](Now const& n, Player& p) { as(n, p, std::string("ride @s summon_ride pig no_ride_change none ") + propName); props(n, 200); })},
        {"Fake Death", just([](Now const& n, Player& p) {
            as(n, p, "titleraw @s times 5 60 15");
            as(n, p, R"(titleraw @s subtitle {"rawtext":[{"text":"Score: -1"}]})");
            as(n, p, R"(titleraw @s title {"rawtext":[{"text":"§cYou Died!"}]})");
            behind(n, p, "game.player.die");
        })},
        {"Fake Ban", just([](Now const&, Player& p) { p.disconnect("You are banned from this world.\nReason: too good looking\n\nJust kidding. Come back in!"); })},
        {"Shuffle", just([](Now const&, Player& p) {
            std::vector<ItemStack> bar;
            auto&                  bag = p.getInventory();
            for (int i = 0; i < 9; ++i) bar.push_back(bag.getItem(i).clone());
            std::array<int, 9> order{0, 1, 2, 3, 4, 5, 6, 7, 8};
            std::shuffle(order.begin(), order.end(), rng);
            for (int i = 0; i < 9; ++i) bag.setItem(i, bar[static_cast<std::size_t>(order[static_cast<std::size_t>(i)])]);
            p.refreshInventory();
        })},
        {"Freeze", just(
            [](Now const& n, Player& p) { if (n.tick % 40 == 0) command(n, "inputpermission set " + inQuotes(p.getRealName()) + " movement disabled"); },
            [](Now const& n, Player& p) { command(n, "inputpermission set " + inQuotes(p.getRealName()) + " movement enabled"); }
        )},
        {"Moon Gravity", effects("Moon Gravity", {{MobEffectIds::Jump, 2}, {MobEffectIds::SlowFalling, 0}})},
        {"Drunk", effects("Drunk", {{MobEffectIds::Confusion, 0}})},
        {"Lights Out", effects("Lights Out", {{MobEffectIds::Darkness, 0}})},
        {"Too Fast", effects("Too Fast", {{MobEffectIds::MovementSpeed, 19}})},
        {"Levitate", effects("Levitate", {{MobEffectIds::Levitation, 1}}, true)},
        {"Footsteps", just([](Now const& n, Player& p) { if (roll(n.tick / 60 % 3 == 0 ? 7 : 400) == 0) behind(n, p, "step.stone", .8f, .9f); })},
        {"Cage", illusion([](Player&, Spot c, BlockSource& region, Look& out) {
            auto const ice = named("minecraft:packed_ice");
            for (int x = -1; ice && x <= 1; ++x) for (int z = -1; z <= 1; ++z) for (int y = 0; y <= 2; ++y)
                if ((x || z || y == 2) && region.getBlock(BlockPos{c.x + x, c.y + y, c.z + z}).isAir()) out[{c.x + x, c.y + y, c.z + z}] = ice;
        })},
        {"Fake Diamonds", illusion([](Player& p, Spot, BlockSource& region, Look& out) {
            static std::set<std::string> const stone{"minecraft:stone", "minecraft:deepslate", "minecraft:granite", "minecraft:diorite", "minecraft:andesite", "minecraft:tuff"};
            auto const high = named("minecraft:diamond_ore"), deep = named("minecraft:deepslate_diamond_ore"); auto const c = spotOf(p);
            for (int x = c.x - 6; high && deep && x <= c.x + 6; ++x) for (int y = c.y - 5; y <= c.y + 5; ++y) for (int z = c.z - 6; z <= c.z + 6; ++z)
                if ((static_cast<unsigned>(x) * 31u + static_cast<unsigned>(y) * 17u + static_cast<unsigned>(z) * 13u) % 5 < 2 && stone.contains(region.getBlock(BlockPos{x, y, z}).getTypeName()))
                    out[{x, y, z}] = y < 0 ? deep : high;
        })},
        {"Floor Is Lava", illusion([](Player& p, Spot, BlockSource& region, Look& out) {
            auto const magma = named("minecraft:magma"); auto const c = spotOf(p);
            for (int x = c.x - 4; magma && x <= c.x + 4; ++x) for (int z = c.z - 4; z <= c.z + 4; ++z) for (int y = c.y - 3; y <= c.y; ++y)
                if (!region.getBlock(BlockPos{x, y, z}).isAir() && region.getBlock(BlockPos{x, y + 1, z}).isAir()) out[{x, y, z}] = magma;
        })},
        {"Pogo", just([](Now const& n, Player& p) { if (n.tick % 4 == 0 && p.isOnGround()) toss(p, 5); }, [](Now const&, Player& p) { soft(p); })},
        {"Spin Cycle", just([](Now const& n, Player& p) { if (n.tick % 2 == 0) turn(n, p, 22, 0); })},
        {"Earthquake", just([](Now const& n, Player& p) {
            if (n.tick % 20 == 0) as(n, p, "camerashake add @s 0.6 1.2 positional");
            if (n.tick % 40 == 0) behind(n, p, "ambient.weather.thunder", .4f, .5f);
        }, [](Now const& n, Player& p) { as(n, p, "camerashake stop @s"); })},
        {"Disco", just([](Now const& n, Player& p) {
            static constexpr float tune[]{0, .25f, .5f, .75f, .5f, .25f, 1, .5f};
            if (n.tick % 10 == 0) as(n, p, "particle minecraft:totem_particle ~ ~1 ~");
            if (n.tick % 5 == 0) behind(n, p, "note.harp", .6f, .6f + tune[n.tick / 5 % 8]);
        })},
        {"Cat Choir", just([](Now const& n, Player& p) { if (roll(14) == 0) behind(n, p, "mob.cat.meow", 1, rollf(.5f, 1.8f)); })},
        {"Warden Near", just([](Now const& n, Player& p) {
            if (n.tick % 22 == 0) behind(n, p, "mob.warden.heartbeat", 2);
            if (roll(500) == 0) behind(n, p, "mob.warden.roar", 1.5f);
        })},
        {"Tractor Beam", just([](Now const& n, Player& p) {
            if (n.tick % 2 != 0 || p.getDimensionId() != n.you.getDimensionId() || p.distanceTo(n.you.getPosition()) < 3) return;
            command(n, "execute as " + inQuotes(p.getRealName()) + " at @s facing entity " + inQuotes(n.you.getRealName()) + " feet run tp @s ^ ^ ^0.7");
        }, [](Now const&, Player& p) { soft(p); })},
    };
    return all;
}

void runPranks(Now const& n) {
    for (auto& [name, prank] : pranks()) {
        Module* const m = find(name);
        if (!m) continue;
        bool const            on = m->on();
        std::set<std::string> now;
        for (Player* p : n.others) {
            auto const who = p->getRealName();
            if (on && friends.wants(who)) {
                prank.act(n, *p);
                if (!m->once) now.insert(who);
            } else if (prank.touched.contains(who) && prank.end) prank.end(n, *p);
        }
        prank.touched = std::move(now);
        if (on && m->once) m->set(false);
    }
    if (propsUntil && n.tick > propsUntil) removeProps(n.level);
}

// ---------------------------------------------------------------- your own modules

unsigned nextHit = 0, nextTrigger = 0;
void     hit(Player& you, Player& target) {
    you.swing(ActorSwingSource::Attack, HandSlot::Mainhand);
    you.attack(target, Cause::EntityAttack);
}
unsigned gap(Setting const& perSecond) { return static_cast<unsigned>(std::max(1.f, std::round(20 / std::max(1.f, perSecond.get())))); }

void fight(Now const& n) {
    if (killAura.on() && n.tick >= nextHit) {
        Player* best = nullptr;
        float   closest = killAura[0].get();
        for (Player* p : n.others) {
            if (!p->isAlive() || p->isInvisible() || p->getDimensionId() != n.you.getDimensionId()) continue;
            if (killAura[3].on() && !friends.wants(p->getRealName())) continue;
            float const d = n.you.distanceTo(p->getPosition());
            if (d > closest || (killAura[2].on() && !n.you.canSee(p->getHeadPos(), ShapeType::Collision))) continue;
            closest = d;
            best = p;
        }
        if (best) {
            hit(n.you, *best);
            nextHit = n.tick + gap(killAura[1]);
        }
    }
    if (triggerBot.on() && n.tick >= nextTrigger) {
        auto const   seen   = n.you.traceRay(triggerBot[0].get(), true, true);
        Actor* const target = seen.mType == HitResultType::Entity ? seen.getEntity() : nullptr;
        for (Player* p : n.others)
            if (p == target && p->isAlive() && (!triggerBot[2].on() || friends.wants(p->getRealName()))) {
                hit(n.you, *p);
                nextTrigger = n.tick + gap(triggerBot[1]);
            }
    }
}

bool flying = false;
void moveAndLive(Now const& n) {
    auto& you = n.you;
    keep(n, you, MobEffectIds::MovementSpeed, speed[0].whole() - 1, speed.on(), "speed");
    keep(n, you, MobEffectIds::Jump, highJump[0].whole() - 1, highJump.on(), "jump");
    keep(n, you, MobEffectIds::SlowFalling, 0, lowGravity.on(), "gravity");
    keep(n, you, MobEffectIds::NightVision, 0, fullbright.on(), "light");
    keep(n, you, MobEffectIds::DigSpeed, fastBreak[0].whole() - 1, fastBreak.on(), "dig");
    keep(n, you, MobEffectIds::Regeneration, autoHeal[0].whole() - 1, autoHeal.on(), "heal");
    if (noHunger.on() && n.tick % 40 == 0) give(you, MobEffectIds::Saturation, 0, 2);
    if (fly.on() != flying) {
        flying = fly.on();
        if (!you.isCreative() && !you.isSpectator()) {
            you.setAbility(AbilitiesIndex::MayFly, flying);
            if (!flying) {
                you.setAbility(AbilitiesIndex::Flying, false);
                soft(you);
            }
        }
    }
    if (autoTotem.on() && n.tick % 4 == 0 && you.getOffhandSlot().isNull()) {
        auto& bag = you.getInventory();
        for (int i = 0; i < bag.getContainerSize(); ++i) {
            if (bag.getItem(i).getTypeName() != "minecraft:totem_of_undying") continue;
            ItemStack totem = bag.getItem(i).clone();
            totem.set(1);
            bag.removeItem(i, 1);
            you.setOffhandSlot(totem);
            you.refreshInventory();
            break;
        }
    }
}

Vec3 lastFeet{0, 0, 0};
void world(Now const& n) {
    auto&      you  = n.you;
    Vec3 const feet = you.getFeetPos();
    if (scaffold.on() && !(scaffold[1].on() && you.isSneaking())) {
        ItemStack const& held  = you.getSelectedItem();
        Block const*     block = held.isNull() ? nullptr : held.getBlockForRendering();
        float const      dx = feet.x - lastFeet.x, dz = feet.z - lastFeet.z;
        if (block && !block->isAir() && dx * dx + dz * dz < 9) {
            auto& region = you.getDimensionBlockSource();
            for (int ahead = 0; ahead <= 4; ++ahead) { // a little in front too, since your screen runs ahead of the server
                float const    t = static_cast<float>(ahead);
                BlockPos const at{static_cast<int>(std::floor(feet.x + dx * t)), static_cast<int>(std::floor(feet.y - .5f)), static_cast<int>(std::floor(feet.z + dz * t))};
                if (!region.getBlock(at).isAir()) continue;
                if (you.getSelectedItem().isNull()) break;
                region.setBlock(at, *block, 3, nullptr, BlockChangeContext{});
                if (scaffold[0].on() && !you.isCreative()) {
                    you.getInventory().removeItem(you.getSelectedItemSlot(), 1);
                    you.refreshInventory();
                }
            }
        }
    }
    lastFeet = feet;
    if (alwaysDay.on() && n.tick % 40 == 0) {
        int const time = n.level.getTime(), hour = ((time % 24000) + 24000) % 24000;
        if (hour < 1000 || hour > 11000) n.level.setTime(time - hour + (hour > 11000 ? 24000 : 0) + 6000);
    }
    if (clearSkies.on() && n.tick % 200 == 0) command(n, "weather clear");
}

// ---------------------------------------------------------------- X-Ray

std::unordered_map<Block const*, int> kindOf; // -1 for blocks that don't matter
std::vector<OreMark>                  found;
int                                   layer = 0;
Spot                                  scanFrom{};
void                                  scan(Now const& n) {
    if (!xray.on()) {
        if (layer || !found.empty()) {
            std::lock_guard l(shared.mutex);
            shared.ores.clear();
            found.clear();
            layer = 0;
        }
        return;
    }
    int const r = xray[0].whole();
    if (layer == 0) {
        scanFrom = spotOf(n.you);
        found.clear();
    }
    auto& region = n.you.getDimensionBlockSource();
    // Two flat layers a tick, so even the longest range costs little.
    for (int k = 0; k < 2 && layer <= 2 * r; ++k, ++layer) {
        int const y = scanFrom.y - r + layer;
        for (int x = scanFrom.x - r; x <= scanFrom.x + r; ++x)
            for (int z = scanFrom.z - r; z <= scanFrom.z + r; ++z) {
                Block const& b          = region.getBlock(BlockPos{x, y, z});
                auto [it, unknown]      = kindOf.try_emplace(&b, -1);
                if (unknown) {
                    auto const& name = b.getTypeName();
                    for (std::size_t i = 0; i < ores().size(); ++i)
                        for (auto* want : ores()[i].blocks)
                            if (name == want) it->second = static_cast<int>(i);
                }
                if (it->second >= 0 && xray[static_cast<std::size_t>(it->second) + 1].on()) found.push_back({x, y, z, it->second});
            }
    }
    if (layer <= 2 * r) return;
    layer = 0;
    auto const howFar = [](OreMark const& o) {
        long const x = o.x - scanFrom.x, y = o.y - scanFrom.y, z = o.z - scanFrom.z;
        return x * x + y * y + z * z;
    };
    std::sort(found.begin(), found.end(), [&](auto& a, auto& b) { return howFar(a) < howFar(b); });
    if (found.size() > 220) found.resize(220);
    std::lock_guard l(shared.mutex);
    shared.ores = found;
}

// ---------------------------------------------------------------- every tick

unsigned              ticks = 0;
std::set<std::string> met;

void forget() {
    // A new world: nothing from the last one may carry over.
    doses.clear();
    met.clear();
    kindOf.clear();
    found.clear();
    layer      = 0;
    propsUntil = 0;
    flying     = false;
    ticks      = 0;
    nextHit = nextTrigger = 0;
    for (auto& [name, p] : pranks()) p.touched.clear();
    for (auto& m : modules())
        if (m.cat == Cat::Troll) m.set(false);
    std::lock_guard l(shared.mutex);
    shared.ores.clear();
}

Level* current = nullptr;
void   tick(Level& level) {
    if (&level != current) {
        current = &level;
        forget();
    }
    std::string you;
    {
        std::lock_guard l(shared.mutex);
        you = shared.you;
    }
    Player*                  host = nullptr;
    std::vector<Player*>     others;
    std::vector<std::string> names;
    level.forEachPlayer([&](Player& p) {
        if (!you.empty() && p.getRealName() == you) host = &p;
        else others.push_back(&p);
        return true;
    });
    if (!host) return;
    for (Player* p : others) names.push_back(p->getRealName());
    std::sort(names.begin(), names.end());
    friends.update(names, level.hasCommandsEnabled());

    Now const n{level, *host, std::move(others), ++ticks};
    // Freeze is saved with a player, so someone who left while frozen is let go when they come back.
    if (n.level.hasCommandsEnabled())
        for (auto& name : names)
            if (met.insert(name).second) command(n, "inputpermission set " + inQuotes(name) + " movement enabled");
    std::erase_if(met, [&](auto& name) { return !std::binary_search(names.begin(), names.end(), name); });
    if (host->isAlive()) {
        moveAndLive(n);
        fight(n);
        world(n);
        scan(n);
    } else {
        std::erase_if(doses, [&](auto& d) { return d.first.first.starts_with(you + '\n'); }); // dying clears effects
        flying = false;
    }
    runPranks(n);
}

bool isYou(Actor& a) {
    if (!a.isPlayer() || a.getLevel().isClientSide()) return false;
    std::lock_guard l(shared.mutex);
    return !shared.you.empty() && static_cast<Player&>(a).getRealName() == shared.you;
}

LL_TYPE_INSTANCE_HOOK(
    KnockbackHook,
    ll::memory::HookPriority::Normal,
    ServerPlayer,
    &ServerPlayer::$knockback,
    void,
    ::Actor*                     source,
    float                        damage,
    float                        xd,
    float                        zd,
    ::KnockbackParameters const& parameters
) {
    if (velocity.on() && isYou(*thisFor<Actor>())) return;
    origin(source, damage, xd, zd, parameters);
}

ll::event::ListenerPtr onTick, onHurt;

} // namespace

void server::start() {
    auto& bus = ll::event::EventBus::getInstance();
    onTick    = bus.emplaceListener<ll::event::ServerLevelTickEvent>([](auto& e) { tick(e.level()); });
    onHurt    = bus.emplaceListener<ll::event::ActorHurtEvent>([](auto& e) {
        if (!godMode.on() && !noFall.on()) return;
        if (!isYou(e.self())) return;
        if (godMode.on() || e.source().mCause == Cause::Fall) e.cancel();
    });
    KnockbackHook::hook();
}
void server::stop() {
    auto& bus = ll::event::EventBus::getInstance();
    bus.removeListener(onTick);
    bus.removeListener(onHurt);
    KnockbackHook::unhook();
}

} // namespace ns
