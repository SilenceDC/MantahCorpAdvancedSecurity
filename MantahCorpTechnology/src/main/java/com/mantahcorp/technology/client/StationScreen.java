package com.mantahcorp.technology.client;

import com.mantahcorp.technology.StationOrders;
import com.mantahcorp.technology.network.OpenStation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public final class StationScreen extends Screen {
    private final BlockPos keyboard;
    private int x,y,w,slot;

    public static void open(OpenStation packet) {
        Minecraft.getInstance().setScreen(packet.keyboard() ? new StationScreen(packet.pos()) : new TrackingScreen());
    }

    private StationScreen(BlockPos pos) {
        super(Component.literal("MC / Dispatch"));
        keyboard = pos;
    }

    private String prefix() {
        return "station "+keyboard.getX()+" "+keyboard.getY()+" "+keyboard.getZ()+" "+slot+" ";
    }

    private void order(String action) {
        minecraft.player.connection.sendCommand("mctech "+prefix()+action+" 0");
        onClose();
    }

    private void target(String action, String label) {
        minecraft.setScreen(new DinosaurSelectionScreen(this,StationOrders.SQUADS.get(slot)+" / "+label,prefix()+action));
    }

    private void key(String label, int col, int columns, int row, Runnable action) {
        int step=(w-16)/columns;
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x+9+col*step,y+row,step-3,20).build(ConsoleButton::new));
    }

    @Override protected void init() {
        w=Math.min(392,width-12);
        x=(width-w)/2;
        y=(height-224)/2;
        for(int i=0;i<StationOrders.SQUADS.size();i++) {
            int n=i;
            key((n==slot?"» ":"")+StationOrders.SQUADS.get(i),n,3,33,()->{slot=n;rebuildWidgets();});
        }
        key("Launch BRAD",0,2,75,()->order("launch"));
        key("Tranq dinosaur",1,2,75,()->target("tranq","BRAD TRANQ"));
        key("Follow",0,2,98,()->order("follow"));
        key("Hold",1,2,98,()->order("hold"));
        key("Capture",0,3,140,()->target("capture","CAPTURE"));
        key("Sedative gas",1,3,140,()->target("gas","GAS FLIGHT"));
        key("Release",2,3,140,()->order("release"));
        key("Radar",0,3,172,()->minecraft.setScreen(new TrackingScreen(this)));
        key("Climate",1,3,172,()->minecraft.setScreen(new ClimateControlScreen(this)));
        key("Exit",2,3,172,this::onClose);
    }

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial) {
        g.fill(0,0,width,height,0x99000000);
        g.fill(x,y,x+w,y+224,0xFF0D1922);
        g.fill(x,y,x+w,y+26,0xFF203746);
        g.fill(x,y,x+3,y+26,0xFF48DDC8);
        g.drawString(font,"MC   /   SQUAD DISPATCH",x+10,y+9,0xFFE7F4FA,false);
        g.drawString(font,"LINKED",x+w-52,y+9,0xFF48DDC8,false);
        g.drawString(font,"01    GROUND   /   BRAD",x+10,y+62,0xFF86E7EE,false);
        g.drawString(font,"02    AIR   /   FOUR DRONES",x+10,y+127,0xFF86E7EE,false);
        g.drawString(font,"Survival launch uses one BRAD beacon",x+10,y+202,0xFFFFC56E,false);
    }

    @Override public boolean isPauseScreen() { return false; }
}
