package com.otectus.immersivewool.registry;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.item.FleeceItem;
import com.otectus.immersivewool.item.TextileToolItem;
import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.item.WoolworkersNotesItem;
import com.otectus.immersivewool.item.YarnItem;
import com.otectus.immersivewool.material.Stage;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ImmersiveWool.MOD_ID);
    /** Shipped tool durability (spec 5). */
    public static final int TOOL_DURABILITY = 192;

    private static final Map<Stage, Map<DyeColor, RegistryObject<Item>>> MATERIALS = new EnumMap<>(Stage.class);
    /** Every material registration in a stable order: stage, then vanilla dye-colour order. */
    public static final List<RegistryObject<Item>> ALL_MATERIALS;

    static {
        List<RegistryObject<Item>> all = new ArrayList<>();
        for (Stage stage : Stage.values()) {
            Map<DyeColor, RegistryObject<Item>> byColor = new EnumMap<>(DyeColor.class);
            for (DyeColor color : DyeColor.values()) {
                String path = color.getName() + "_" + stage.suffix();
                RegistryObject<Item> item = ITEMS.register(path, () -> stage == Stage.YARN
                        ? new YarnItem(color, new Item.Properties())
                        : new FleeceItem(stage, color, new Item.Properties()));
                byColor.put(color, item);
                all.add(item);
            }
            MATERIALS.put(stage, byColor);
        }
        ALL_MATERIALS = Collections.unmodifiableList(all);
    }

    public static final RegistryObject<BlockItem> WASH_TUB = ITEMS.register("wash_tub", () -> new BlockItem(ModBlocks.WASH_TUB.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> DRYING_RACK = ITEMS.register("drying_rack", () -> new BlockItem(ModBlocks.DRYING_RACK.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> SPINNING_WHEEL = ITEMS.register("spinning_wheel", () -> new BlockItem(ModBlocks.SPINNING_WHEEL.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> WEAVERS_LOOM = ITEMS.register("weavers_loom", () -> new BlockItem(ModBlocks.WEAVERS_LOOM.get(), new Item.Properties()));
    public static final RegistryObject<TextileToolItem> HAND_CARDERS = ITEMS.register("hand_carders",
            () -> new TextileToolItem(TextileToolItem.Kind.CARDERS, new Item.Properties().durability(TOOL_DURABILITY)));
    public static final RegistryObject<TextileToolItem> WEAVERS_SHUTTLE = ITEMS.register("weavers_shuttle",
            () -> new TextileToolItem(TextileToolItem.Kind.SHUTTLE, new Item.Properties().durability(TOOL_DURABILITY)));
    public static final RegistryObject<WoolworkersNotesItem> WOOLWORKERS_NOTES = ITEMS.register("woolworkers_notes",
            () -> new WoolworkersNotesItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<UnfinishedTextileBatchItem> UNFINISHED_TEXTILE_BATCH = ITEMS.register("unfinished_textile_batch",
            () -> new UnfinishedTextileBatchItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant()));

    public static Item material(Stage stage, DyeColor color) {
        return MATERIALS.get(stage).get(color).get();
    }

    private ModItems() {}
}
