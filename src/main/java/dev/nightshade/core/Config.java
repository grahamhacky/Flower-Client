package dev.nightshade.core;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** config/nightshade.json */
public final class Config {
    private Config() {}
    /** How far the menu has been moved from the middle of the screen. */
    public static float menuX, menuY;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("nightshade.json"); }

    public static void load() {
        JsonObject root;
        try {
            if (!Files.exists(file())) return;
            root = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
        } catch (IOException | RuntimeException e) { Client.LOG.warn("Couldn't read the config, using defaults", e); return; }
        for (Module m : Client.ALL) try {
            if (!(root.get(m.id) instanceof JsonObject o)) continue;
            if (o.has("key")) m.key = o.get("key").getAsInt();
            for (Setting s : m.settings) if (o.has(s.name)) try { s.load(o.get(s.name)); } catch (RuntimeException e) { s.reset(); }
            if (o.has("on") && m.remembered()) m.set(o.get("on").getAsBoolean());
        } catch (RuntimeException e) { Client.LOG.warn("Skipped damaged settings for {}", m.name); }
        try { if (root.get("menu") instanceof JsonArray a && a.size() == 2) { menuX = a.get(0).getAsFloat(); menuY = a.get(1).getAsFloat(); } } catch (RuntimeException e) { menuX = menuY = 0; }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Module m : Client.ALL) {
            JsonObject o = new JsonObject();
            if (m.remembered()) o.addProperty("on", m.on()); o.addProperty("key", m.key);
            for (Setting s : m.settings) o.add(s.name, s.save());
            root.add(m.id, o);
        }
        JsonArray at = new JsonArray(); at.add(menuX); at.add(menuY); root.add("menu", at);
        try { // a temp file first, so a crash can't leave half a config
            Files.createDirectories(file().getParent());
            Path tmp = file().resolveSibling("nightshade.json.tmp");
            Files.writeString(tmp, new GsonBuilder().setPrettyPrinting().create().toJson(root));
            Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { Client.LOG.warn("Couldn't save the config", e); }
    }
}
