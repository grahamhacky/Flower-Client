package dev.flowerclient.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The cosmetics catalogue, what you have equipped (saved to config/flowerclient/cosmetics.properties)
 * and what other Flower players wear (read from the public cosmetics.json in the Flower repo).
 */
public final class Cosmetics {
    private Cosmetics() {}

    public enum Rarity {
        COMMON("COMMON", 0xFF9A8F98), RARE("RARE", 0xFF7FB4E0), EPIC("EPIC", 0xFFB08CF0), LEGENDARY("LEGENDARY", 0xFFE0B04A);
        public final String label; public final int color;
        Rarity(String label, int color) { this.label = label; this.color = color; }
    }

    public record Item(String id, String name, Rarity rarity, String glyph, int glyphColor) {}

    public record Category(String id, String name, List<Item> items) {}

    public static final Item NONE = new Item("none", "None", null, " . ", 0xFF5C545E);

    public static final List<Category> CATEGORIES = List.of(
        new Category("cape", "Capes", List.of(
            new Item("bloom", "Bloom", Rarity.LEGENDARY, "*@*#", 0xFFF08EAB),
            new Item("ember", "Ember", Rarity.EPIC, "^^#=", 0xFFFF8A4C),
            new Item("void", "Void", Rarity.EPIC, "*.#.", 0xFFB9A6FF),
            new Item("frost", "Frost", Rarity.RARE, "/\\/\\", 0xFF8FE3F5),
            new Item("petal", "Petal Rain", Rarity.RARE, "'#.#", 0xFFFFB3C7),
            NONE)),
        new Category("halo", "Halos", List.of(
            new Item("gold", "Gilded Halo", Rarity.EPIC, "o.o.", 0xFFFFD36B),
            new Item("crown", "Flower Crown", Rarity.LEGENDARY, "*o*~", 0xFFF08EAB),
            new Item("orbit", "Orbit", Rarity.RARE, "+.+.", 0xFF9FD6FF),
            NONE)),
        new Category("trail", "Trails", List.of(
            new Item("petals", "Petals", Rarity.RARE, ".'.'", 0xFFF08EAB),
            new Item("sparks", "Sparks", Rarity.EPIC, "*.*.", 0xFFFFB35C),
            new Item("hearts", "Hearts", Rarity.COMMON, "<3<3", 0xFFFF5F86),
            NONE)),
        new Category("tag", "Nametags", List.of(
            new Item("plain", "Plain", Rarity.COMMON, "Aa", 0xFFEFE7DF),
            new Item("rose", "Rose", Rarity.RARE, "Aa", 0xFFF08EAB),
            new Item("gilded", "Gilded", Rarity.EPIC, "Aa", 0xFFE0B04A),
            new Item("prism", "Prism", Rarity.LEGENDARY, "Aa", 0xFFB08CF0),
            new Item("glitch", "Glitch", Rarity.EPIC, "A#", 0xFF8FBF8A)))
    );

    /** What one player wears. */
    public record Loadout(String cape, String halo, String trail, String tag) {
        public static final Loadout EMPTY = new Loadout("none", "none", "none", "none");
        public String get(String category) {
            return switch (category) {
                case "cape" -> cape; case "halo" -> halo; case "trail" -> trail; case "tag" -> tag; default -> "none";
            };
        }
        public Loadout with(String category, String id) {
            return switch (category) {
                case "cape" -> new Loadout(id, halo, trail, tag);
                case "halo" -> new Loadout(cape, id, trail, tag);
                case "trail" -> new Loadout(cape, halo, id, tag);
                case "tag" -> new Loadout(cape, halo, trail, id);
                default -> this;
            };
        }
    }

    private static final String SHARED_URL =
        "https://raw.githubusercontent.com/grahamhacky/Flower-Client/main/cosmetics.json";

    private static volatile Loadout mine = new Loadout("bloom", "none", "none", "rose");
    private static final Map<UUID, Loadout> OTHERS = new ConcurrentHashMap<>();
    private static volatile long lastFetch;

    public static Loadout mine() { return mine; }

    /** Animation clock (swappable so recordings can step time frame by frame). */
    public static volatile java.util.function.LongSupplier clock = System::currentTimeMillis;
    public static long now() { return clock.getAsLong(); }

    /** What the cosmetics screen is trying on right now (null when closed). */
    private static volatile Loadout preview;
    public static void setPreview(Loadout l) { preview = l; }
    public static Loadout previewOrMine() { Loadout p = preview; return p != null ? p : mine; }

    public static void equip(String category, String id) {
        mine = mine.with(category, id);
        save();
    }

    /** Loadout for any player: your own from config, others from the shared list. */
    public static Loadout of(UUID id) {
        if (id == null) return Loadout.EMPTY;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && id.equals(mc.player.getUUID())) { Loadout p = preview; return p != null ? p : mine; }
        return OTHERS.getOrDefault(id, Loadout.EMPTY);
    }

    // ---------------------------------------------------------------- persistence

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("flowerclient").resolve("cosmetics.properties");
    }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) { save(); return; }
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f)) {
            p.load(r);
            mine = new Loadout(valid("cape", p.getProperty("cape", "bloom")), valid("halo", p.getProperty("halo", "none")),
                valid("trail", p.getProperty("trail", "none")), valid("tag", p.getProperty("tag", "rose")));
        } catch (IOException ignored) {}
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("cape", mine.cape()); p.setProperty("halo", mine.halo());
        p.setProperty("trail", mine.trail()); p.setProperty("tag", mine.tag());
        try {
            Files.createDirectories(file().getParent());
            try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "Flower Client cosmetics"); }
        } catch (IOException ignored) {}
    }

    private static String valid(String category, String id) {
        for (Category c : CATEGORIES) {
            if (!c.id().equals(category)) continue;
            for (Item i : c.items()) if (i.id().equals(id)) return id;
        }
        return "none";
    }

    // ---------------------------------------------------------------- shared list

    /** Refresh the shared list at most every 5 minutes, off-thread. */
    public static void maybeFetch() {
        long now = System.currentTimeMillis();
        if (now - lastFetch < 5 * 60_000L) return;
        lastFetch = now;
        Thread t = new Thread(Cosmetics::fetch, "Flower-Cosmetics");
        t.setDaemon(true);
        t.start();
    }

    private static void fetch() {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(SHARED_URL))
                .header("User-Agent", "FlowerClient").timeout(Duration.ofSeconds(10)).GET().build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) return;
            JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
            if (!root.has("players")) return;
            Map<UUID, Loadout> next = new ConcurrentHashMap<>();
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("players").entrySet()) {
                try {
                    UUID id = UUID.fromString(e.getKey());
                    JsonObject o = e.getValue().getAsJsonObject();
                    next.put(id, new Loadout(valid("cape", str(o, "cape")), valid("halo", str(o, "halo")),
                        valid("trail", str(o, "trail")), valid("tag", str(o, "tag"))));
                } catch (RuntimeException ignored) {}
            }
            OTHERS.clear();
            OTHERS.putAll(next);
        } catch (Exception ignored) {}
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : "none";
    }
}
