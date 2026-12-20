package com.otectus.immersivewool.block;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A low, wide tub of staves: the low silhouette in a workshop row. */
public class WashTubBlock extends StationBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 2, 15),
            Block.box(1, 2, 1, 15, 9, 2), Block.box(1, 2, 14, 15, 9, 15), Block.box(1, 2, 2, 2, 9, 14), Block.box(14, 2, 2, 15, 9, 14));

    public WashTubBlock(Properties properties) {
        super(properties, SHAPE, SHAPE);
    }

    @Override
    protected BlockEntityType<? extends StationBlockEntity> type() {
        return ModBlockEntities.WASH_TUB.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WashTubBlockEntity(pos, state);
    }
}
