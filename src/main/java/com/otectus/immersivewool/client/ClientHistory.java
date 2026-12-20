package com.otectus.immersivewool.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.session.SessionResult;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The small local history of exact scores (spec 7: exact scores appear on the result screen and in a local history,
 * never on items). Sixteen entries in {@code config/immersive_wool-history.json}; purely informational.
 */
public final class ClientHistory {
    public record Entry(String operation, int score, int grade, int craftsmanship, int base, int bonus, long time) {}

    private static final int MAX = 16;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Deque<Entry> ENTRIES = new ArrayDeque<>();
    private static boolean loaded;

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("immersive_wool-history.json");
    }

    public static void record(Operation operation, SessionResult result) {
        load();
        ENTRIES.addFirst(new Entry(operation.name(), result.score(), result.grade(), result.craftsmanship(),
                result.baseOutput(), result.bonusOutput(), System.currentTimeMillis()));
        while (ENTRIES.size() > MAX) ENTRIES.removeLast();
        save();
    }

    public static List<Entry> entries() {
        load();
        return new ArrayList<>(ENTRIES);
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        Path path = file();
        if (!Files.exists(path)) return;
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (!root.isJsonArray()) return;
            for (JsonElement element : root.getAsJsonArray()) {
                if (ENTRIES.size() >= MAX || !element.isJsonObject()) break;
                JsonObject o = element.getAsJsonObject();
                ENTRIES.addLast(new Entry(o.get("operation").getAsString(), o.get("score").getAsInt(), o.get("grade").getAsInt(),
                        o.get("craftsmanship").getAsInt(), o.get("base").getAsInt(), o.get("bonus").getAsInt(), o.get("time").getAsLong()));
            }
        } catch (IOException | RuntimeException e) {
            ImmersiveWool.LOGGER.warn("Immersive Wool: ignoring unreadable local history {}", path);
        }
    }

    private static void save() {
        JsonArray array = new JsonArray();
        for (Entry entry : ENTRIES) {
            JsonObject o = new JsonObject();
            o.addProperty("operation", entry.operation());
            o.addProperty("score", entry.score());
            o.addProperty("grade", entry.grade());
            o.addProperty("craftsmanship", entry.craftsmanship());
            o.addProperty("base", entry.base());
            o.addProperty("bonus", entry.bonus());
            o.addProperty("time", entry.time());
            array.add(o);
        }
        try (Writer writer = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            GSON.toJson(array, writer);
        } catch (IOException e) {
            ImmersiveWool.LOGGER.warn("Immersive Wool: could not save local history: {}", e.getMessage());
        }
    }

    private ClientHistory() {}
}
