package com.mantahcorp.technology.block;

import com.mantahcorp.technology.client.SecurityMonitorScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class SecurityMonitorBlock extends Block {
    public SecurityMonitorBlock(Properties properties) { super(properties); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new SecurityMonitorScreen(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
