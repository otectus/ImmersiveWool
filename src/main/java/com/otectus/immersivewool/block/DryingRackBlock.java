package com.otectus.immersivewool.block;

import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** An upright drying frame with four horizontal lanes: the tall, open silhouette. */
public class DryingRackBlock extends StationBlock {
    public DryingRackBlock(Properties properties) {
        super(properties, Block.box(0, 0, 5, 16, 16, 11), Block.box(5, 0, 0, 11, 16, 16));
    }

    @Override
    protected BlockEntityType<? extends StationBlockEntity> type() {
        return ModBlockEntities.DRYING_RACK.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DryingRackBlockEntity(pos, state);
    }
}
