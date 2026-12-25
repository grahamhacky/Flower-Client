// Where LeviLamina starts and stops the mod.
#include "core/Module.h"
#include "game/Shared.h"

#include <exception>
#include <filesystem>
#include <fstream>
#include <iterator>

#include "ll/api/mod/NativeMod.h"
#include "ll/api/mod/RegisterHelper.h"

namespace ns {

class Mod {
    ll::mod::NativeMod& mSelf{*ll::mod::NativeMod::current()};

    std::filesystem::path file() const { return mSelf.getConfigDir() / "settings.json"; }
    void                  read() const {
        std::ifstream in(file(), std::ios::binary);
        if (in) loadText({std::istreambuf_iterator<char>(in), {}});
    }
    void write() const {
        std::error_code ignored;
        std::filesystem::create_directories(mSelf.getConfigDir(), ignored);
        auto part  = file();
        part      += ".part"; // whole or not at all, even if the game closes halfway
        {
            std::ofstream out(part, std::ios::binary | std::ios::trunc);
            out << saveText();
            if (!out) return;
        }
        std::filesystem::rename(part, file(), ignored);
    }

public:
    static Mod& getInstance() {
        static Mod mod;
        return mod;
    }
    ll::mod::NativeMod& getSelf() const { return mSelf; }

    bool load() { return true; }
    bool enable() {
        try {
            read();
            setSave([this] { write(); });
            server::start();
            client::start();
        } catch (std::exception const& e) {
            mSelf.getLogger().error("Nightshade could not start: {}", e.what());
            return false;
        }
        mSelf.getLogger().info("Nightshade is ready. Open one of your own worlds and press Right Ctrl or Insert.");
        return true;
    }
    bool disable() {
        client::stop();
        server::stop();
        write();
        return true;
    }
};

} // namespace ns

LL_REGISTER_MOD(ns::Mod, ns::Mod::getInstance());
