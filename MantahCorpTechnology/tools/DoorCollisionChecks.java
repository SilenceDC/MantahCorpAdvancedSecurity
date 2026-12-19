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
        checkModularDoors();
    }

    private static void checkModularDoors() {
        assert ModularDoorBlock.validSize(20, 20);
        assert ModularDoorBlock.validSize(5, 11);
        assert !ModularDoorBlock.validSize(21, 20);
        assert !ModularDoorBlock.validSize(20, 21);
        assert !ModularDoorBlock.validSize(1, 4);
        var door = new ModularDoorBlock(BlockBehaviour.Properties.of());
        int checks = 0;
        for (int width = 2; width <= ModularDoorBlock.MAX_SIZE; width++) {
            int split = (width + 1) / 2;
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (int step = 0; step <= ModularDoorBlock.OPEN; step++) {
                    double[] occupied = new double[2];
                    for (int column = 0; column < width; column++) {
                        boolean right = column >= split;
                        int fill = ModularDoorBlock.fillAt(width, column, step);
                        assert fill >= 0 && fill <= 16;
                        if (step > 0) assert fill <= ModularDoorBlock.fillAt(width, column, step - 1);
                        var state = door.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                                .setValue(ModularDoorBlock.FILL, fill).setValue(ModularDoorBlock.RIGHT, right);
                        var collision = door.getCollisionShape(state, null, BlockPos.ZERO, CollisionContext.empty());
                        assert collision.isEmpty() == (fill == 0);
                        if (!collision.isEmpty()) {
                            AABB bounds = collision.bounds();
                            Direction across = facing.getClockWise();
                            double min = bounds.min(across.getAxis());
                            double max = bounds.max(across.getAxis());
                            boolean positive = across.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                            double leftEdge = column + (positive ? min : 1 - max);
                            double rightEdge = column + (positive ? max : 1 - min);
                            double leftLength = (split * 16 * (ModularDoorBlock.OPEN - step)
                                    / ModularDoorBlock.OPEN) / 16.0;
                            double rightLength = ((width - split) * 16 * (ModularDoorBlock.OPEN - step)
                                    / ModularDoorBlock.OPEN) / 16.0;
                            assert (right ? leftEdge >= width - rightLength : rightEdge <= leftLength) : bounds;
                            assert bounds.min(facing.getAxis()) == 0.375 && bounds.max(facing.getAxis()) == 0.625;
                            assert bounds.minY == 0 && bounds.maxY == 1;
                            occupied[right ? 1 : 0] += rightEdge - leftEdge;
                        }
                        checks++;
                    }
                    for (int side = 0; side < 2; side++) {
                        int length = side == 0 ? split : width - split;
                        double expected = (length * 16 * (ModularDoorBlock.OPEN - step)
                                / ModularDoorBlock.OPEN) / 16.0;
                        assert occupied[side] == expected;
                    }
                }
            }
        }
        System.out.println("Passed " + checks + " custom collision cases for every supported width and facing.");
    }

    private DoorCollisionChecks() {}
}
