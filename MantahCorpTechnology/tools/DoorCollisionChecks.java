package com.mantahcorp.technology.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.fml.loading.LoadingModList;

import java.util.List;
import java.util.Map;

/** Checks the actual collision shapes on the development classpath with java -ea. */
public final class DoorCollisionChecks {
    public static void main(String[] args) {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ((MappedRegistry<?>) BuiltInRegistries.BLOCK).unfreeze();
        int checks = 0;
        for (int[] size : new int[][] {{2, 3}, {4, 4}, {4, 3}}) {
            int width = size[0], height = size[1];
            var door = new SecurityDoorBlock(BlockBehaviour.Properties.of(), width, height);
            var columnProperty = (IntegerProperty) door.getStateDefinition().getProperty("column");
            var rowProperty = (IntegerProperty) door.getStateDefinition().getProperty("row");
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (int step = 0; step <= SecurityDoorBlock.OPEN; step++) {
                    for (int row = 0; row < height; row++) {
                        double covered = 0;
                        for (int column = 0; column < width; column++) {
                            var state = door.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                                    .setValue(SecurityDoorBlock.TRAVEL, step).setValue(columnProperty, column)
                                    .setValue(rowProperty, row);
                            var collision = door.getCollisionShape(state, null, BlockPos.ZERO, CollisionContext.empty());
                            if (!collision.isEmpty()) {
                                AABB bounds = collision.bounds();
                                Direction.Axis depth = facing.getAxis();
                                Direction.Axis across = facing.getClockWise().getAxis();
                                assert bounds.min(depth) == 0.375 && bounds.max(depth) == 0.625;
                                assert bounds.minY == 0 && bounds.maxY == 1;
                                double min = bounds.min(across);
                                double max = bounds.max(across);
                                Direction.AxisDirection signed = facing.getClockWise().getAxisDirection();
                                double left = column + (signed == Direction.AxisDirection.POSITIVE ? min : 1 - max);
                                double right = column + (signed == Direction.AxisDirection.POSITIVE ? max : 1 - min);
                                double leftEdge = width / 2.0 * (1 - step / 8.0);
                                assert right <= leftEdge || left >= width - leftEdge : bounds;
                                covered += right - left;
                            }
                            checks++;
                        }
                        assert covered == width * (1 - step / 8.0);
                    }
                }
            }
        }
        System.out.println("Passed " + checks + " collision cases across door sizes, rotations and travel steps.");
    }

    private DoorCollisionChecks() {}
}
