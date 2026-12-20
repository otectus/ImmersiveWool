package com.otectus.immersivewool.material;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Explicit tables of the sixteen vanilla wool, carpet and dye items by colour. Colour is never derived from an item
 * name: every lookup is one of these fixed tables (spec 15, "Use explicit per-color recipes").
 */
public final class VanillaColors {
    private static final Map<DyeColor, Item> WOOL = new EnumMap<>(DyeColor.class);
    private static final Map<DyeColor, Item> CARPET = new EnumMap<>(DyeColor.class);
    private static final Map<DyeColor, Item> DYE = new EnumMap<>(DyeColor.class);
    private static final Map<Item, DyeColor> WOOL_COLOR = new IdentityHashMap<>();
    private static final Map<Item, DyeColor> CARPET_COLOR = new IdentityHashMap<>();
    private static final Map<Item, DyeColor> DYE_COLOR = new IdentityHashMap<>();

    static {
        put(DyeColor.WHITE, Items.WHITE_WOOL, Items.WHITE_CARPET, Items.WHITE_DYE);
        put(DyeColor.ORANGE, Items.ORANGE_WOOL, Items.ORANGE_CARPET, Items.ORANGE_DYE);
        put(DyeColor.MAGENTA, Items.MAGENTA_WOOL, Items.MAGENTA_CARPET, Items.MAGENTA_DYE);
        put(DyeColor.LIGHT_BLUE, Items.LIGHT_BLUE_WOOL, Items.LIGHT_BLUE_CARPET, Items.LIGHT_BLUE_DYE);
        put(DyeColor.YELLOW, Items.YELLOW_WOOL, Items.YELLOW_CARPET, Items.YELLOW_DYE);
        put(DyeColor.LIME, Items.LIME_WOOL, Items.LIME_CARPET, Items.LIME_DYE);
        put(DyeColor.PINK, Items.PINK_WOOL, Items.PINK_CARPET, Items.PINK_DYE);
        put(DyeColor.GRAY, Items.GRAY_WOOL, Items.GRAY_CARPET, Items.GRAY_DYE);
        put(DyeColor.LIGHT_GRAY, Items.LIGHT_GRAY_WOOL, Items.LIGHT_GRAY_CARPET, Items.LIGHT_GRAY_DYE);
        put(DyeColor.CYAN, Items.CYAN_WOOL, Items.CYAN_CARPET, Items.CYAN_DYE);
        put(DyeColor.PURPLE, Items.PURPLE_WOOL, Items.PURPLE_CARPET, Items.PURPLE_DYE);
        put(DyeColor.BLUE, Items.BLUE_WOOL, Items.BLUE_CARPET, Items.BLUE_DYE);
        put(DyeColor.BROWN, Items.BROWN_WOOL, Items.BROWN_CARPET, Items.BROWN_DYE);
        put(DyeColor.GREEN, Items.GREEN_WOOL, Items.GREEN_CARPET, Items.GREEN_DYE);
        put(DyeColor.RED, Items.RED_WOOL, Items.RED_CARPET, Items.RED_DYE);
        put(DyeColor.BLACK, Items.BLACK_WOOL, Items.BLACK_CARPET, Items.BLACK_DYE);
    }

    private static void put(DyeColor color, Item wool, Item carpet, Item dye) {
        WOOL.put(color, wool);
        CARPET.put(color, carpet);
        DYE.put(color, dye);
        WOOL_COLOR.put(wool, color);
        CARPET_COLOR.put(carpet, color);
        DYE_COLOR.put(dye, color);
    }

    public static Item wool(DyeColor color) {
        return WOOL.get(color);
    }

    public static Item carpet(DyeColor color) {
        return CARPET.get(color);
    }

    public static Item dye(DyeColor color) {
        return DYE.get(color);
    }

    @Nullable
    public static DyeColor woolColor(Item item) {
        return WOOL_COLOR.get(item);
    }

    @Nullable
    public static DyeColor carpetColor(Item item) {
        return CARPET_COLOR.get(item);
    }

    /** Colour of one of the sixteen vanilla dye items, or null. Tagged modded dyes are resolved by the dye index. */
    @Nullable
    public static DyeColor dyeColor(Item item) {
        return DYE_COLOR.get(item);
    }

    public static boolean isVanillaWool(Item item) {
        return WOOL_COLOR.containsKey(item);
    }

    public static boolean isVanillaCarpet(Item item) {
        return CARPET_COLOR.containsKey(item);
    }

    private VanillaColors() {}
}
