package com.mantahcorp.technology.client;

import com.mantahcorp.technology.block.MonitorBlock;
import com.mantahcorp.technology.block.MonitorWall;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/** A single draw surface at the top left of each wall, including across chunk boundaries. */
public final class MonitorRenderer implements BlockEntityRenderer<MonitorBlock.Panel> {
    static final int W=256, H=158, CYAN=0xFF66EBED, WHITE=0xFFE2F6FC, DIM=0xFF86ABBD, AMBER=0xFFFFBC61;
    static float scale(MonitorWall wall) {
        return Math.min((wall.width()-.06f)/W, (wall.height()-.06f)/H);
    }

    @Override public AABB getRenderBoundingBox(MonitorBlock.Panel panel) {
        return new AABB(panel.getBlockPos()).inflate(MonitorWall.LIMIT);
    }

    @Override public void render(MonitorBlock.Panel panel, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light, int overlay) {
        var level = panel.getLevel();
        var pos = panel.getBlockPos();
        var state = panel.getBlockState();
        Direction face = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (level == null || level.getBlockState(pos.above()) == state
                || level.getBlockState(pos.relative(face.getClockWise())) == state) return;
        MonitorWall wall = MonitorWall.find(level,pos);
        if (wall == null || !wall.origin().equals(pos)) return;
        var mc = Minecraft.getInstance();
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        var center = wall.center();
        if ((eye.x-center.x)*face.getStepX()+(eye.z-center.z)*face.getStepZ() <= 0) return;
        var right = wall.right();
        float s = scale(wall);
        Matrix4f matrix = new Matrix4f(stack.last().pose())
                .translate((float)(center.x-pos.getX()),(float)(center.y-pos.getY()),(float)(center.z-pos.getZ()))
                .mul(new Matrix4f(right.getStepX(),0,right.getStepZ(),0, 0,-1,0,0,
                        -face.getStepX(),0,-face.getStepZ(),0, 0,0,0,1))
                .scale(s,s,s).translate(-W/2f,-H/2f,0);
        Canvas canvas = new Canvas(matrix,buffers);
        int dx = (int)((wall.width()-.02)/s-W)/2, dy = (int)((wall.height()-.02)/s-H)/2;
        canvas.box(-dx,-dy,W+2*dx,H+2*dy,0xFF07121C,0);
        canvas.box(-dx,-dy,W+2*dx,2,CYAN,1);
        canvas.box(0,0,W,20,0xFF123446,1);
        canvas.text("MANTAH  /  OPERATIONS",6,6,WHITE);
        if (mc.screen instanceof StationScreen session && session.wall.equals(wall)) {
            Matrix4f clip = new Matrix4f(RenderSystem.getProjectionMatrix())
                    .mul(RenderSystem.getModelViewMatrix()).mul(matrix);
            session.draw(canvas,clip);
        } else {
            canvas.text("STANDBY",201,6,CYAN);
            canvas.text("FIELD NETWORK",8,35,DIM);
            canvas.text("BRAD   /   CONTAINMENT   /   CLIMATE",8,53,WHITE);
            canvas.text("DISPLAY  "+wall.width()+" x "+wall.height(),8,82,CYAN);
            canvas.text("Link a keyboard to take control",8,105,WHITE);
            canvas.box(7,129,W-14,1,0xFF236076,1);
            canvas.text("RIGHT CLICK  /  TRACKING MAP",8,139,DIM);
        }
    }

    record Canvas(Matrix4f matrix, MultiBufferSource buffers) {
        void box(int x,int y,int w,int h,int color,int layer) {
            var out = buffers.getBuffer(RenderType.textBackground());
            float z = -layer*.13f;
            out.addVertex(matrix,x,y,z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
            out.addVertex(matrix,x,y+h,z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
            out.addVertex(matrix,x+w,y+h,z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
            out.addVertex(matrix,x+w,y,z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        }
        void text(String label,int x,int y,int color) {
            Minecraft.getInstance().font.drawInBatch(label,x,y,color,false,
                    new Matrix4f(matrix).translate(0,0,-.55f),buffers,Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
        }
    }
}
