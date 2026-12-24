package dev.nightshade.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * One cheat. Client-side work happens in {@link #tick} and {@link #frame}. Anything that changes the rules
 * (reach, flight, damage) is done by the world's own server in {@link #apply} and taken back in {@link #undo}.
 */
public abstract class Module {
    public enum Category { COMBAT("Combat"), MOVEMENT("Movement"), VISUAL("Visual"), PLAYER("Player"), WORLD("World"), TROLL("Troll"), FRIENDS("Friends"); public final String title; Category(String t) { title = t; } }

    public final String id, name, desc;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    public int key;
    private volatile boolean enabled;
    /** Set and read on the server thread only. */
    boolean applied;

    protected Module(Category c, String name, String desc) { this.category = c; this.name = name; this.desc = desc; this.id = name.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'); }

    protected Setting.Num num(String n, double def, double min, double max, double step, String unit) { var s = new Setting.Num(n, def, min, max, step, unit); settings.add(s); return s; }
    protected Setting.Bool bool(String n, boolean def) { var s = new Setting.Bool(n, def); settings.add(s); return s; }
    protected Setting.Mode mode(String n, String... o) { var s = new Setting.Mode(n, o); settings.add(s); return s; }

    /** Switched on by the player. */
    public final boolean on() { return enabled; }
    /** Switched on, and in a world where cheats are allowed. */
    public final boolean active() { return enabled && Client.allowed(); }
    public final void set(boolean b) { if (enabled == b) return; enabled = b; if (!b) stopped(Minecraft.getInstance()); }
    /** Does one thing when pressed, instead of staying on. */
    public boolean once() { return false; }
    /** Whether it comes back on the next time you play. */
    public boolean remembered() { return true; }
    /** A held module (Zoom) only works while its key is down. */
    public boolean held() { return false; }
    /** Shown after the name in the module list. */
    public String info() { return ""; }

    public void tick(Minecraft mc) {}
    /** Every tick, whether it's on or not. */
    public void sync(Minecraft mc) {}
    public void frame(GuiGraphics g, Minecraft mc, float partial, float dt) {}
    protected void stopped(Minecraft mc) {}
    /** Server thread, every tick while active. Must be safe to repeat. */
    protected void apply(ServerPlayer p) {}
    /** Server thread, once after it stops being active. */
    protected void undo(ServerPlayer p) {}

    /** A module that only changes attributes. The modifiers are temporary, so they're never saved with the world. */
    public static class Attr extends Module {
        private record Change(Holder<Attribute> attribute, AttributeModifier.Operation op, DoubleSupplier amount) {}
        private final List<Change> changes = new ArrayList<>();
        private final Identifier mod;
        public Attr(Category c, String name, String desc) { super(c, name, desc); mod = Identifier.fromNamespaceAndPath("nightshade", id); }
        protected void change(Holder<Attribute> a, AttributeModifier.Operation op, DoubleSupplier amount) { changes.add(new Change(a, op, amount)); }
        @Override protected void apply(ServerPlayer p) {
            for (Change c : changes) {
                AttributeInstance i = p.getAttribute(c.attribute);
                if (i == null) continue;
                AttributeModifier now = i.getModifier(mod);
                double want = c.amount.getAsDouble();
                if (now == null || now.amount() != want) i.addOrUpdateTransientModifier(new AttributeModifier(mod, want, c.op));
            }
        }
        @Override protected void undo(ServerPlayer p) { for (Change c : changes) { AttributeInstance i = p.getAttribute(c.attribute); if (i != null) i.removeModifier(mod); } }
    }
}
