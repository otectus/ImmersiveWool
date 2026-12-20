package com.otectus.immersivewool.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.WeavingParams;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;

import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;

/**
 * Loads {@code data/<namespace>/immersive_wool/{spinning_profiles,weaving_profiles,fiber_sources,import_mappings}}.
 * Files may carry Forge {@code "conditions"} (for example {@code forge:mod_loaded}); a file whose conditions fail is
 * skipped silently. A malformed file is skipped and reported. The generation is published only when the default
 * profiles are present and valid; otherwise the previous generation is kept (spec 15, "Validation and precedence").
 */
public final class WoolDataLoader extends SimplePreparableReloadListener<WoolData> {
    private static final String ROOT = "immersive_wool/";
    private static final int MAX_FILES_PER_KIND = 256;
    private static int generationCounter;

    private final ICondition.IContext conditions;

    public WoolDataLoader(ICondition.IContext conditions) {
        this.conditions = conditions;
    }

    @Override
    protected WoolData prepare(ResourceManager manager, ProfilerFiller profiler) {
        List<String> problems = new ArrayList<>();
        Map<ResourceLocation, SpinningParams> spinning = new TreeMap<>();
        Map<ResourceLocation, WeavingParams> weaving = new TreeMap<>();
        List<FiberSource> sources = new ArrayList<>();
        List<ImportMapping> imports = new ArrayList<>();
        read(manager, "spinning_profiles", problems, (id, json) -> spinning.put(id, WoolDataReader.spinningProfile(json)));
        read(manager, "weaving_profiles", problems, (id, json) -> weaving.put(id, WoolDataReader.weavingProfile(json)));
        read(manager, "fiber_sources", problems, (id, json) -> sources.add(WoolDataReader.fiberSource(id, json)));
        read(manager, "import_mappings", problems, (id, json) -> imports.add(WoolDataReader.importMapping(id, json)));
        sources.sort(WoolData.PRECEDENCE);
        reportTies(sources, problems);
        return new WoolData(-1, Map.copyOf(spinning), Map.copyOf(weaving), List.copyOf(sources), List.copyOf(imports),
                List.copyOf(problems));
    }

    private void read(ResourceManager manager, String kind, List<String> problems, BiConsumer<ResourceLocation, JsonObject> consumer) {
        Map<ResourceLocation, Resource> found = new TreeMap<>(manager.listResources(ROOT + kind, rl -> rl.getPath().endsWith(".json")));
        int count = 0;
        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
            if (++count > MAX_FILES_PER_KIND) {
                problems.add(kind + ": more than " + MAX_FILES_PER_KIND + " files; the rest were ignored");
                break;
            }
            ResourceLocation file = entry.getKey();
            String path = file.getPath();
            ResourceLocation id = new ResourceLocation(file.getNamespace(),
                    path.substring((ROOT + kind + "/").length(), path.length() - ".json".length()));
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonElement element = JsonParser.parseReader(reader);
                JsonObject json = GsonHelper.convertToJsonObject(element, "definition");
                if (!CraftingHelper.processConditions(json, "conditions", conditions)) continue;
                consumer.accept(id, json);
            } catch (Exception e) {
                problems.add(kind + "/" + id + ": " + e.getMessage());
            }
        }
    }

    private static void reportTies(List<FiberSource> sources, List<String> problems) {
        for (int i = 0; i < sources.size(); i++) {
            for (int j = i + 1; j < sources.size(); j++) {
                FiberSource a = sources.get(i);
                FiberSource b = sources.get(j);
                if (a.priority() != b.priority()) continue;
                for (ResourceLocation entity : a.entityIds()) {
                    if (b.entityIds().contains(entity)) {
                        problems.add("fiber_sources: " + a.id() + " and " + b.id() + " both claim " + entity
                                + " at priority " + a.priority() + "; " + a.id() + " wins by resource id");
                    }
                }
            }
        }
    }

    @Override
    protected void apply(WoolData prepared, ResourceManager manager, ProfilerFiller profiler) {
        List<String> fatal = new ArrayList<>();
        if (!prepared.spinningProfiles().containsKey(WoolData.DEFAULT_SPINNING)) fatal.add("missing spinning profile " + WoolData.DEFAULT_SPINNING);
        if (!prepared.weavingProfiles().containsKey(WoolData.DEFAULT_WEAVING)) fatal.add("missing weaving profile " + WoolData.DEFAULT_WEAVING);
        for (String problem : prepared.problems()) ImmersiveWool.LOGGER.warn("Immersive Wool data: {}", problem);
        if (!fatal.isEmpty()) {
            WoolData previous = WoolData.server();
            List<String> problems = new ArrayList<>(previous.problems());
            fatal.forEach(f -> problems.add("reload rejected: " + f));
            ImmersiveWool.LOGGER.error("Immersive Wool data reload rejected ({}); keeping generation {}", String.join("; ", fatal), previous.generation());
            WoolData.publishServer(new WoolData(previous.generation(), previous.spinningProfiles(), previous.weavingProfiles(),
                    previous.fiberSources(), previous.importMappings(), List.copyOf(problems)));
            return;
        }
        WoolData published = new WoolData(++generationCounter, prepared.spinningProfiles(), prepared.weavingProfiles(),
                prepared.fiberSources(), prepared.importMappings(), prepared.problems());
        WoolData.publishServer(published);
        ImmersiveWool.LOGGER.info("Immersive Wool data generation {}: {} spinning / {} weaving profiles, {} fiber sources, {} import mappings, {} problem(s)",
                published.generation(), published.spinningProfiles().size(), published.weavingProfiles().size(),
                published.fiberSources().size(), published.importMappings().size(), published.problems().size());
    }

    /** Parses one loose JSON definition outside a reload (example datapacks, tests). */
    public static Map<String, Object> describe(WoolData data) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("generation", data.generation());
        out.put("spinning_profiles", data.spinningProfiles().keySet());
        out.put("weaving_profiles", data.weavingProfiles().keySet());
        out.put("fiber_sources", data.fiberSources().stream().map(FiberSource::id).toList());
        out.put("import_mappings", data.importMappings().stream().map(ImportMapping::id).toList());
        return out;
    }
}
