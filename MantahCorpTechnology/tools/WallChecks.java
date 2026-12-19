package com.mantahcorp.technology.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Run with assertions enabled on the development classpath. */
public class WallChecks {
    public static void main(String[] args) {
        int cases = 0;
        for (var face : Direction.Plane.HORIZONTAL) {
            for (int w=1;w<=10;w++) for (int h=1;h<=10;h++) {
                for (int x=0;x<w;x++) for (int y=0;y<h;y++) {
                    int l=-x, t=-y, r=w-x, b=h-y;
                    var wall = MonitorWall.measure(BlockPos.ZERO,face,
                            (i,j)-> i>=l && i<r && j>=t && j<b);
                    assert wall.width()==w && wall.height()==h;
                    assert wall.origin().relative(wall.right(),x).below(y).equals(BlockPos.ZERO);
                    cases++;
                }
            }
            assert MonitorWall.measure(BlockPos.ZERO,face,(x,y)->x>=0 && x<=10 && y==0)==null;
            assert MonitorWall.measure(BlockPos.ZERO,face,(x,y)->y>=0 && y<=10 && x==0)==null;
            assert MonitorWall.measure(BlockPos.ZERO,face,(x,y)->x>=0 && x<3 && y>=0 && y<3 && (x!=1 || y!=1))==null;
            assert MonitorWall.measure(BlockPos.ZERO,face,(x,y)->x>=0 && x<3 && y>=0 && y<2 || x==1 && y==2)==null;
        }
        System.out.println(cases+" anchors passed, oversized and irregular walls rejected");
    }
}
