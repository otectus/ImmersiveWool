package com.otectus.immersivewool.registry;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ImmersiveWool.MOD_ID);

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<WashTubBlockEntity>> WASH_TUB = BLOCK_ENTITIES.register("wash_tub",
            () -> BlockEntityType.Builder.of(WashTubBlockEntity::new, ModBlocks.WASH_TUB.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<DryingRackBlockEntity>> DRYING_RACK = BLOCK_ENTITIES.register("drying_rack",
            () -> BlockEntityType.Builder.of(DryingRackBlockEntity::new, ModBlocks.DRYING_RACK.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<SpinningWheelBlockEntity>> SPINNING_WHEEL = BLOCK_ENTITIES.register("spinning_wheel",
            () -> BlockEntityType.Builder.of(SpinningWheelBlockEntity::new, ModBlocks.SPINNING_WHEEL.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<WeaversLoomBlockEntity>> WEAVERS_LOOM = BLOCK_ENTITIES.register("weavers_loom",
            () -> BlockEntityType.Builder.of(WeaversLoomBlockEntity::new, ModBlocks.WEAVERS_LOOM.get()).build(null));

    private ModBlockEntities() {}
}
