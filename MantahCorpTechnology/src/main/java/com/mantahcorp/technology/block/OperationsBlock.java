package com.mantahcorp.technology.block;

import com.mantahcorp.technology.data.ConsoleLinks;
import com.mantahcorp.technology.item.ModItems;
import com.mantahcorp.technology.network.OpenStation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;

public class OperationsBlock extends Block {
    public OperationsBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (state.is(ModBlocks.KEYBOARD.get())) return box(0,0,0,16,3,16);
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.X
                ? box(4,0,0,12,16,16) : box(0,0,4,16,16,12);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                       Player player, BlockHitResult hit) {
        if (player.isHolding(ModItems.LINKER.get())) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && player instanceof ServerPlayer operator) {
            boolean keyboard = state.is(ModBlocks.KEYBOARD.get());
            if (!keyboard || ConsoleLinks.get(server).valid(server, pos, operator)) {
                PacketDistributor.sendToPlayer(operator, new OpenStation(pos, keyboard, keyboard ? ConsoleLinks.get(server).monitor(pos) : pos));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && level instanceof ServerLevel server) ConsoleLinks.get(server).remove(pos);
        super.onRemove(state,level,pos,replacement,moving);
    }
}
