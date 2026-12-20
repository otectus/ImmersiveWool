package com.otectus.immersivewool.block;

import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A bench with a side wheel and an upright distaff. */
public class SpinningWheelBlock extends StationBlock {
    public SpinningWheelBlock(Properties properties) {
        super(properties, Block.box(1, 0, 3, 15, 15, 13), Block.box(3, 0, 1, 13, 15, 15));
    }

    @Override
    protected BlockEntityType<? extends StationBlockEntity> type() {
        return ModBlockEntities.SPINNING_WHEEL.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SpinningWheelBlockEntity(pos, state);
    }
}
