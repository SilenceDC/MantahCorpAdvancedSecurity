package com.mantahcorp.technology.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.function.BiPredicate;

/** The anchor is the upper left panel as viewed from the front. */
public record MonitorWall(BlockPos origin, Direction facing, int width, int height) {
    public static final int LIMIT = 10;

    public Direction right() { return facing.getCounterClockWise(); }

    public Vec3 center() {
        return origin.getCenter().add(Vec3.atLowerCornerOf(right().getNormal()).scale((width-1)*0.5))
                .add(0, -(height-1)*0.5, 0)
                .add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.135));
    }

    public static MonitorWall find(Level level, BlockPos panel) {
        if (!level.hasChunkAt(panel)) return null;
        var state = level.getBlockState(panel);
        if (!state.is(ModBlocks.MONITOR.get())) return null;
        Direction face = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction right = face.getCounterClockWise();
        return measure(panel, face, (x,y) -> {
            BlockPos p = panel.relative(right,x).below(y);
            return level.hasChunkAt(p) && level.getBlockState(p) == state;
        });
    }

    /** Bounded scan. Reject holes, protrusions and oversize walls even when linked at a corner. */
    static MonitorWall measure(BlockPos panel, Direction face, BiPredicate<Integer,Integer> has) {
        int l=0, r=0, t=0, b=0;
        while (l > -LIMIT && has.test(l-1,0)) l--;
        while (r < LIMIT && has.test(r+1,0)) r++;
        while (t > -LIMIT && has.test(0,t-1)) t--;
        while (b < LIMIT && has.test(0,b+1)) b++;
        if (r-l >= LIMIT || b-t >= LIMIT) return null;
        for (int x=l;x<=r;x++) {
            if (has.test(x,t-1) || has.test(x,b+1)) return null;
            for (int y=t;y<=b;y++) if (!has.test(x,y)) return null;
        }
        for (int y=t;y<=b;y++) if (has.test(l-1,y) || has.test(r+1,y)) return null;
        return new MonitorWall(panel.relative(face.getCounterClockWise(),l).below(t),face,r-l+1,b-t+1);
    }
}
