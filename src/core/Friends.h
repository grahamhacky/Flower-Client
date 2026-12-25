#pragma once
// Who the pranks and the "picked only" switches go to. Filled in by the world's server, picked from in the menu.
#include <mutex>
#include <set>
#include <string>
#include <vector>

namespace ns {

struct FriendList {
    std::vector<std::string> here; // everyone in your world but you
    std::set<std::string>    picked;
    bool                     everyone = true;
    bool                     hosting  = false; // this computer's game runs the world
    bool                     cheats   = true;  // the world's own "Cheats" setting
};

class Friends {
    mutable std::mutex mMutex;
    FriendList         mList;

public:
    FriendList copy() const {
        std::lock_guard l(mMutex);
        return mList;
    }
    bool hosting() const {
        std::lock_guard l(mMutex);
        return mList.hosting;
    }
    bool wants(std::string const& name) const {
        std::lock_guard l(mMutex);
        return mList.everyone || mList.picked.contains(name);
    }
    void pickEveryone() {
        std::lock_guard l(mMutex);
        mList.everyone = !mList.everyone;
        mList.picked.clear();
    }
    void pick(std::string const& name) {
        std::lock_guard l(mMutex);
        if (mList.everyone) {
            mList.everyone = false;
            mList.picked.clear();
        }
        if (!mList.picked.erase(name)) mList.picked.insert(name);
    }
    void update(std::vector<std::string> here, bool cheats) {
        std::lock_guard l(mMutex);
        mList.here    = std::move(here);
        mList.cheats  = cheats;
        mList.hosting = true;
    }
    void leave() {
        std::lock_guard l(mMutex);
        mList.here.clear();
        mList.hosting = false;
    }
};
inline Friends friends;

} // namespace ns
