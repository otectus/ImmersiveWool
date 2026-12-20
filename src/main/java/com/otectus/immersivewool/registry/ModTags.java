package com.otectus.immersivewool.registry;

import com.otectus.immersivewool.ImmersiveWool;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Own tags. A tag is a candidate set, never proof of count, colour or meaning: stations still resolve every input
 * through explicit recipes and mappings. Intermediate materials are deliberately absent from {@code minecraft:wool}.
 */
public final class ModTags {
    public static final TagKey<Item> RAW_FLEECE = item("raw_fleece");
    public static final TagKey<Item> WET_FLEECE = item("wet_fleece");
    public static final TagKey<Item> CLEAN_FLEECE = item("clean_fleece");
    public static final TagKey<Item> YARN = item("yarn");
    public static final TagKey<Item> CARDING_TOOLS = item("carding_tools");
    public static final TagKey<Item> WEAVING_TOOLS = item("weaving_tools");
    /** Items whose first pickup grants the Woolworker's Notes (advancement immersive_wool:guide/notes). */
    public static final TagKey<Item> GRANTS_NOTES = item("grants_notes");

    /** All four Immersive Wool processing stations. */
    public static final TagKey<Block> WORKSTATIONS = block("workstations");
    /** Stations associated with Shepherd villager worksites (Weaver's Loom and Spinning Wheel). */
    public static final TagKey<Block> SHEPHERD_WORKSTATIONS = block("shepherd_workstations");

    /** Entities the death-loot modifier is allowed to look at; fiber sources still decide what converts. */
    public static final TagKey<EntityType<?>> FIBER_SOURCE_CANDIDATES = entity("fiber_source_candidates");
    /** Explicit exclusions override every fiber source mapping. */
    public static final TagKey<EntityType<?>> FIBER_SOURCE_EXCLUSIONS = entity("fiber_source_exclusions");

    private static TagKey<Block> block(String path) {
        return TagKey.create(Registries.BLOCK, ImmersiveWool.id(path));
    }

    private static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, ImmersiveWool.id(path));
    }

    private static TagKey<EntityType<?>> entity(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, ImmersiveWool.id(path));
    }

    private ModTags() {}
}
