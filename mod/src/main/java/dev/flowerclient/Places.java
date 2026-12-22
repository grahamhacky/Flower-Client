package dev.flowerclient;

import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Notes when you join and leave a world or server, on this PC only, so the launcher's gallery can sort screenshots by place. */
public final class Places {
    private Places() {}

    static void joined(Minecraft mc) {
        String place = mc.getCurrentServer() != null ? mc.getCurrentServer().ip
            : mc.getSingleplayerServer() != null ? mc.getSingleplayerServer().getWorldData().getLevelName() : "Unknown";
        write(place, mc.getCurrentServer() != null && !mc.getCurrentServer().isLan() && !mc.getCurrentServer().isRealm() ? "server" : null);
    }
    static void left() { write("", null); }

    /** The last server joined and when, for Continue on the title screen. */
    public record Last(String ip, long at) {}
    public static Last lastServer(java.util.function.Predicate<String> saved) {
        try {
            java.util.List<String> l = Files.readAllLines(FabricLoader.getInstance().getConfigDir().resolve("flowerclient").resolve("places.jsonl"));
            for (int i = l.size() - 1; i >= 0 && i > l.size() - 400; i--) {
                try {
                    JsonObject o = com.google.gson.JsonParser.parseString(l.get(i)).getAsJsonObject();
                    String p = o.get("place").getAsString();
                    if (!p.isEmpty() && (o.has("kind") || saved.test(p))) return new Last(p, o.get("t").getAsLong()); // older lines don't say what kind of place it was
                } catch (RuntimeException e) { /* a cut-off line */ }
            }
        } catch (IOException e) { /* never joined anything */ }
        return null;
    }

    private static void write(String place, String kind) {
        try {
            Path f = FabricLoader.getInstance().getConfigDir().resolve("flowerclient").resolve("places.jsonl");
            Files.createDirectories(f.getParent());
            JsonObject o = new JsonObject();
            o.addProperty("t", System.currentTimeMillis());
            o.addProperty("place", place);
            if (kind != null) o.addProperty("kind", kind);
            Files.writeString(f, o + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { /* the gallery just shows fewer places */ }
    }
}
