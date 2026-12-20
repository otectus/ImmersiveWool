package com.otectus.immersivewool.registry;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.block.DryingRackBlock;
import com.otectus.immersivewool.block.SpinningWheelBlock;
import com.otectus.immersivewool.block.WashTubBlock;
import com.otectus.immersivewool.block.WeaversLoomBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ImmersiveWool.MOD_ID);

    public static final RegistryObject<WashTubBlock> WASH_TUB = BLOCKS.register("wash_tub", () -> new WashTubBlock(wood()));
    public static final RegistryObject<DryingRackBlock> DRYING_RACK = BLOCKS.register("drying_rack", () -> new DryingRackBlock(wood()));
    public static final RegistryObject<SpinningWheelBlock> SPINNING_WHEEL = BLOCKS.register("spinning_wheel", () -> new SpinningWheelBlock(wood()));
    public static final RegistryObject<WeaversLoomBlock> WEAVERS_LOOM = BLOCKS.register("weavers_loom", () -> new WeaversLoomBlock(wood()));

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS)
                .strength(2.0F, 3.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava();
    }

    private ModBlocks() {}
}
