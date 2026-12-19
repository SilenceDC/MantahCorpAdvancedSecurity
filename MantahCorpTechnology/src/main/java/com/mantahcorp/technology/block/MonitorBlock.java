package com.mantahcorp.technology.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class MonitorBlock extends OperationsBlock implements EntityBlock {
    public MonitorBlock(Properties properties) { super(properties); }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Panel(pos, state);
    }

    public static final class Panel extends BlockEntity {
        public Panel(BlockPos pos, BlockState state) {
            super(ModBlocks.PANEL_ENTITY.get(),pos,state);
        }
    }
}
