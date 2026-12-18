package com.mantahcorp.technology.client;

import com.mantahcorp.technology.item.TrackingTagItem;
import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A local radar that refreshes only while open, once per second. */
public final class TrackingScreen extends Screen {
    private int panelW, panelH;
    private final Screen parent;
    private final List<LivingEntity> tracked = new ArrayList<>();
    private int left;
    private int top;
    private int refreshTicks;
    private boolean fleet;

    public TrackingScreen() { this(null); }
    public TrackingScreen(Screen parent) {
        super(Component.literal("Mantah Corp // Dinosaur Tracking"));
        this.parent = parent;
    }
    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override
    protected void init() {
        panelW = Math.min(484, width-12);
        panelH = Math.min(296, height-12);
        left = (width-panelW)/2;
        top = (height-panelH)/2;
        refreshTargets();
        addRenderableWidget(Button.builder(Component.literal("Refresh"), b -> refreshTargets())
                .bounds(left+10,top+panelH-28,76,20).build(ConsoleButton::new));
        addRenderableWidget(Button.builder(Component.literal(fleet ? "Show collars" : "Show fleet"), b -> {
            fleet = !fleet;
            rebuildWidgets();
        }).bounds(left+90,top+panelH-28,84,20).build(ConsoleButton::new));
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
                .bounds(left+panelW-86,top+panelH-28,76,20).build(ConsoleButton::new));
    }

    private void refreshTargets() {
        tracked.clear();
        if (minecraft == null || minecraft.player == null || minecraft.level == null) return;
        var player = minecraft.player;
        AABB range = new AABB(player.blockPosition()).inflate(96.0D, 64.0D, 96.0D);
        tracked.addAll(minecraft.level.getEntitiesOfClass(LivingEntity.class, range, entity -> {
            if (!entity.isAlive()) return false;
            if (fleet) {
                if (entity instanceof BradEntity brad) return brad.isOwnedBy(player);
                return entity instanceof CaptureDroneEntity drone && player.getUUID().equals(drone.getOwnerUuid());
            }
            if (entity.getCustomName() == null) return false;
            return entity.getCustomName().getString().startsWith(TrackingTagItem.MARKER + "|");
        }));
        tracked.sort(Comparator.comparingDouble(player::distanceToSqr));
        refreshTicks = 20;
    }

    @Override
    public void tick() {
        super.tick();
        if (--refreshTicks <= 0) refreshTargets();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0,0,width,height,0x99000000);
        g.fill(left,top,left+panelW,top+panelH,0xFF0D1922);
        g.fill(left,top,left+panelW,top+27,0xFF203746);
        g.drawString(font,"TRACKING   /   96 m   /   NORTH UP",left+10,top+10,0xFF86E7EE,false);
        int radius = Math.min((panelH-80)/2,(panelW-158)/2);
        int cx=left+radius+11, cy=top+radius+39;
        g.fill(cx-radius,cy-radius,cx+radius,cy+radius,0xFF071118);
        for (int i=-3;i<=3;i++) {
            int d=i*radius/4;
            int color=i==0?0xFF386373:0xFF182F3C;
            g.fill(cx+d,cy-radius,cx+d+1,cy+radius,color);
            g.fill(cx-radius,cy+d,cx+radius,cy+d+1,color);
        }
        g.fill(cx-2,cy-2,cx+3,cy+3,0xFF52E4FA);
        int x=cx+radius+10;
        g.drawString(font,(fleet ? "YOUR FLEET   /   " : "COLLARS   /   ")+tracked.size(),x,top+39,0xFFFFB562,false);
        if (tracked.isEmpty()) g.drawString(font,fleet ? "No owned units in range" : "No tags in range",x,top+60,0xFFB8C6CE,false);
        var player=minecraft.player;
        int row=0;
        for(var e:tracked) {
            if(!e.isAlive() || (!fleet && e.getCustomName()==null)) continue;
            int px=cx+(int)Math.round((e.getX()-player.getX())*radius/96);
            int py=cy+(int)Math.round((e.getZ()-player.getZ())*radius/96);
            if(Math.abs(px-cx)>radius || Math.abs(py-cy)>radius) continue;
            g.fill(px-2,py-2,px+3,py+3,e instanceof BradEntity ? 0xFF71E0B2 : e instanceof CaptureDroneEntity ? 0xFFCEADFF : 0xFFFF9646);
            int y=top+56+row*25;
            if(y+21>top+panelH-30) continue;
            String name = fleet ? e.getName().getString() : TrackingTagItem.displayName(e.getCustomName().getString());
            if (e instanceof BradEntity brad) name += "  " + brad.getBatteryPercent() + "%";
            g.drawString(font,font.plainSubstrByWidth(name,left+panelW-x-6),x,y,0xFFE7F4FA,false);
            g.drawString(font,font.plainSubstrByWidth((int)player.distanceTo(e)+"m   "+e.blockPosition().toShortString(),
                    left+panelW-x-6),x,y+10,0xFF86AABD,false);
            row++;
        }
        g.drawCenteredString(font,"You  /  cyan",left+panelW/2,top+panelH-22,0xFF52E4FA);
    }

    @Override public boolean isPauseScreen() { return false; }
}
