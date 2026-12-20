package com.otectus.immersivewool.harvest;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

/**
 * Death-drop conversion (spec 10, "Death drops"). Its JSON condition narrows it to candidate entities; the code then
 * requires a real death context (a damage source) and that the table being rolled is the entity's own loot table, so
 * chests, fishing, gifts, block drops and nested tables are never touched. Only wool the loot computation already
 * produced is converted: meat, hides, looting results and other mods' drops pass through unchanged.
 */
public class FleeceLootModifier extends LootModifier {
    public static final Supplier<Codec<FleeceLootModifier>> CODEC = Suppliers.memoize(() ->
            RecordCodecBuilder.create(inst -> codecStart(inst).apply(inst, FleeceLootModifier::new)));

    public FleeceLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        Entity entity = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (!(entity instanceof LivingEntity living) || !context.hasParam(LootContextParams.DAMAGE_SOURCE)) return generatedLoot;
        if (!context.getQueriedLootTableId().equals(living.getLootTable())) return generatedLoot;
        HarvestConversion.Result result = HarvestConversion.convert(new HarvestContext(entity, HarvestPath.DEATH_LOOT, null), generatedLoot);
        return result.changed() ? new ObjectArrayList<>(result.drops()) : generatedLoot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
