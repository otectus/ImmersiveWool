package com.otectus.immersivewool.recipe;

import com.otectus.immersivewool.compat.extrasteps.ExternalColors;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.data.ImportMapping;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * One-way import of external materials (spec 11). An imported stack stands for an own material of a stage and colour;
 * the station runs the own recipe for that material and consumes the external stack. Nothing is converted until a
 * job is reserved, and every refusal is non-consuming.
 */
public final class ImportResolver {
    public enum Status {
        /** Colour resolved exactly. */
        OK,
        /** A custom colour converted to the nearest vanilla colour (only when allowed; manual Start only). */
        APPROXIMATE,
        /** A custom colour with approximation disabled: unsupported, nothing is consumed. */
        CUSTOM_COLOR,
        /** The stack carries metadata the mapping does not recognise: refused, nothing is consumed. */
        UNKNOWN_METADATA,
        /** Imports are switched off in the server config. */
        DISABLED
    }

    public record Resolved(ImportMapping mapping, ImportMapping.Entry entry, Status status, @Nullable DyeColor color,
                           int rgb) {
        public boolean usable() {
            return status == Status.OK || status == Status.APPROXIMATE;
        }

        /** The own item this stack stands for (only when usable). */
        public Item ownItem() {
            return ModItems.material(entry.stage(), color);
        }
    }

    /** The import interpretation of a stack, or null if no loaded mapping names its item. */
    @Nullable
    public static Resolved resolve(ItemStack stack, boolean clientSide) {
        if (stack.isEmpty()) return null;
        for (ImportMapping mapping : WoolData.of(clientSide).importMappings()) {
            for (ImportMapping.Entry entry : mapping.entries()) {
                if (entry.item() == stack.getItem()) return resolve(stack, mapping, entry, EffectiveSettings.of(clientSide));
            }
        }
        return null;
    }

    private static Resolved resolve(ItemStack stack, ImportMapping mapping, ImportMapping.Entry entry, EffectiveSettings settings) {
        if ("extra_steps".equals(mapping.modId()) && !settings.extraStepsImports()) {
            return new Resolved(mapping, entry, Status.DISABLED, null, 0);
        }
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            for (String key : tag.getAllKeys()) {
                if (!mapping.recognizedMetadata().contains(key)) return new Resolved(mapping, entry, Status.UNKNOWN_METADATA, null, 0);
            }
        }
        if ("entry_color".equals(mapping.colorPolicy())) {
            DyeColor color = entry.color() != null ? entry.color() : DyeColor.WHITE;
            return new Resolved(mapping, entry, Status.OK, color, com.otectus.immersivewool.station.WheelStationLogic.colorRgb(color));
        }
        if (!"extra_steps_nbt".equals(mapping.colorPolicy())) {
            return new Resolved(mapping, entry, Status.OK, DyeColor.WHITE, 0xFFFFFF);
        }
        // Extra Steps' own reader treats a missing colour as white (GenericColorHelper#getColor).
        int rgb = tag != null && tag.contains("color", Tag.TAG_ANY_NUMERIC) ? tag.getInt("color") & 0xFFFFFF : 0xFFFFFF;
        DyeColor exact = ExternalColors.exact(rgb);
        if (exact != null) return new Resolved(mapping, entry, Status.OK, exact, rgb);
        if (settings.allowApproximateExternalColors()) {
            return new Resolved(mapping, entry, Status.APPROXIMATE, ExternalColors.nearest(rgb), rgb);
        }
        return new Resolved(mapping, entry, Status.CUSTOM_COLOR, null, rgb);
    }

    /** Own stage an item stands for at a station, whether own or imported (null if neither). */
    @Nullable
    public static Stage stageOf(ItemStack stack, boolean clientSide) {
        if (stack.getItem() instanceof com.otectus.immersivewool.item.MaterialItem material) return material.stage();
        Resolved resolved = resolve(stack, clientSide);
        return resolved == null ? null : resolved.entry().stage();
    }

    private ImportResolver() {}
}
