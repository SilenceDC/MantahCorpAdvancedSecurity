package com.mantahcorp.technology.client;

import com.mantahcorp.technology.entity.BradEntity;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;

public final class CommandTabletScreen extends Screen {
    private final List<BradEntity> brads = new ArrayList<>();
    private int selectedId = -1;
    private int selectedWaypoint = 0;
    private int panelW;
    private int panelH;
    private int left;
    private int top;
    private EditBox routeName;
    private boolean patrol;
    private int page;
    private int lastRouteCount;

    public CommandTabletScreen() { super(Component.literal("Mantah Corp Command Tablet")); }

    private void button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(left+x, top+y, w, 20).build(ConsoleButton::new));
    }

    private String unitLabel() {
        BradEntity brad = selectedBrad();
        return brad == null ? "All owned BRADs   /   " + brads.size() + " nearby" :
                brad.unitName() + " #" + selectedId + "   /   " + brad.getOrderName() + "   /   " + brad.getBatteryPercent() + "%";
    }

    private void cycle(int delta) {
        int index = brads.indexOf(selectedBrad()) + 1;
        int next = Math.floorMod(index + delta, brads.size()+1);
        selectedId = next == 0 ? -1 : brads.get(next-1).getId();
        selectedWaypoint = page = 0;
        rebuild();
    }

    @Override protected void init() {
        panelW = Math.min(410, width-12);
        panelH = 222;
        left = (width-panelW)/2;
        top = (height-panelH)/2;
        refreshBrads();
        if (selectedBrad() == null) selectedId = -1;
        BradEntity unit = selectedBrad();
        lastRouteCount = unit == null ? -1 : unit.getPatrolWaypointCount();
        button("×",panelW-27,4,20,this::onClose);
        if (patrol && unit != null) {
            routeName = new EditBox(font,left+11,top+34,panelW-22,18,Component.literal("Patrol name"));
            routeName.setMaxLength(32);
            routeName.setValue(unit.getPatrolName());
            addRenderableWidget(routeName);
            List<BlockPos> points = unit.getPatrolWaypoints();
            page = Math.min(page, Math.max(0, (points.size()-1)/4));
            for (int i=0; i<4 && page*4+i<points.size(); i++) {
                int n = page*4+i;
                button((selectedWaypoint==n ? "» " : "") + (n+1) + "   /   " + points.get(n).toShortString(),
                        10,57+i*21,panelW-20, () -> {selectedWaypoint=n; rebuild();});
            }
            int col=(panelW-20)/5;
            button("Add",10,145,col-2,this::addWaypoint);
            button("Remove",10+col,145,col-2,()->run("remove "+selectedId+" "+selectedWaypoint));
            button("Up",10+col*2,145,col-2,()->moveWaypoint(-1));
            button("Down",10+col*3,145,col-2,()->moveWaypoint(1));
            button("Clear",10+col*4,145,col-2,()->run("clear "+selectedId));
            button("Save name",10,168,75,()->run("rename "+selectedId+" "+StringArgumentType.escapeIfRequired(routeName.getValue())));
            button("Start patrol",88,168,88,()->run("patrol "+selectedId));
            if (page>0) button("<",panelW-75,168,30,()->{page--;rebuild();});
            if ((page+1)*4<points.size()) button(">",panelW-42,168,30,()->{page++;rebuild();});
            button("Back to operations",10,193,panelW-20,()->{patrol=false;rebuild();});
            return;
        }
        patrol=false;
        button("<",10,34,24,()->cycle(-1));
        button(unitLabel(),37,34,panelW-74,()->cycle(1));
        button(">",panelW-34,34,24,()->cycle(1));
        int half=(panelW-22)/2;
        button("Tranq dinosaur",10,74,half-1,()->minecraft.setScreen(
                new DinosaurSelectionScreen(this, "BRAD   /   TRANQUILIZE", "tranq "+selectedId)));
        button("Deploy drones",12+half,74,half-1,()->minecraft.setScreen(
                new DinosaurSelectionScreen(this, "DRONES   /   CONTAINMENT", "deploy")));
        button("Tracking map",10,97,half-1,()->minecraft.setScreen(new TrackingScreen(this)));
        button("Dome climate",12+half,97,half-1,()->minecraft.setScreen(new ClimateControlScreen(this)));
        int q=(panelW-20)/4;
        String[] labels={"Follow","Hold","Dock","Recall"};
        String[] commands={"follow","hold","returndock","recall"};
        for(int i=0;i<4;i++){
            String order=commands[i];
            button(labels[i],10+i*q,137,q-2,()->run(order+" "+selectedId));
        }
        button("Edit patrol",10,160,half-1,()->{
            if (selectedId<0 && !brads.isEmpty()) selectedId=brads.getFirst().getId();
            patrol=true;
            rebuild();
        });
        button("Refresh units",12+half,160,half-1,this::rebuild);
        button("Move drones",10,191,half-1,this::sendDronesToAimedBlock);
        button("Recall drones",12+half,191,half-1,()->run("recalldrones"));
    }

    private void refreshBrads() {
        brads.clear();
        if (this.minecraft == null || this.minecraft.player == null) return;
        brads.addAll(this.minecraft.player.level().getEntitiesOfClass(BradEntity.class,
                this.minecraft.player.getBoundingBox().inflate(96.0D), b -> b.isOwnedBy(this.minecraft.player)));
        brads.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
    }

    private BradEntity selectedBrad() {
        for (BradEntity brad : brads) if (brad.getId() == selectedId) return brad;
        return null;
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void run(String command) {
        if (this.minecraft != null && this.minecraft.player != null)
            this.minecraft.player.connection.sendCommand("mctech " + command);
    }


    private void sendDronesToAimedBlock() {
        if (this.minecraft == null || this.minecraft.player == null) return;
        BlockPos destination = this.minecraft.player.blockPosition().below();
        HitResult hit = this.minecraft.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK)
            destination = blockHit.getBlockPos().above();
        run("dronegoto -1 " + destination.getX() + " " + destination.getY() + " " + destination.getZ());
    }

    private void addWaypoint() {
        if (this.minecraft == null || this.minecraft.player == null) return;
        BlockPos pos = this.minecraft.player.blockPosition().below();
        HitResult hit = this.minecraft.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK)
            pos = blockHit.getBlockPos().above();
        run("add " + selectedId + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
        rebuild();
    }

    private void moveWaypoint(int delta) {
        BradEntity brad = selectedBrad();
        if (brad == null) return;
        int destination = selectedWaypoint + delta;
        if (destination < 0 || destination >= brad.getPatrolWaypointCount()) return;
        run("move " + selectedId + " " + selectedWaypoint + " " + destination);
        selectedWaypoint = destination;
        page = destination / 4;
        rebuild();
    }

    @Override
    public void tick() {
        super.tick();
        BradEntity selected = selectedBrad();
        int count = selected == null ? -1 : selected.getPatrolWaypointCount();
        if (selected != null && count != lastRouteCount) {
            selectedWaypoint = Math.min(selectedWaypoint, Math.max(0, count - 1));
            rebuild();
        }
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        int x=left, y=top;
        g.fill(0,0,width,height,0x99000000);
        g.fill(x,y,x+panelW,y+panelH,0xFF0D1922);
        g.fill(x,y,x+panelW,y+28,0xFF203746);
        g.fill(x,y,x+3,y+28,0xFF58DBE2);
        g.drawString(font, patrol ? "PATROL   /   BRAD #"+selectedId : "MANTAH CORP   /   OPERATIONS", x+11,y+10,0xFFE7F4FA,false);
        if (patrol) return;
        String hint = brads.isEmpty() ? "Tranq requires a deployed BRAD-X" :
                selectedId<0 ? "Tranq uses nearest charged BRAD-X" : "Tranq uses selected BRAD";
        g.drawString(font,hint,x+11,y+61,0xFFFFC56E,false);
        g.drawString(font,"UNIT ORDERS",x+11,y+125,0xFF80D6EC,false);
    }

    @Override public boolean isPauseScreen() { return false; }
}
