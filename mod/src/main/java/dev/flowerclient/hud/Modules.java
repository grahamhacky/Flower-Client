package dev.flowerclient.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.flowerclient.ui.Ench;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** Every Flower module, their saved state (config/flowerclient/modules.json) and HUD drawing. */
public final class Modules {
    private Modules() {}

    public static final List<Module> ALL = new ArrayList<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // ================================================================ text modules

    /** A one-line HUD readout: "Label value". */
    static class TextModule extends Module {
        private final String label;
        private final Function<Minecraft, String> value;
        TextModule(String id, String name, String desc, Category cat, Supplier<Item> icon, boolean on, String label, Function<Minecraft, String> value) {
            super(id, name, desc, cat, icon, on);
            this.label = label; this.value = value;
        }
        @Override public boolean isHud() { return true; }
        String text(Minecraft mc) { try { return value.apply(mc); } catch (RuntimeException e) { return "?"; } }
        @Override public int width(Minecraft mc) { return 8 + (label.isEmpty() ? 0 : mc.font.width(label) + 4) + mc.font.width(text(mc)); }
        @Override public int height(Minecraft mc) { return 15; }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            int x = 4;
            if (!label.isEmpty()) { g.drawString(mc.font, label, x, 4, LABEL, true); x += mc.font.width(label) + 4; }
            g.drawString(mc.font, text(mc), x, 4, VALUE, true);
        }
    }

    // ================================================================ special HUD modules

    static class Cps extends Module {
        private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
        private boolean wasL, wasR;
        Cps() { super("cps", "CPS", "Clicks per second for both mouse buttons.", Category.PVP, () -> Items.STONE_BUTTON, true); }
        @Override public boolean isHud() { return true; }
        void sample(Minecraft mc) {
            long now = System.currentTimeMillis();
            boolean l = mc.options.keyAttack.isDown(), r = mc.options.keyUse.isDown();
            if (l && !wasL) left.add(now);
            if (r && !wasR) right.add(now);
            wasL = l; wasR = r;
            while (!left.isEmpty() && now - left.peekFirst() > 1000) left.pollFirst();
            while (!right.isEmpty() && now - right.peekFirst() > 1000) right.pollFirst();
        }
        String text() { return left.size() + " | " + right.size(); }
        @Override public int width(Minecraft mc) { return 12 + mc.font.width("CPS") + mc.font.width(text()); }
        @Override public int height(Minecraft mc) { return 15; }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            g.drawString(mc.font, "CPS", 4, 4, LABEL, true);
            g.drawString(mc.font, text(), 8 + mc.font.width("CPS"), 4, VALUE, true);
        }
    }

    static class Keystrokes extends Module {
        Keystrokes() { super("keystrokes", "Keystrokes", "Shows WASD, jump and mouse buttons as you press them.", Category.PVP, () -> Items.OAK_PRESSURE_PLATE, true); }
        @Override public boolean isHud() { return true; }
        @Override public int width(Minecraft mc) { return 3 * 20 + 2 * 2 + 4; }
        @Override public int height(Minecraft mc) { return 2 + 20 + 2 + 20 + 2 + 14 + 2 + 10 + 2; }
        @Override public float[] defaultPos(int sw, int sh, Minecraft mc) { return new float[]{4, sh - height(mc) - 4}; }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            var o = mc.options;
            int k = 20, gap = 2, x0 = 2, y0 = 2;
            key(g, mc.font, x0 + k + gap, y0, k, k, "W", o.keyUp);
            key(g, mc.font, x0, y0 + k + gap, k, k, "A", o.keyLeft);
            key(g, mc.font, x0 + k + gap, y0 + k + gap, k, k, "S", o.keyDown);
            key(g, mc.font, x0 + 2 * (k + gap), y0 + k + gap, k, k, "D", o.keyRight);
            int mw = (3 * k + 2 * gap - gap) / 2;
            int my = y0 + 2 * (k + gap);
            key(g, mc.font, x0, my, mw, 14, "LMB", o.keyAttack);
            key(g, mc.font, x0 + mw + gap, my, 3 * k + 2 * gap - mw - gap, 14, "RMB", o.keyUse);
            key(g, mc.font, x0, my + 16, 3 * k + 2 * gap, 10, "", o.keyJump);
            g.fill(x0 + 18, my + 20, x0 + 3 * k + 2 * gap - 18, my + 21, o.keyJump.isDown() ? 0xFF000000 : 0xFFFFFFFF);
        }
        private static void key(GuiGraphics g, Font f, int x, int y, int w, int h, String s, KeyMapping km) {
            boolean down = km.isDown();
            g.fill(x, y, x + w, y + h, down ? 0xE0FFFFFF : 0xB80C0714);
            g.fill(x, y, x + w, y + 1, down ? 0xFFFFFFFF : 0x907A3CFF);
            if (down) g.fill(x, y + h - 1, x + w, y + h, Ench.AMETHYST);
            if (!s.isEmpty()) g.drawString(f, s, x + w / 2 - f.width(s) / 2, y + h / 2 - 4, down ? 0xFF000000 : 0xFFFFFFFF, !down);
        }
        @Override public void renderAt(GuiGraphics g, Minecraft mc, long now) {
            boolean bg = background;
            background = false; // keystrokes have their own boxes
            super.renderAt(g, mc, now);
            background = bg;
        }
    }

    static class Armor extends Module {
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
        Armor() { super("armor", "Armor Status", "Your armor and held item with durability left.", Category.PVP, () -> Items.DIAMOND_CHESTPLATE, true); }
        @Override public boolean isHud() { return true; }
        @Override public int width(Minecraft mc) { return 22 + mc.font.width("0000"); }
        @Override public int height(Minecraft mc) { return 4 + 18 * SLOTS.length; }
        @Override public float[] defaultPos(int sw, int sh, Minecraft mc) { return new float[]{sw - width(mc) - 4, sh / 2f - height(mc) / 2f}; }
        @Override public void renderAt(GuiGraphics g, Minecraft mc, long now) {
            boolean any = false;
            for (EquipmentSlot s : SLOTS) if (!mc.player.getItemBySlot(s).isEmpty()) { any = true; break; }
            if (any || mc.screen instanceof dev.flowerclient.screen.HudEditorScreen) super.renderAt(g, mc, now);
        }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            int y = 2;
            for (EquipmentSlot s : SLOTS) {
                ItemStack st = mc.player.getItemBySlot(s);
                if (!st.isEmpty()) {
                    g.renderItem(st, 2, y);
                    if (st.isDamageableItem()) {
                        int left = st.getMaxDamage() - st.getDamageValue();
                        float f = left / (float) st.getMaxDamage();
                        int c = f > 0.5f ? 0xFF7CFF6B : f > 0.2f ? Ench.GOLD : Ench.RED;
                        g.drawString(mc.font, String.valueOf(left), 20, y + 4, c, true);
                    } else if (st.getCount() > 1) {
                        g.drawString(mc.font, String.valueOf(st.getCount()), 20, y + 4, VALUE, true);
                    }
                }
                y += 18;
            }
        }
    }

    static class Effects extends Module {
        Effects() { super("effects", "Potion Effects", "Active effects with time left.", Category.HUD, () -> Items.POTION, true); }
        @Override public boolean isHud() { return true; }
        private Collection<MobEffectInstance> list(Minecraft mc) { return mc.player.getActiveEffects(); }
        @Override public int width(Minecraft mc) {
            int w = mc.font.width("No effects");
            for (MobEffectInstance e : list(mc)) w = Math.max(w, mc.font.width(name(e)) + 6 + mc.font.width(time(e)));
            return w + 8;
        }
        @Override public int height(Minecraft mc) { return 6 + Math.max(1, list(mc).size()) * 11; }
        @Override public float[] defaultPos(int sw, int sh, Minecraft mc) { return new float[]{sw - width(mc) - 4, 4}; }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            int y = 4;
            if (list(mc).isEmpty()) { g.drawString(mc.font, "No effects", 4, y, Ench.DIM, true); return; }
            for (MobEffectInstance e : list(mc)) {
                int col = 0xFF000000 | e.getEffect().value().getColor();
                g.drawString(mc.font, name(e), 4, y, col, true);
                g.drawString(mc.font, time(e), 4 + mc.font.width(name(e)) + 6, y, VALUE, true);
                y += 11;
            }
        }
        @Override public void renderAt(GuiGraphics g, Minecraft mc, long now) {
            if (list(mc).isEmpty() && !(mc.screen instanceof dev.flowerclient.screen.HudEditorScreen)) return;
            super.renderAt(g, mc, now);
        }
        private static String name(MobEffectInstance e) {
            String n = e.getEffect().value().getDisplayName().getString();
            int amp = e.getAmplifier();
            return amp > 0 ? n + " " + roman(amp + 1) : n;
        }
        private static String time(MobEffectInstance e) {
            if (e.isInfiniteDuration()) return "**:**";
            int s = e.getDuration() / 20;
            return (s / 60) + ":" + String.format("%02d", s % 60);
        }
        private static String roman(int n) { return switch (n) { case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> String.valueOf(n); }; }
    }

    static class Consumables extends Module {
        Consumables() { super("counter", "Item Counter", "Totems, pearls, golden apples and arrows you're carrying.", Category.PVP, () -> Items.TOTEM_OF_UNDYING, false); }
        private static final Item[] ITEMS = {Items.TOTEM_OF_UNDYING, Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.ARROW};
        @Override public boolean isHud() { return true; }
        @Override public int width(Minecraft mc) { return 4 + ITEMS.length * 30; }
        @Override public int height(Minecraft mc) { return 22; }
        @Override public float[] defaultPos(int sw, int sh, Minecraft mc) { return new float[]{sw / 2f + 96, sh - 24}; }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            int x = 3;
            for (Item it : ITEMS) {
                int n = 0;
                var inv = mc.player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) { ItemStack s = inv.getItem(i); if (s.is(it)) n += s.getCount(); }
                g.renderItem(new ItemStack(it), x, 3);
                g.drawString(mc.font, String.valueOf(n), x + 17, 8, n == 0 ? Ench.DIM : VALUE, true);
                x += 30;
            }
        }
    }

    static class ToggleSprint extends Module {
        ToggleSprint() { super("togglesprint", "Toggle Sprint", "Always sprint when you walk forward.", Category.PVP, () -> Items.SUGAR, true); }
        @Override public void tick(Minecraft mc) { if (mc.player != null && mc.screen == null) mc.options.keySprint.setDown(true); }
        @Override public void onToggle(boolean on) { if (!on) Minecraft.getInstance().options.keySprint.setDown(false); }
    }

    static class ZoomModule extends Module {
        ZoomModule() { super("zoom", "Zoom", "Hold C to zoom in. Change the key in Controls.", Category.UTILITY, () -> Items.SPYGLASS, true); }
    }

    // ================================================================ registry

    public static Cps cps;

    public static void init() {
        ALL.clear();
        ALL.add(new TextModule("fps", "FPS", "Frames per second.", Module.Category.HUD, () -> Items.CLOCK, true, "FPS", mc -> String.valueOf(mc.getFps())));
        ALL.add(new TextModule("coords", "Coordinates", "Where you are, in blocks.", Module.Category.HUD, () -> Items.COMPASS, true, "XYZ",
            mc -> mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ()));
        ALL.add(new TextModule("direction", "Direction", "The way you're facing.", Module.Category.HUD, () -> Items.RECOVERY_COMPASS, true, "Facing", Modules::facing));
        ALL.add(new TextModule("biome", "Biome", "The biome you're standing in.", Module.Category.WORLD, () -> Items.OAK_SAPLING, false, "Biome", Modules::biome));
        ALL.add(new TextModule("speed", "Speed", "How fast you're moving, in blocks per second.", Module.Category.HUD, () -> Items.FEATHER, false, "Speed",
            mc -> String.format("%.1f b/s", Math.sqrt(Math.pow(mc.player.getX() - mc.player.xo, 2) + Math.pow(mc.player.getZ() - mc.player.zo, 2)) * 20)));
        ALL.add(cps = new Cps());
        ALL.add(new TextModule("ping", "Ping", "Your latency to the server.", Module.Category.HUD, () -> Items.REDSTONE_TORCH, true, "Ping", Modules::ping));
        ALL.add(new TextModule("server", "Server", "The server you're playing on.", Module.Category.WORLD, () -> Items.ENDER_EYE, false, "",
            mc -> mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "Singleplayer"));
        ALL.add(new TextModule("clock", "Clock", "Real-world time.", Module.Category.UTILITY, () -> Items.CLOCK, false, "",
            mc -> LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))));
        ALL.add(new TextModule("day", "Day Counter", "Minecraft days in this world.", Module.Category.WORLD, () -> Items.SUNFLOWER, false, "Day",
            mc -> String.valueOf(mc.level.getDayTime() / 24000L)));
        ALL.add(new TextModule("memory", "Memory", "Memory the game is using.", Module.Category.UTILITY, () -> Items.ENDER_CHEST, false, "RAM", Modules::memory));
        ALL.add(new Keystrokes());
        ALL.add(new Armor());
        ALL.add(new Effects());
        ALL.add(new Consumables());
        ALL.add(new ToggleSprint());
        ALL.add(new ZoomModule());
        load();
    }

    public static Module get(String id) {
        for (Module m : ALL) if (m.id.equals(id)) return m;
        return null;
    }

    private static String facing(Minecraft mc) {
        float yaw = ((mc.player.getYRot() % 360) + 360) % 360;
        String[] d = {"South", "South-west", "West", "North-west", "North", "North-east", "East", "South-east"};
        return d[Math.round(yaw / 45f) % 8];
    }

    private static String biome(Minecraft mc) {
        String n = mc.level.getBiome(mc.player.blockPosition()).getRegisteredName();
        n = n.substring(n.indexOf(':') + 1).replace('_', ' ');
        return n.isEmpty() ? "?" : Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    private static String ping(Minecraft mc) {
        if (mc.hasSingleplayerServer()) return "local";
        if (mc.getConnection() == null) return "-";
        PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info == null ? "-" : info.getLatency() + " ms";
    }

    private static String memory(Minecraft mc) {
        Runtime r = Runtime.getRuntime();
        long used = (r.totalMemory() - r.freeMemory()) / 1048576L, max = r.maxMemory() / 1048576L;
        return used + " / " + max + " MB";
    }

    // ================================================================ per-frame / per-tick

    public static void tick(Minecraft mc) {
        for (Module m : ALL) if (m.enabled) m.tick(mc);
    }

    public static void renderHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        if (cps != null) cps.sample(mc);
        // the editor draws them itself, and Flower's own screens cover the HUD
        if (mc.screen instanceof dev.flowerclient.screen.FlowerScreen || mc.screen instanceof dev.flowerclient.cosmetics.CosmeticsScreen) return;
        long now = System.currentTimeMillis();
        layout(mc);
        for (Module m : ALL) if (m.enabled && m.isHud()) m.renderAt(g, mc, now);
    }

    /** Places modules that have no saved position: the left column, top down, unless they have their own spot. */
    public static void layout(Minecraft mc) {
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        float colY = 4;
        // new modules join the bottom of whatever is already in the top-left column
        for (Module m : ALL)
            if (m.isHud() && m.enabled && m.x >= 0 && m.y >= 0 && m.x < 60 && m.y < sh / 2f)
                colY = Math.max(colY, m.y + m.scaledH(mc) + 2);
        for (Module m : ALL) {
            if (!m.isHud()) continue;
            if (m.x >= 0 && m.y >= 0) continue;
            float[] p = m.defaultPos(sw, sh, mc);
            if (p != null) { m.x = p[0]; m.y = p[1]; continue; }
            if (!m.enabled) continue;
            m.x = 4; m.y = colY;
            colY += m.scaledH(mc) + 2;
        }
    }

    public static void resetLayout() {
        for (Module m : ALL) { m.x = -1; m.y = -1; m.scale = 1f; }
        save();
    }

    // ================================================================ persistence

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("flowerclient").resolve("modules.json"); }

    public static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            JsonObject root = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
            for (Module m : ALL) {
                if (!root.has(m.id)) continue;
                JsonObject o = root.getAsJsonObject(m.id);
                if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
                if (o.has("x")) m.x = o.get("x").getAsFloat();
                if (o.has("y")) m.y = o.get("y").getAsFloat();
                if (o.has("scale")) m.scale = Math.max(0.5f, Math.min(2.5f, o.get("scale").getAsFloat()));
                if (o.has("background")) m.background = o.get("background").getAsBoolean();
            }
        } catch (Exception ignored) { /* keep defaults */ }
    }

    public static void save() {
        try {
            JsonObject root = new JsonObject();
            for (Module m : ALL) {
                JsonObject o = new JsonObject();
                o.addProperty("enabled", m.enabled);
                o.addProperty("x", m.x);
                o.addProperty("y", m.y);
                o.addProperty("scale", m.scale);
                o.addProperty("background", m.background);
                root.add(m.id, o);
            }
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(root));
        } catch (Exception ignored) {}
    }
}
