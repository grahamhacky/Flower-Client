package dev.flowerclient.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.screen.FlowerScreen;
import dev.flowerclient.screen.HudEditorScreen;
import dev.flowerclient.ui.A;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.effect.MobEffectInstance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Every module, its saved state (config/flowerclient/modules.json). */
public final class Modules {
    private Modules() {}

    public static final List<Module> ALL = new ArrayList<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // ================================================================ the five things Flower shows

    /** What it is and its value. The value is worked out ten times a second, not every frame. */
    static class Text extends Module {
        private final String label, example;
        private final Function<Minecraft, String> value;
        private String cached = "";
        private long at;
        Text(String id, String name, String desc, String label, String example, Function<Minecraft, String> value) { super(id, name, desc); this.label = label; this.example = example; this.value = value; }
        private String v(Minecraft mc) {
            if (sample || mc.player == null || mc.level == null) return example;
            long now = System.currentTimeMillis();
            if (now - at > 100) { at = now; try { cached = value.apply(mc); } catch (RuntimeException e) { cached = "-"; } }
            return cached;
        }
        @Override public int width(Minecraft mc) { int w = lineW(mc, label, v(mc)); return sample ? w : Math.round(A.to("wide-" + id, w, 22)); }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) { line(g, mc, label, v(mc)); }
    }

    static class Cps extends Module {
        private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
        Cps() { super("cps", "CPS", "How fast you click, left and right."); }
        void click(int button) { (button == 0 ? left : right).add(System.currentTimeMillis()); }
        String s() {
            if (sample) return "9 | 2";
            long now = System.currentTimeMillis();
            while (!left.isEmpty() && now - left.peekFirst() > 1000) left.pollFirst();
            while (!right.isEmpty() && now - right.peekFirst() > 1000) right.pollFirst();
            return left.size() + " | " + right.size();
        }
        @Override public int width(Minecraft mc) { return lineW(mc, "cps", s()); }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) { line(g, mc, "cps", s()); }
    }

    /** Every potion with its time and a bar that runs down. */
    static class Effects extends Module {
        Effects() { super("effects", "Potion timers", "Your potions and how long they last."); }
        private record Row(String name, String time, float left, boolean ending) {}
        @Override public float[] home() { return new float[]{1, 0, -4, 4}; }
        private final java.util.Map<Object, Integer> full = new java.util.HashMap<>(); // how long each lasted when it began
        private List<Row> kept = List.of();
        private long keptAt = -1;
        private List<Row> rows(Minecraft mc) {
            if (sample || mc.player == null) return List.of(new Row("Strength II", "1:12", .8f, false), new Row("Speed II", "0:48", .5f, false));
            long now = System.nanoTime() / 50_000_000L; // 20 times a second, like the game itself
            if (now != keptAt) { keptAt = now; kept = read(mc); }
            return kept;
        }
        private List<Row> read(Minecraft mc) {
            List<Row> r = new ArrayList<>();
            java.util.Set<Object> here = new java.util.HashSet<>();
            for (MobEffectInstance e : mc.player.getActiveEffects()) {
                Object key = e.getEffect().value();
                String n = e.getEffect().value().getDisplayName().getString();
                int a = e.getAmplifier(), d = e.getDuration(), s = d / 20;
                if (a > 0) n += " " + (a < 5 ? new String[]{"", "II", "III", "IV", "V"}[a] : String.valueOf(a + 1));
                here.add(key);
                if (e.isInfiniteDuration()) { r.add(new Row(n, "on", 1, false)); continue; }
                int most = full.merge(key, d, Math::max);
                r.add(new Row(n, s / 60 + ":" + String.format("%02d", s % 60), d / (float) Math.max(1, most), s < 10));
            }
            full.keySet().retainAll(here);
            return r;
        }
        private int bar(Minecraft mc) { return Math.round((width(mc) - 8) * 20f / Math.max(1, tw(mc, "#".repeat(20)))); }
        @Override public int width(Minecraft mc) { int w = 92; for (Row r : rows(mc)) w = Math.max(w, tw(mc, r.name) + tw(mc, r.time) + 18); int c = Math.max(1, tw(mc, "#".repeat(20))); return 8 + (int) Math.ceil(Math.ceil((w - 8) * 20f / c) * c / 20); }
        @Override public int height(Minecraft mc) { return 4 + 22 * Math.max(1, rows(mc).size()); }
        @Override public boolean visible(Minecraft mc, long now) { return !mc.player.getActiveEffects().isEmpty(); }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            int y = 4, w = width(mc), n = bar(mc);
            for (Row r : rows(mc)) {
                int c = r.ending ? A.mix(A.BAD, A.WHITE, .4f + .4f * (float) Math.sin(now / 140.0)) : color, on = Math.round(n * r.left);
                text(g, mc, r.name, 4, y, A.WHITE); text(g, mc, r.time, w - 4 - tw(mc, r.time), y, c);
                if (on > 0) text(g, mc, "#".repeat(on), 4, y + 10, c);
                if (on < n) text(g, mc, ".".repeat(n - on), 4 + (on > 0 ? tw(mc, "#".repeat(on)) : 0), y + 10, 0xFF6B5B66);
                y += 22;
            }
        }
    }
    /** True while our own list is on, so Minecraft's icons don't show the same thing twice. */
    public static boolean ownEffects() { Module m = get("effects"); return m != null && m.enabled; }

    private static Cps cps;

    /** The order here is the order they stack in, and the order in the launcher's mods.js. */
    public static void init() {
        ALL.clear();
        ALL.add(new Effects());
        ALL.add(cps = new Cps());
        ALL.add(new Text("clock", "Time", "The real time, so you know when to stop.", "time", "3:12 PM", mc -> LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))));
        ALL.add(new Text("ping", "Ping", "Your delay to the server. Lower is better.", "ping", "41", Modules::ping));
        ALL.add(new Text("coords", "Coordinates", "Where you are in the world, in blocks.", "xyz", "12 64 -208", mc -> mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ()));
        readFile(file());
    }

    public static Module get(String id) { for (Module m : ALL) if (m.id.equals(id)) return m; return null; }
    public static void clicked(int button) { if (cps != null && button <= 1) cps.click(button); }
    /** For the CI game test. */
    public static String cpsForTest() { return cps.s(); }

    private static String ping(Minecraft mc) {
        if (mc.hasSingleplayerServer()) return "local";
        PlayerInfo i = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return i == null ? "-" : String.valueOf(i.getLatency());
    }

    // ================================================================ per tick, per frame

    private static final java.util.Set<Integer> HELD = new java.util.HashSet<>();

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        if (mc.player.tickCount % 200 == 0) Module.forgetWords();
        for (Module m : ALL) {
            if (m.key <= 0) continue;
            boolean down = com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), m.key);
            if (down && HELD.add(m.key) && mc.screen == null) pressed(mc, m.key);
            else if (!down) HELD.remove(m.key);
        }
    }

    /** Toggles everything bound to a key. */
    public static void pressed(Minecraft mc, int key) {
        for (Module m : ALL) if (m.key == key) {
            m.setEnabled(!m.enabled);
            if (mc.player != null) mc.player.displayClientMessage(A.bold(m.name + (m.enabled ? " on" : " off")), true);
        }
        save();
    }

    public static void renderHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        if (mc.screen instanceof FlowerScreen || mc.screen instanceof HudEditorScreen || mc.screen instanceof CosmeticsScreen) return;
        long now = System.currentTimeMillis();
        layout(mc);
        for (Module m : ALL) if (m.enabled && m.visible(mc, now)) m.show(g, mc, now);
        hint(g, mc);
    }

    /** Gives modules that were never moved their default place. */
    public static void layout(Minecraft mc) {
        float col = -1;
        for (Module m : ALL) {
            if (m.placed || !m.enabled) continue;
            float[] h = m.home();
            if (h != null) { m.ax = h[0]; m.ay = h[1]; m.ox = h[2]; m.oy = h[3]; m.placed = true; continue; }
            if (col < 0) { col = 4; for (Module o : ALL) if (o.enabled && o.placed && o.ax == 0 && o.ay == 0 && o.ox < 60) col = Math.max(col, o.oy + o.h(mc) + 2); }
            m.ax = 0; m.ay = 0; m.ox = 4; m.oy = col; m.placed = true;
            col += m.h(mc) + 2;
        }
    }

    public static void resetLayout() { for (Module m : ALL) { m.placed = false; m.scale = 1f; } save(); }

    // ================================================================ the first-time hint

    private static Boolean menuSeen;
    public static boolean menuSeen() { if (menuSeen == null) menuSeen = Files.exists(dir().resolve("menu-seen.txt")); return menuSeen; }
    public static void sawMenu() { if (!menuSeen()) { menuSeen = true; write(dir().resolve("menu-seen.txt"), "The Flower menu has been opened, so the first-time hint stays hidden."); } }

    /** For the CI game test. */
    public static void forgetMenu() { menuSeen = false; }

    private static void hint(GuiGraphics g, Minecraft mc) {
        if (menuSeen() || mc.screen != null) return;
        String key = dev.flowerclient.FlowerClient.menuKey.getTranslatedKeyMessage().getString(), a = "Press ", c = " to change what's on your screen";
        int w = A.w(a) + A.wb(key) + A.w(c) + 40, x = (mc.getWindow().getGuiScaledWidth() - w) / 2, kx = x + 17 + A.w(a);
        float bob = (float) Math.sin(System.currentTimeMillis() / 420.0) * 1.2f;
        g.pose().pushMatrix(); g.pose().translate(0, bob - (1 - A.to("hint", 1, 6, 0)) * 40);
        A.px(g, x, 8, x + w, 30, A.GO);
        A.t(g, a, x + 14, 15, A.ON); A.px(g, kx - 1, 12, kx + 7 + A.wb(key), 26, A.ON); A.b(g, key, kx + 3, 15, A.GO); A.t(g, c, kx + 8 + A.wb(key), 15, A.ON);
        g.pose().popMatrix();
    }

    // ================================================================ saving

    private static Path dir() { return FabricLoader.getInstance().getConfigDir().resolve("flowerclient"); }
    private static Path file() { return dir().resolve("modules.json"); }

    private static void readFile(Path f) {
        if (!Files.exists(f)) return;
        try { fromJson(JsonParser.parseString(Files.readString(f)).getAsJsonObject()); } catch (Exception e) { /* keep defaults */ }
    }

    private static void fromJson(JsonObject root) {
        boolean old = !root.has("look") || root.get("look").getAsInt() < 40;
        for (Module m : ALL) {
            if (!root.has(m.id) || !root.get(m.id).isJsonObject()) continue;
            JsonObject o = root.getAsJsonObject(m.id);
            try {
                if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
                if (o.has("color")) m.color = 0xFF000000 | Integer.parseInt(o.get("color").getAsString().replace("#", ""), 16);
                if (o.has("scale")) m.scale = Math.max(0.5f, Math.min(2.5f, o.get("scale").getAsFloat()));
                if (o.has("back")) m.back = Math.max(0, Math.min(100, o.get("back").getAsInt()));
                if (o.has("mono")) m.mono = o.get("mono").getAsBoolean();
                if (o.has("key")) m.key = o.get("key").getAsInt();
                m.placed = o.has("ax") && o.has("oy");
                if (m.placed) { m.ax = o.get("ax").getAsFloat(); m.ay = o.get("ay").getAsFloat(); m.ox = o.get("ox").getAsFloat(); m.oy = o.get("oy").getAsFloat(); }
                if (old) m.freshen();
            } catch (RuntimeException e) { /* a damaged entry keeps its defaults */ }
        }
        if (old && !root.has("clockChosen")) get("clock").enabled = true; // it used to be off for everyone, and is now one of the five
    }

    private static JsonObject toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("look", 40); // the 4.0 look, see Module.freshen
        for (Module m : ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("color", String.format("#%06x", m.color & 0xFFFFFF));
            o.addProperty("scale", m.scale);
            o.addProperty("back", m.back);
            o.addProperty("mono", m.mono);
            o.addProperty("key", m.key);
            if (m.placed) { o.addProperty("ax", m.ax); o.addProperty("ay", m.ay); o.addProperty("ox", m.ox); o.addProperty("oy", m.oy); }
            root.add(m.id, o);
        }
        return root;
    }

    /** Writes to a temp file first, so a crash can't leave half a config behind. */
    private static void write(Path f, String s) {
        try {
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
            Files.writeString(tmp, s);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { /* try again on the next change */ }
    }

    public static void save() {
        write(file(), GSON.toJson(toJson()));
    }
}
