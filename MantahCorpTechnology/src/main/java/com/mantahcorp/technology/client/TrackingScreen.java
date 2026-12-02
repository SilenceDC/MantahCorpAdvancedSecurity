package com.mantahcorp.technology.client;

import com.mantahcorp.technology.item.TrackingTagItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Interactive local radar: clicking a contact selects it and exposes its identity and deployment action. */
public final class TrackingScreen extends Screen {
    private static final int W=520,H=320, MAP_X=18,MAP_Y=66,MAP_W=222,MAP_H=184;
    private final List<LivingEntity> tracked=new ArrayList<>();
    private int left,top,refreshTicks;
    private UUID selectedId;
    public TrackingScreen(){super(Component.literal("Mantah Corp // Dinosaur Tracking"));}
    @Override protected void init(){
        left=Math.max(8,(width-W)/2); top=Math.max(8,(height-H)/2);
        refreshTargets();
        addRenderableWidget(Button.builder(Component.literal("REFRESH"),b->refreshTargets()).bounds(left+12,top+282,92,22).build());
        addRenderableWidget(Button.builder(Component.literal("DEPLOY 4 DRONES"),b->{
            LivingEntity target=selectedEntity();
            if(target!=null&&minecraft!=null&&minecraft.player!=null)
                minecraft.player.connection.sendCommand("mctech deploy "+target.getId());
        }).bounds(left+270,top+282,132,22).build());
        addRenderableWidget(Button.builder(Component.literal("BACK TO TABLET"),b->minecraft.setScreen(new CommandTabletScreen()))
                .bounds(left+408,top+282,100,22).build());
    }
    private void refreshTargets(){
        tracked.clear();
        if(minecraft==null||minecraft.player==null||minecraft.level==null)return;
        var player=minecraft.player;
        AABB range=new AABB(player.blockPosition()).inflate(96.0D,64.0D,96.0D);
        tracked.addAll(minecraft.level.getEntitiesOfClass(LivingEntity.class,range,e->e.isAlive()
                &&e.getCustomName()!=null&&e.getCustomName().getString().startsWith(TrackingTagItem.MARKER+"|")));
        tracked.sort(Comparator.comparingDouble(player::distanceToSqr));
        if(selectedId!=null&&tracked.stream().noneMatch(e->e.getUUID().equals(selectedId)))selectedId=null;
        refreshTicks=20;
    }
    private LivingEntity selectedEntity(){
        if(selectedId==null)return null;
        for(LivingEntity e:tracked)if(e.getUUID().equals(selectedId))return e;
        return null;
    }
    private int mapX(LivingEntity e){return left+MAP_X+MAP_W/2+(int)Math.round((e.getX()-minecraft.player.getX())/96.0D*(MAP_W/2-8));}
    private int mapY(LivingEntity e){return top+MAP_Y+MAP_H/2+(int)Math.round((e.getZ()-minecraft.player.getZ())/96.0D*(MAP_H/2-8));}
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0&&x>=left+MAP_X&&x<=left+MAP_X+MAP_W&&y>=top+MAP_Y&&y<=top+MAP_Y+MAP_H&&minecraft!=null&&minecraft.player!=null){
            LivingEntity closest=null;double best=11*11;
            for(LivingEntity e:tracked){double dx=mapX(e)-x,dy=mapY(e)-y,d=dx*dx+dy*dy;if(d<best){best=d;closest=e;}}
            if(closest!=null){selectedId=closest.getUUID();return true;}
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public void tick(){super.tick();if(--refreshTicks<=0)refreshTargets();}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);
        g.fill(left,top,left+W,top+H,0xF5101820);
        g.fill(left,top,left+W,top+32,0xFF203746);
        g.drawString(font,"MANTAH CORP  //  INTERACTIVE DINOSAUR RADAR",left+12,top+12,0xFFE7F4FA,false);
        g.drawString(font,"Click an orange contact on the radar to select it.",left+18,top+44,0xFFFFC56E,false);
        int x=left+MAP_X,y=top+MAP_Y;
        g.fill(x,y,x+MAP_W,y+MAP_H,0xFF071018);
        g.fill(x+MAP_W/2-1,y,x+MAP_W/2+1,y+MAP_H,0xFF294252);
        g.fill(x,y+MAP_H/2-1,x+MAP_W,y+MAP_H/2+1,0xFF294252);
        g.fill(x+MAP_W/4,y,x+MAP_W/4+1,y+MAP_H,0xFF1B303C);
        g.fill(x+MAP_W*3/4,y,x+MAP_W*3/4+1,y+MAP_H,0xFF1B303C);
        g.fill(x,y+MAP_H/4,x+MAP_W,y+MAP_H/4+1,0xFF1B303C);
        g.fill(x,y+MAP_H*3/4,x+MAP_W,y+MAP_H*3/4+1,0xFF1B303C);
        g.fill(x+MAP_W/2-3,y+MAP_H/2-3,x+MAP_W/2+4,y+MAP_H/2+4,0xFF55D8FF);
        if(minecraft!=null&&minecraft.player!=null){
            for(LivingEntity e:tracked){
                int px=mapX(e),py=mapY(e);
                if(px<x+4||px>x+MAP_W-4||py<y+4||py>y+MAP_H-4)continue;
                boolean selected=e.getUUID().equals(selectedId);
                if(selected)g.fill(px-6,py-6,px+7,py+7,0xFFFFFF55);
                g.fill(px-2,py-2,px+3,py+3,selected?0xFFFFF06A:0xFFFF8138);
            }
        }
        g.fill(left+252,top+66,left+508,top+250,0xFF101F29);
        g.drawString(font,"TRACKED CONTACTS ("+tracked.size()+")",left+264,top+76,0xFF8FD3E8,false);
        LivingEntity selected=selectedEntity();
        if(selected!=null){
            String name=TrackingTagItem.displayName(selected.getCustomName().getString());
            g.drawString(font,"SELECTED DINOSAUR",left+264,top+102,0xFFFFC56E,false);
            g.drawString(font,font.plainSubstrByWidth(name,230),left+264,top+121,0xFFE7F4FA,false);
            g.drawString(font,"ENTITY ID: "+selected.getId(),left+264,top+143,0xFFB8C6CE,false);
            g.drawString(font,"POSITION: "+selected.blockPosition().toShortString(),left+264,top+161,0xFFB8C6CE,false);
            g.drawString(font,"DISTANCE: "+(int)Math.sqrt(minecraft.player.distanceToSqr(selected))+" blocks",left+264,top+179,0xFFB8C6CE,false);
            g.drawString(font,"Use DEPLOY 4 DRONES to assign a squad.",left+264,top+211,0xFF8FD3E8,false);
        }else{
            g.drawString(font,"No contact selected",left+264,top+112,0xFFFFC56E,false);
            g.drawString(font,"Click a marker on the radar.",left+264,top+132,0xFFB8C6CE,false);
            g.drawString(font,"Orange = tracked dinosaur",left+264,top+174,0xFFFF8138,false);
            g.drawString(font,"Blue = your position",left+264,top+192,0xFF55D8FF,false);
        }
        super.render(g,mx,my,partial);
    }
    @Override public boolean isPauseScreen(){return false;}
}
