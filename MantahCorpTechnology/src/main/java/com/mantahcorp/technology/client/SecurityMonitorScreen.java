package com.mantahcorp.technology.client;

import com.mantahcorp.technology.block.ModBlocks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

/** Monitor console: discovers the local 8x8 monitor array and connected camera nodes. All scans are bounded to the monitor footprint. */
public final class SecurityMonitorScreen extends ResponsiveSecurityScreen {
    private static final int W=520,H=320;
    private final BlockPos monitorPos;
    private final List<BlockPos> cameras=new ArrayList<>();
    private final List<BlockPos> monitors=new ArrayList<>();
    private int left,top;
    public SecurityMonitorScreen(BlockPos pos){super(Component.literal("Mantah Corp // Security Monitor"));monitorPos=pos.immutable();}
    @Override protected void init(){
        setupResponsiveLayout(W,H);left=0;top=0;
        scanNetwork();
        addRenderableWidget(Button.builder(Component.literal("RESCAN NETWORK"),b->rebuildWidgets())
                .bounds(left+12,top+282,130,22).build());
        addRenderableWidget(Button.builder(Component.literal("DRONE CONTROL"),b->minecraft.setScreen(new ControlStationScreen(monitorPos)))
                .bounds(left+270,top+282,112,22).build());
        addRenderableWidget(Button.builder(Component.literal("CLOSE"),b->onClose())
                .bounds(left+408,top+282,100,22).build());
        for(int i=0;i<Math.min(cameras.size(),5);i++){
            final BlockPos camera=cameras.get(i);
            addRenderableWidget(Button.builder(Component.literal("OPEN CAMERA "+(i+1)),b->minecraft.setScreen(new SecurityCameraScreen(camera)))
                    .bounds(left+370,top+82+i*34,132,22).build());
        }
    }
    private void scanNetwork(){
        cameras.clear();monitors.clear();
        if(minecraft==null||minecraft.level==null)return;
        // Flood-fill touching monitor blocks; the whole connected array may span at most 8x8.
        List<BlockPos> queue=new ArrayList<>();
        queue.add(monitorPos);
        int minX=monitorPos.getX(),maxX=minX,minZ=monitorPos.getZ(),maxZ=minZ;
        for(int i=0;i<queue.size()&&i<64;i++){
            BlockPos current=queue.get(i);
            if(monitors.contains(current)||!minecraft.level.hasChunkAt(current)
                    ||!minecraft.level.getBlockState(current).is(ModBlocks.SECURITY_MONITOR.get()))continue;
            monitors.add(current.immutable());
            for(BlockPos next:List.of(current.east(),current.west(),current.north(),current.south())){
                int nMinX=Math.min(minX,next.getX()),nMaxX=Math.max(maxX,next.getX());
                int nMinZ=Math.min(minZ,next.getZ()),nMaxZ=Math.max(maxZ,next.getZ());
                if(nMaxX-nMinX>7||nMaxZ-nMinZ>7||queue.contains(next)||monitors.contains(next))continue;
                if(minecraft.level.hasChunkAt(next)&&minecraft.level.getBlockState(next).is(ModBlocks.SECURITY_MONITOR.get())){
                    minX=nMinX;maxX=nMaxX;minZ=nMinZ;maxZ=nMaxZ;queue.add(next);
                }
            }
        }
        if (monitors.isEmpty()) return;
        // Anchor the camera search to the network's minimum X/Z corner so the
        // search remains exactly 8x8 blocks instead of expanding to 15x15.
        minX = monitors.stream().mapToInt(BlockPos::getX).min().orElse(monitorPos.getX());
        minZ = monitors.stream().mapToInt(BlockPos::getZ).min().orElse(monitorPos.getZ());
        maxX = minX + 7;
        maxZ = minZ + 7;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)for(int y=monitorPos.getY()-8;y<=monitorPos.getY()+8;y++){
            BlockPos p=new BlockPos(x,y,z);
            if(minecraft.level.hasChunkAt(p)&&minecraft.level.getBlockState(p).is(ModBlocks.SECURITY_CAMERA.get()))
                cameras.add(p.immutable());
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        beginResponsiveRender(g);
        g.fill(left,top,left+W,top+H,0xF5101820);
        g.fill(left,top,left+W,top+32,0xFF203746);
        g.drawString(font,"MANTAH CORP  //  SECURITY NETWORK CONSOLE",left+12,top+12,0xFFE7F4FA,false);
        g.fill(left+12,top+42,left+508,top+72,0xFF142A35);
        g.drawString(font,"MONITOR NODE: "+monitorPos.toShortString()+"   NETWORK FOOTPRINT: 8 x 8 BLOCKS",left+20,top+53,0xFF8FD3E8,false);
        g.drawString(font,"CONNECTED MONITORS: "+monitors.size(),left+18,top+84,0xFF55D8FF,false);
        g.drawString(font,"CAMERAS IN NETWORK AREA: "+cameras.size(),left+18,top+106,0xFFFFC56E,false);
        g.drawString(font,"CAMERA NODES",left+18,top+139,0xFF8FD3E8,false);
        if(cameras.isEmpty()){
            g.fill(left+16,top+157,left+504,top+246,0xFF1A2228);
            g.drawString(font,"NO CAMERAS DETECTED IN THIS 8 x 8 MONITOR ARRAY",left+28,top+179,0xFFFFC56E,false);
            g.drawString(font,"Use the Security Connector: select this monitor, then click a camera.",left+28,top+201,0xFFB8C6CE,false);
        }else{
            for(int i=0;i<Math.min(cameras.size(),5);i++){
                BlockPos p=cameras.get(i);
                g.fill(left+18,top+157+i*24,left+504,top+179+i*24,0xFF14232D);
                g.drawString(font,"CAM "+(i+1)+"  //  "+p.toShortString(),left+28,top+164+i*24,0xFFE7F4FA,false);
            }
            if(cameras.size()>5)g.drawString(font,"+"+(cameras.size()-5)+" additional camera(s) in this network",left+28,top+257,0xFFB8C6CE,false);
        }
        g.drawString(font,"Camera buttons open each node's detection console.",left+18,top+264,0xFF8499A5,false);
        finishResponsiveRender(g,mx,my,partial);
    }
    @Override public boolean isPauseScreen(){return false;}
}
