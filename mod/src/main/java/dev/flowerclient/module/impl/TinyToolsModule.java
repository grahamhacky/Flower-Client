package dev.flowerclient.module.impl;

import dev.flowerclient.module.Category;
import dev.flowerclient.module.Module;

/** Shrinks the first-person held item so it takes up less of the screen. */
public class TinyToolsModule extends Module {
    public TinyToolsModule() { super("Tiny Tools", "Shrinks the item in your hand for a cleaner view", Category.UTILITY, false); }

    /** Scale applied to the held item while enabled. */
    public float scale() { return 0.55f; }
}
