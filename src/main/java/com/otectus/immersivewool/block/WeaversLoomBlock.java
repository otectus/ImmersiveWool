package com.otectus.immersivewool.block;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A frame loom with vertical warp threads. A new block: the vanilla loom is never replaced or intercepted. */
public class WeaversLoomBlock extends StationBlock {
    public WeaversLoomBlock(Properties properties) {
        super(properties, Block.box(0, 0, 2, 16, 16, 14), Block.box(2, 0, 0, 14, 16, 16));
    }

    @Override
    protected BlockEntityType<? extends StationBlockEntity> type() {
        return ModBlockEntities.WEAVERS_LOOM.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WeaversLoomBlockEntity(pos, state);
    }
}
