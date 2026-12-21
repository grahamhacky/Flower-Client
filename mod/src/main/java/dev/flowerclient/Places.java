package dev.flowerclient;

import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Notes when you join and leave a world or server, on this PC only, so the launcher's gallery can sort screenshots by place. */
final class Places {
    private Places() {}

    static void joined(Minecraft mc) {
        String place = mc.getCurrentServer() != null ? mc.getCurrentServer().ip
            : mc.getSingleplayerServer() != null ? mc.getSingleplayerServer().getWorldData().getLevelName() : "Unknown";
        write(place);
    }
    static void left() { write(""); }

    private static void write(String place) {
        try {
            Path f = FabricLoader.getInstance().getConfigDir().resolve("flowerclient").resolve("places.jsonl");
            Files.createDirectories(f.getParent());
            JsonObject o = new JsonObject();
            o.addProperty("t", System.currentTimeMillis());
            o.addProperty("place", place);
            Files.writeString(f, o + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { /* the gallery just shows fewer places */ }
    }
}
