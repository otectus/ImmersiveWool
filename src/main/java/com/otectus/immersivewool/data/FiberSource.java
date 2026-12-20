package com.otectus.immersivewool.data;

import com.otectus.immersivewool.harvest.HarvestPath;
import com.otectus.immersivewool.material.Stage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A datapack source definition ({@code data/<ns>/immersive_wool/fiber_sources/<id>.json}): which entities, which of
 * their drops are wool, which colour each drop is, and on which harvest paths the mapping applies. A definition never
 * adds a hook by itself; see {@code /immersivewool sources} for "mapping defined" versus "path implemented".
 */
public record FiberSource(ResourceLocation id, List<ResourceLocation> entityIds, List<TagKey<EntityType<?>>> entityTags,
                          int priority, Map<Item, DyeColor> drops, ColorResolver colorResolver, Stage resultStage,
                          Set<HarvestPath> paths) {
    public enum ColorResolver {
        /** Colour comes from the matched drop's entry in {@code drops}. */
        DROP_ITEM("drop_item"),
        /** Colour comes from the sheep's own fleece colour; only valid for entities that are vanilla sheep. */
        SHEEP_COLOR("sheep_color");

        private final String serializedName;

        ColorResolver(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        public static ColorResolver byName(String name) {
            for (ColorResolver resolver : values()) {
                if (resolver.serializedName.equals(name)) return resolver;
            }
            return null;
        }
    }

    public boolean matches(EntityType<?> type) {
        ResourceLocation key = EntityType.getKey(type);
        if (entityIds.contains(key)) return true;
        for (TagKey<EntityType<?>> tag : entityTags) {
            if (type.is(tag)) return true;
        }
        return false;
    }
}
