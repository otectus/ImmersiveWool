package com.otectus.immersivewool.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.otectus.immersivewool.harvest.HarvestPath;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.minigame.SimMath;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.WeavingParams;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Strict readers for the four definition formats (docs/DATAPACKS.md). Every reader validates bounds and registry
 * references and throws {@link JsonParseException} with a readable message; nothing is half-accepted. The GameTests
 * run the shipped examples through these same methods.
 */
public final class WoolDataReader {
    private static final double FIXED = SimMath.ONE;

    public static SpinningParams spinningProfile(JsonObject json) {
        SpinningParams d = SpinningParams.DEFAULT;
        SpinningParams p = new SpinningParams(
                ticks(json, "count_in_ticks", d.countInTicks()),
                ticks(json, "resume_count_in_ticks", d.resumeCountInTicks()),
                ticks(json, "carding_ticks", d.cardingWork()),
                ticks(json, "spinning_ticks", d.spinTicks()),
                ticks(json, "teach_ticks", d.teachTicks()),
                fraction(json, "band_half_width", d.bandHalfWidth()),
                fraction(json, "falloff", d.falloff()),
                fraction(json, "drift_amplitude", d.driftAmplitude()),
                ticks(json, "drift_waypoint_ticks", d.driftWaypointTicks()),
                fraction(json, "rise_per_tick", d.riseRate()),
                fraction(json, "fall_per_tick", d.fallRate()));
        try {
            p.validate();
        } catch (IllegalArgumentException e) {
            throw new JsonParseException(e.getMessage());
        }
        return p;
    }

    public static WeavingParams weavingProfile(JsonObject json) {
        WeavingParams d = WeavingParams.DEFAULT;
        WeavingParams p = new WeavingParams(
                ticks(json, "count_in_ticks", d.countInTicks()),
                ticks(json, "resume_count_in_ticks", d.resumeCountInTicks()),
                ticks(json, "rows", d.rows()),
                ticks(json, "row_ticks", d.rowTicks()),
                ticks(json, "finish_ticks", d.finishTicks()),
                ticks(json, "shuttle_open", d.shuttleOpen()),
                ticks(json, "shuttle_ideal", d.shuttleIdeal()),
                ticks(json, "shuttle_close", d.shuttleClose()),
                ticks(json, "pack_open", d.packOpen()),
                ticks(json, "pack_ideal", d.packIdeal()),
                ticks(json, "pack_close", d.packClose()),
                ticks(json, "perfect_half_width", d.perfectHalfWidth()),
                ticks(json, "ideal_jitter", d.idealJitter()));
        try {
            p.validate();
        } catch (IllegalArgumentException e) {
            throw new JsonParseException(e.getMessage());
        }
        return p;
    }

