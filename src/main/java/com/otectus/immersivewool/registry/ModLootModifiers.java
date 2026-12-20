package com.otectus.immersivewool.registry;

import com.mojang.serialization.Codec;
import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.harvest.FleeceLootModifier;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModLootModifiers {
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ImmersiveWool.MOD_ID);

    public static final RegistryObject<Codec<FleeceLootModifier>> FLEECE_FROM_SOURCES =
            LOOT_MODIFIERS.register("fleece_from_sources", FleeceLootModifier.CODEC);

    private ModLootModifiers() {}
}
