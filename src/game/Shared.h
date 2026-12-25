#pragma once
// What the world's server thread and the game's client thread hand to each other.
#include <functional>
#include <mutex>
#include <string>
#include <vector>

namespace ns {

struct OreMark { int x, y, z, kind; };

struct Shared {
    std::mutex           mutex;
    std::string          you;  // the name of the player on this computer
    std::vector<OreMark> ores; // what X-Ray found, nearest first
};
inline Shared shared;

namespace server { void start(); void stop(); }
namespace client { void start(); void stop(); }
void setSave(std::function<void()> save);

} // namespace ns