    public static FiberSource fiberSource(ResourceLocation id, JsonObject json) {
        List<ResourceLocation> ids = new ArrayList<>();
        List<TagKey<EntityType<?>>> tags = new ArrayList<>();
        JsonArray entities = GsonHelper.getAsJsonArray(json, "entities");
        if (entities.isEmpty() || entities.size() > 64) throw new JsonParseException("entities must list 1..64 entity ids or #tags");
        for (JsonElement element : entities) {
            String value = GsonHelper.convertToString(element, "entity");
            if (value.startsWith("#")) {
                tags.add(TagKey.create(Registries.ENTITY_TYPE, rl(value.substring(1))));
            } else {
                ResourceLocation entity = rl(value);
                if (!ForgeRegistries.ENTITY_TYPES.containsKey(entity)) throw new JsonParseException("unknown entity " + entity);
                ids.add(entity);
            }
        }
        int priority = GsonHelper.getAsInt(json, "priority", 0);
        if (priority < -1000 || priority > 1000) throw new JsonParseException("priority must be in -1000..1000");
        JsonObject dropsJson = GsonHelper.getAsJsonObject(json, "drops");
        if (dropsJson.size() == 0 || dropsJson.size() > 64) throw new JsonParseException("drops must map 1..64 items to colours");
        Map<Item, DyeColor> drops = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : dropsJson.entrySet()) {
            Item item = item(entry.getKey());
            String colorName = GsonHelper.convertToString(entry.getValue(), "colour");
            DyeColor color = DyeColor.byName(colorName, null);
            if (color == null) throw new JsonParseException("unknown dye colour '" + colorName + "' for " + entry.getKey());
            drops.put(item, color);
        }
        String resolverName = GsonHelper.getAsString(json, "color_resolver", "drop_item");
        FiberSource.ColorResolver resolver = FiberSource.ColorResolver.byName(resolverName);
        if (resolver == null) throw new JsonParseException("unknown color_resolver '" + resolverName + "'");
        Stage stage = Stage.byName(GsonHelper.getAsString(json, "result_stage", "raw"));
        if (stage != Stage.RAW) throw new JsonParseException("result_stage must be 'raw' in this version");
        Set<HarvestPath> paths = EnumSet.noneOf(HarvestPath.class);
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "harvest_paths")) {
            String name = GsonHelper.convertToString(element, "harvest path");
            HarvestPath path = HarvestPath.byName(name);
            if (path == null) throw new JsonParseException("unknown harvest path '" + name + "'");
            paths.add(path);
        }
        if (paths.isEmpty()) throw new JsonParseException("harvest_paths must not be empty");
        return new FiberSource(id, List.copyOf(ids), List.copyOf(tags), priority, Map.copyOf(drops), resolver, stage, Set.copyOf(paths));
    }

    public static ImportMapping importMapping(ResourceLocation id, JsonObject json) {
        String modId = GsonHelper.getAsString(json, "mod");
        int version = GsonHelper.getAsInt(json, "adapter_version");
        if (version != 1) throw new JsonParseException("unsupported adapter_version " + version + " (this build supports 1)");
        String policy = GsonHelper.getAsString(json, "color_policy");
        if (!policy.equals("extra_steps_nbt") && !policy.equals("entry_color") && !policy.equals("none")) {
            throw new JsonParseException("unknown color_policy '" + policy + "'");
        }
        Set<String> metadata = new LinkedHashSet<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "recognized_metadata", new JsonArray())) {
            metadata.add(GsonHelper.convertToString(element, "metadata key"));
        }
        JsonArray entriesJson = GsonHelper.getAsJsonArray(json, "entries");
        if (entriesJson.isEmpty() || entriesJson.size() > ImportMapping.MAX_ENTRIES) {
            throw new JsonParseException("entries must hold 1.." + ImportMapping.MAX_ENTRIES + " items");
        }
        List<ImportMapping.Entry> entries = new ArrayList<>();
        for (JsonElement element : entriesJson) {
            JsonObject entry = GsonHelper.convertToJsonObject(element, "entry");
            Item item = item(GsonHelper.getAsString(entry, "item"));
            String stageName = GsonHelper.getAsString(entry, "stage");
            Stage stage = Stage.byName(stageName);
            if (stage == null || stage == Stage.YARN) throw new JsonParseException("stage must be raw, wet or clean, got '" + stageName + "'");
            int ratio = GsonHelper.getAsInt(entry, "ratio", 1);
            if (ratio != 1) throw new JsonParseException("only 1:1 fleece-equivalent imports are supported, got " + ratio);
            String opName = GsonHelper.getAsString(entry, "operation", "direct");
            ImportMapping.Operation op = ImportMapping.Operation.byName(opName);
            if (op == null) throw new JsonParseException("unknown operation '" + opName + "'");
            if (op == ImportMapping.Operation.SORTING && stage != Stage.RAW) throw new JsonParseException("sorting imports must produce raw fleece");
            DyeColor color = null;
            if (entry.has("color")) {
                String colorName = GsonHelper.getAsString(entry, "color");
                color = DyeColor.byName(colorName, null);
                if (color == null) throw new JsonParseException("unknown dye colour '" + colorName + "'");
            } else if (policy.equals("entry_color")) {
                throw new JsonParseException("entry_color policy requires 'color' on every entry");
            }
            entries.add(new ImportMapping.Entry(item, stage, ratio, op, color));
        }
        return new ImportMapping(id, modId, version, List.copyOf(entries), policy, Set.copyOf(metadata));
    }

    private static int ticks(JsonObject json, String key, int fallback) {
        if (!json.has(key)) return fallback;
        double value = GsonHelper.getAsDouble(json, key);
        if (!Double.isFinite(value) || value != Math.rint(value)) throw new JsonParseException(key + " must be a whole number");
        if (value < 0 || value > 100_000) throw new JsonParseException(key + " is out of range");
        return (int) value;
    }

    private static int fraction(JsonObject json, String key, int fallback) {
        if (!json.has(key)) return fallback;
        double value = GsonHelper.getAsDouble(json, key);
        if (!Double.isFinite(value) || value < 0 || value > 1) throw new JsonParseException(key + " must be a finite fraction in 0..1");
        return (int) Math.round(value * FIXED);
    }

    private static Item item(String id) {
        ResourceLocation key = rl(id);
        Item item = ForgeRegistries.ITEMS.getValue(key);
        if (item == null || !ForgeRegistries.ITEMS.containsKey(key)) throw new JsonParseException("unknown item " + key);
        return item;
    }

    private static ResourceLocation rl(String value) {
        ResourceLocation key = ResourceLocation.tryParse(value);
        if (key == null) throw new JsonParseException("invalid resource location '" + value + "'");
        return key;
    }

    private WoolDataReader() {}
}
