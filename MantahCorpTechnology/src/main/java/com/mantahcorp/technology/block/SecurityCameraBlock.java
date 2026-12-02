package com.mantahcorp.technology.block;

import com.mantahcorp.technology.client.SecurityCameraScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class SecurityCameraBlock extends Block {
    public SecurityCameraBlock(Properties properties) { super(properties); }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                             Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new SecurityCameraScreen(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
