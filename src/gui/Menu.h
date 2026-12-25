#pragma once
#include "core/Module.h"
#include "gui/Canvas.h"

#include <functional>
#include <string>
#include <unordered_map>
#include <vector>

namespace ns::gui {

inline constexpr Color accent{0xFF1F8F}, accent2{0xFF55AA}, lit{0x2B0619}, window{0x070508}, tile{0x120D13}, sheetColor{0x0D090D}, track{0x2E2530},
    white{0xFAF4F8}, soft{0xA898A4}, hair{0x2B252C}, field{0x1B161C};

/// The click menu. Every module is a tile that lights up while it's on.
class Menu {
public:
    std::function<void()> save  = [] {};
    std::function<void()> click = [] {};
    float                 offsetX = 0, offsetY = 0; // where the window was dragged to

    bool isOpen() const { return mOpen; }
    void open();
    void close();

    void draw(Canvas& g, double seconds);

    void mouseMove(float dx, float dy); // in canvas units
    void mouseTo(float x, float y);
    void mouseDown(int button); // 0 left, 1 right, 2 middle
    void mouseUp();
    void wheel(int notches);
    /// True if the menu used the key. The letters of a search are taken from here too.
    bool key(int vk);
    bool typing() const { return !mSearch.empty() || mBinding; }

    float mouseX() const { return mX; }
    float mouseY() const { return mY; }

    // for tests
    void    show(Cat c) { mTab = static_cast<int>(c); mSearch.clear(); mScroll = 0; }
    void    showSheet(Module& m) { mSheet = &m; mSheetOpen = true; }
    float   sheetEnd = 0;

private:
    struct Hit { float x, y, w, h; std::function<void(int, float, float)> act; };

    bool        mOpen = false, mSheetOpen = false, mMoving = false, mReachable = true;
    int         mTab = 0; // a Cat, or catCount for "Active"
    float       mX = 320, mY = 180, mWidth = 640, mHeight = 360, mGrabX = 0, mGrabY = 0;
    float       mScroll = 0, mMaxScroll = 0, mStep = 0, mSlideX = 0, mSlideW = 1;
    double      mNow = 0, mOpenedAt = -1, mTilesAt = 0;
    int         mTilesOf = -1;
    std::string mSearch, mPressed;
    Module *    mSheet = nullptr, *mBinding = nullptr;
    Setting*    mSliding = nullptr;
    std::vector<Hit>                       mHits;
    std::unordered_map<std::string, float> mAnim;

    float glide(std::string const& key, float want, float speed);
    bool  over(float x, float y, float w, float h) const;
    void  hit(float x, float y, float w, float h, std::function<void(int, float, float)> act);
    float breath() const;
    float left() const;
    float top() const;
    void  slide(float x);
    void  flip(Module& m);
    void  closeSheet();
    std::vector<Module*> shown() const;

    void  rail(Canvas& g, float x, float y, float k);
    void  tiles(Canvas& g, float x, float y, float k);
    float who(Canvas& g, float x, float y);
    float chip(Canvas& g, std::string const& s, float x, float y, bool on, std::function<void()> act);
    void  sheet(Canvas& g, float x, float y, float k);
    void  button(Canvas& g, std::string const& key, std::string const& s, float x, float y, float w, float h, float on, std::function<void()> act);
    void  toggle(Canvas& g, float x, float y, float k);
};

} // namespace ns::gui
