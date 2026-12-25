#pragma once
namespace ns::gui {
struct IconRun { unsigned char x, y, length, strength; }; // strength is 1 to 3
struct IconEntry { char const* name; int first, count; };
extern int const       iconSize, iconCount;
extern IconRun const   iconRuns[];
extern IconEntry const icons[];
} // namespace ns::gui
