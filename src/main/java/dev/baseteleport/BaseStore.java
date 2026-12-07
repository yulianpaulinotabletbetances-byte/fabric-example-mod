package dev.baseteleport;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldSavePath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Stores each player's bases in a JSON file inside the world folder. */
public class BaseStore {
    private static final Logger LOGGER = LoggerFactory.getLogger("base_teleport");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type TYPE = new TypeToken<Map<String, Map<String, Base>>>() {}.getType();

    private final Map<String, Map<String, Base>> data = new HashMap<>();
    private Path file;

    public static class Base {
        public String dimension;
        public double x, y, z;
        public float yaw, pitch;

        public Base() {}

        public Base(String dimension, double x, double y, double z, float yaw, float pitch) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    public synchronized void load(MinecraftServer server) {
        file = server.getSavePath(WorldSavePath.ROOT).resolve("base_teleport_bases.json");
        data.clear();
        if (!Files.exists(file)) return;
        try (Reader reader = Files.newBufferedReader(file)) {
            Map<String, Map<String, Base>> loaded = GSON.fromJson(reader, TYPE);
            if (loaded != null) data.putAll(loaded);
        } catch (IOException e) {
            LOGGER.error("Could not load saved bases", e);
        }
    }

    public synchronized void save() {
        if (file == null) return;
        try (Writer writer = Files.newBufferedWriter(file)) {
            GSON.toJson(data, writer);
        } catch (IOException e) {
            LOGGER.error("Could not save bases", e);
        }
    }

    public synchronized void put(UUID owner, String name, Base base) {
        data.computeIfAbsent(owner.toString(), k -> new TreeMap<>()).put(name, base);
        save();
    }

    public synchronized Base get(UUID owner, String name) {
        Map<String, Base> bases = data.get(owner.toString());
        return bases == null ? null : bases.get(name);
    }

    public synchronized List<String> names(UUID owner) {
        Map<String, Base> bases = data.get(owner.toString());
        if (bases == null) return Collections.emptyList();
        List<String> names = new ArrayList<>(bases.keySet());
        Collections.sort(names);
        return names;
    }
}
