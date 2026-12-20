package com.otectus.immersivewool.data;

import com.otectus.immersivewool.material.Stage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A one-way import definition ({@code data/<ns>/immersive_wool/import_mappings/<id>.json}): exact external items, the
 * own stage each one stands for, the fleece-equivalent ratio, the colour policy and the metadata keys the policy reads.
 * Anything else on an imported stack is unknown metadata and refuses the import without consuming it.
 */
public record ImportMapping(ResourceLocation id, String modId, int adapterVersion, List<Entry> entries,
                            String colorPolicy, Set<String> recognizedMetadata) {
    /** Bound on synced and loaded definitions. */
    public static final int MAX_ENTRIES = 32;

    public enum Operation {
        /** The item enters the station that handles its stage directly. */
        DIRECT("direct"),
        /** The item first needs a short sorting job at the Spinning Wheel with Hand Carders; count is preserved. */
        SORTING("sorting");

        private final String serializedName;

        Operation(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        public static Operation byName(String name) {
            for (Operation op : values()) {
                if (op.serializedName.equals(name)) return op;
            }
            return null;
        }
    }

    /** One external item. {@code ratio} own units per external item; the only supported ratio is 1. */
    public record Entry(Item item, Stage stage, int ratio, Operation operation, @Nullable DyeColor color) {
        public Entry(Item item, Stage stage, int ratio, Operation operation) {
            this(item, stage, ratio, operation, null);
        }
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(id);
        buf.writeUtf(modId, 64);
        buf.writeVarInt(adapterVersion);
        buf.writeVarInt(entries.size());
        for (Entry entry : entries) {
            buf.writeResourceLocation(ForgeRegistries.ITEMS.getKey(entry.item()));
            buf.writeEnum(entry.stage());
            buf.writeVarInt(entry.ratio());
            buf.writeEnum(entry.operation());
            buf.writeBoolean(entry.color() != null);
            if (entry.color() != null) buf.writeEnum(entry.color());
        }
        buf.writeUtf(colorPolicy, 64);
        buf.writeVarInt(recognizedMetadata.size());
        for (String key : recognizedMetadata) buf.writeUtf(key, 64);
    }

    public static ImportMapping read(FriendlyByteBuf buf) {
        ResourceLocation id = buf.readResourceLocation();
        String modId = buf.readUtf(64);
        int version = buf.readVarInt();
        int count = Math.min(MAX_ENTRIES, buf.readVarInt());
        List<Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Item item = ForgeRegistries.ITEMS.getValue(buf.readResourceLocation());
            Stage stage = buf.readEnum(Stage.class);
            int ratio = buf.readVarInt();
            Operation op = buf.readEnum(Operation.class);
            DyeColor color = buf.readBoolean() ? buf.readEnum(DyeColor.class) : null;
            if (item != null) entries.add(new Entry(item, stage, ratio, op, color));
        }
        String policy = buf.readUtf(64);
        int keys = Math.min(64, buf.readVarInt());
        Set<String> metadata = new LinkedHashSet<>();
        for (int i = 0; i < keys; i++) metadata.add(buf.readUtf(64));
        return new ImportMapping(id, modId, version, List.copyOf(entries), policy, Set.copyOf(metadata));
    }
}
