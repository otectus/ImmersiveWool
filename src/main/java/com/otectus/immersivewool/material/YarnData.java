package com.otectus.immersivewool.material;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The one compound this mod writes on a stack: {@code immersive_wool: {schema: 1, grade: "crude|standard|fine|masterwork"}},
 * on yarn only. Finished vanilla wool never receives NBT. Unrelated tags on the stack are never touched.
 */
public final class YarnData {
    public static final String ROOT = "immersive_wool";
    public static final String SCHEMA = "schema";
    public static final String GRADE = "grade";
    public static final int CURRENT_SCHEMA = 1;

    /** Result of reading a yarn stack's grade. */
    public record Read(@Nullable YarnGrade grade, boolean supported) {
        static final Read UNSUPPORTED = new Read(null, false);

        /** The grade to use; only call when {@link #supported()}. */
        public YarnGrade gradeOrStandard() {
            return grade == null ? YarnGrade.STANDARD : grade;
        }
    }

    /**
     * Reads the grade. A missing compound reads as Standard; a newer schema or an unknown grade string is unsupported
     * (preserved and held by stations, never downgraded).
     */
    public static Read read(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(ROOT)) return new Read(YarnGrade.STANDARD, true);
        if (!tag.contains(ROOT, Tag.TAG_COMPOUND)) return Read.UNSUPPORTED;
        CompoundTag root = tag.getCompound(ROOT);
        int schema = root.contains(SCHEMA, Tag.TAG_ANY_NUMERIC) ? root.getInt(SCHEMA) : CURRENT_SCHEMA;
        if (schema != CURRENT_SCHEMA) return Read.UNSUPPORTED;
        if (!root.contains(GRADE)) return new Read(YarnGrade.STANDARD, true);
        YarnGrade grade = YarnGrade.byName(root.getString(GRADE));
        return grade == null ? Read.UNSUPPORTED : new Read(grade, true);
    }

    /** Writes the grade into the stack's own compound, leaving every other tag untouched. */
    public static ItemStack withGrade(ItemStack stack, YarnGrade grade) {
        CompoundTag root = stack.getOrCreateTagElement(ROOT);
        root.putInt(SCHEMA, CURRENT_SCHEMA);
        root.putString(GRADE, grade.serializedName());
        return stack;
    }

    /** True if the stack carries any tag other than this mod's own compound (names, enchantments, other mods' data). */
    public static boolean hasForeignData(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return false;
        for (String key : tag.getAllKeys()) {
            if (!ROOT.equals(key)) return true;
        }
        return false;
    }

    /** True if the stack carries any tag at all, or a capability-backed tag (fleece, wool and carpets carry none). */
    public static boolean hasAnyData(ItemStack stack) {
        return stack.hasTag();
    }

    private YarnData() {}
}
