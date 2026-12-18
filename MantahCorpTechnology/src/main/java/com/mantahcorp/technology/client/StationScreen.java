package com.mantahcorp.technology.client;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.StationOrders;
import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.block.MonitorWall;
import com.mantahcorp.technology.client.climate.ClientDomeState;
import com.mantahcorp.technology.client.climate.DomeObservation;
import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import com.mantahcorp.technology.network.OpenStation;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.mantahcorp.technology.client.MonitorRenderer.*;

/** Transparent input layer. The panel renderer draws all controls on the actual blocks. */
@EventBusSubscriber(modid=MantahCorpTechnology.MOD_ID, value=Dist.CLIENT)
public final class StationScreen extends Screen {
    private final BlockPos keyboard, panel;
    final MonitorWall wall;
    private final float oldYaw,oldPitch;
    private final List<Hit> hits = new ArrayList<>();
    private List<LivingEntity> targets = List.of();
    private int slot, page, ticks, units, drones;
    private int domeIndex;

    private ClientDomeState.ClientDome selectedDome() {
        var domes = ClientDomeState.domes();
        return domes.isEmpty() ? null : domes.get(Math.floorMod(domeIndex, domes.size()));
    }
    private String mode = "dispatch", status = "Select a squad and order";
    private Matrix4f clip;
    private float u,v;
    private record Hit(int x,int y,int w,Runnable action) {
        boolean contains(float u,float v) { return u>=x && u<x+w && v>=y && v<y+16; }
    }

    public static void open(OpenStation packet) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (!packet.keyboard()) { mc.setScreen(new TrackingScreen()); return; }
        MonitorWall wall = MonitorWall.find(mc.level,packet.panel());
        if (wall == null) return;
        var offset = mc.player.getEyePosition().subtract(wall.center());
        if (offset.x*wall.facing().getStepX()+offset.z*wall.facing().getStepZ() < .25) {
            mc.player.displayClientMessage(Component.literal("Stand in front of the monitor."), true);
            return;
        }
        // Request the renderer for monitors placed before panels had block entities.
        mc.level.getBlockEntity(wall.origin());
        mc.setScreen(new StationScreen(packet,wall));
    }

    private StationScreen(OpenStation packet, MonitorWall wall) {
        super(Component.literal("MC dispatch"));
        this.wall=wall;
        keyboard=packet.pos();
        panel=packet.panel();
        var player=Minecraft.getInstance().player;
        oldYaw=player.getYRot();
        oldPitch=player.getXRot();
    }

    @Override protected void init() {
        minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES,wall.center());
        refresh();
    }

    @SubscribeEvent public static void focus(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov() || !(Minecraft.getInstance().screen instanceof StationScreen s)) return;
        double distance = event.getCamera().getPosition().distanceTo(s.wall.center());
        double span = Math.max(H,W*(double)s.height/Math.max(1,s.width))*scale(s.wall);
        event.setFOV(Math.clamp(Math.toDegrees(2*Math.atan2(.68*span,distance)),4,105));
    }

    @Override public void removed() {
        if (minecraft.player != null) {
            minecraft.player.setYRot(oldYaw);
            minecraft.player.setXRot(oldPitch);
        }
    }

    private void refresh() {
        var player=minecraft.player;
        var area=player.getBoundingBox().inflate(128);
        units=player.level().getEntitiesOfClass(BradEntity.class,area,b->b.isOwnedBy(player)).size();
        drones=player.level().getEntitiesOfClass(CaptureDroneEntity.class,area,d->player.getUUID().equals(d.getOwnerUuid())).size();
        targets=player.level().getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(80),
                e->e.isAlive() && player.distanceToSqr(e)<=6400 && JurassicRebornBridge.isDinosaur(e));
        targets.sort(Comparator.comparingDouble(player::distanceToSqr));
        page=Math.min(page,Math.max(0,(targets.size()-1)/4));
    }

    @Override public void tick() {
        if (minecraft.player==null || minecraft.level==null || !minecraft.player.isAlive()
                || minecraft.player.distanceToSqr(keyboard.getCenter())>64
                || !minecraft.level.getBlockState(keyboard).is(ModBlocks.KEYBOARD.get())
                || !wall.equals(MonitorWall.find(minecraft.level,panel))) {
            onClose();
            return;
        }
        if (++ticks%20==0) refresh();
    }

    // Solve the two perspective projection equations on the wall's local z=0 plane.
    private void pointer(double mouseX,double mouseY) {
        float x=(float)(2*mouseX/width-1), y=(float)(1-2*mouseY/height);
        float a=clip.m00()-x*clip.m03(), b=clip.m10()-x*clip.m13(), c=x*clip.m33()-clip.m30();
        float d=clip.m01()-y*clip.m03(), e=clip.m11()-y*clip.m13(), f=y*clip.m33()-clip.m31();
        float det=a*e-b*d;
        u=(c*e-b*f)/det;
        v=(a*f-c*d)/det;
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        if (button==1) { mode="dispatch"; return true; }
        if (button!=0 || clip==null) return false;
        pointer(x,y);
        for (Hit hit:hits) if (hit.contains(u,v)) {
            hit.action.run();
            clip=null;
            return true;
        }
        return false;
    }

    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (key==GLFW.GLFW_KEY_LEFT_SHIFT || key==GLFW.GLFW_KEY_RIGHT_SHIFT || key==GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (key>=GLFW.GLFW_KEY_1 && key<=GLFW.GLFW_KEY_3) { slot=key-GLFW.GLFW_KEY_1; return true; }
        return false;
    }

    @SubscribeEvent public static void hideGui(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        if (Minecraft.getInstance().screen instanceof StationScreen) event.setCanceled(true);
    }

    @SubscribeEvent public static void hideHand(net.neoforged.neoforge.client.event.RenderHandEvent event) {
        if (Minecraft.getInstance().screen instanceof StationScreen) event.setCanceled(true);
    }

    @SubscribeEvent public static void hideOutline(net.neoforged.neoforge.client.event.RenderHighlightEvent.Block event) {
        if (Minecraft.getInstance().screen instanceof StationScreen) event.setCanceled(true);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        if (clip == null) return;
        pointer(mx,my);
        if (u>=0 && u<W && v>=0 && v<H) {
            g.fill(mx-4,my,mx+5,my+1,0xFF76FFED);
            g.fill(mx,my-4,mx+1,my+5,0xFF76FFED);
        }
    }
    @Override public boolean isPauseScreen() { return false; }

    private void send(String action,int id) {
        minecraft.player.connection.sendCommand("mctech station "+keyboard.getX()+" "+keyboard.getY()+" "
                +keyboard.getZ()+" "+slot+" "+action+" "+id);
        status=StationOrders.SQUADS.get(slot)+" / "+action+" requested";
        mode="dispatch";
    }

    private void pick(String order) { mode=order; page=0; refresh(); }

    private void key(Canvas c,String label,int x,int y,int w,boolean selected,Runnable action) {
        Hit hit=new Hit(x,y,w,action);
        hits.add(hit);
        boolean hover=hit.contains(u,v);
        c.box(x,y,w,16,hover?0xFF25768B:selected?0xFF10564E:0xFF193346,2);
        c.box(x,y,2,16,hover?WHITE:selected?0xFF4CEAC3:0xFF346078,3);
        c.text(label,x+5,y+4,selected?CYAN:WHITE);
    }

    void draw(Canvas c,Matrix4f transform) {
        clip=transform;
        var window=minecraft.getWindow();
        pointer(minecraft.mouseHandler.xpos()*width/window.getScreenWidth(),
                minecraft.mouseHandler.ypos()*height/window.getScreenHeight());
        hits.clear();
        c.text("SHIFT / EXIT",181,6,CYAN);
        if (mode.equals("dispatch")) {
            for(int i=0;i<3;i++) {
                int n=i;
                key(c,(i+1)+"  "+StationOrders.SQUADS.get(i),6+i*82,24,80,i==slot,()->slot=n);
            }
            c.text("BRAD  /  "+units+" local",6,46,DIM);
            c.text("AIR  /  "+drones+" local",130,46,DIM);
            key(c,"Launch BRAD",6,58,59,false,()->send("launch_standard",0));
            key(c,"BRAD-X",67,58,59,false,()->send("launch",0));
            key(c,"Tranq dinosaur",6,77,120,false,()->pick("tranq"));
            key(c,"Follow",6,96,59,false,()->send("follow",0));
            key(c,"Hold",67,96,59,false,()->send("hold",0));
            key(c,"Capture",130,58,120,false,()->pick("capture"));
            key(c,"Sedative gas",130,77,120,false,()->pick("gas"));
            key(c,"Release flight",130,96,120,false,()->send("release",0));
            key(c,"Animal telemetry",6,116,120,false,()->pick("telemetry"));
            key(c,"Dome climate",130,116,120,false,()->mode="climate");
            c.text(status,7,140,AMBER);
        } else if (mode.equals("climate")) {
            var dome=selectedDome();
            if (dome==null || !dome.ready()) {
                c.text(dome == null ? "No registered domes" : "Dome work in progress",8,48,AMBER);
                if (ClientDomeState.domes().size() > 1) key(c,"Next dome",174,22,76,false,()->domeIndex++);
            }
            else {
                c.text(font.plainSubstrByWidth(dome.name(), 98),6,27,CYAN);
                c.text("Alerts " + dome.breaches(),110,27,dome.breaches() > 0 ? AMBER : DIM);
                if (ClientDomeState.domes().size() > 1) {
                    key(c,"Next dome",174,22,76,false,()->domeIndex++);
                }
                String[] presets={"tropical","rainforest","desert","arctic"};
                String[] weather={"clear","rain","storm","live"};
                for(int i=0;i<4;i++) {
                    String p=presets[i], w=weather[i];
                    int y=43+i*19;
                    key(c,p,6,y,120,dome.preset().id.equals(p),()->dome("climate "+p));
                    key(c,w,130,y,120,dome.weather().id.equals(w),()->dome("weather "+w));
                }
                key(c,dome.sky()?"Sky on":"Glass",88,134,79,dome.sky(),()->dome("sky "+!dome.sky()));
                key(c,dome.active()?"Climate on":"Climate off",170,134,80,dome.active(),()->dome("active "+!dome.active()));
            }
            back(c);
        } else {
            c.text(StationOrders.SQUADS.get(slot)+" / "+mode+"   "+targets.size()+" within 80m",6,27,CYAN);
            if (targets.isEmpty()) c.text("No dinosaurs detected",6,58,AMBER);
            for (int i=0;i<4 && page*4+i<targets.size();i++) {
                var target=targets.get(page*4+i);
                int y=42+i*22;
                String name=font.plainSubstrByWidth(DomeObservation.displayName(target),114);
                String info=Math.round(target.getHealth())+"/"+Math.round(target.getMaxHealth())+" HP   "
                        +(int)minecraft.player.distanceTo(target)+"m";
                key(c,name,6,y,122,false,()->{
                    if (mode.equals("telemetry")) {
                        var dome = ClientDomeState.domes().stream().filter(d -> d.ready()
                                && d.shape().contains(target.getX(), target.getY(), target.getZ())).findFirst().orElse(null);
                        if (dome == null || !dome.ready()
                                || !dome.shape().contains(target.getX(), target.getY(), target.getZ())) {
                            status = "Animal is outside the dome";
                        } else if (!DomeObservation.toggle(dome.id(), target.getId())) {
                            status = "Sky display full";
                        } else {
                            status = "Sky roster updated";
                        }
                        mode="dispatch";
                    } else send(mode,target.getId());
                });
                c.text(info,133,y+2,WHITE);
                c.box(133,y+13,113,2,0xFF264051,2);
                float life=target.getHealth()/Math.max(1,target.getMaxHealth());
                c.box(133,y+13,(int)(113*Math.min(life,1)),2,life<.3?AMBER:CYAN,3);
            }
            back(c);
            if(page>0) key(c,"<",215,134,16,false,()->page--);
            if((page+1)*4<targets.size()) key(c,">",234,134,16,false,()->page++);
            c.text(mode.equals("telemetry")?"Click to pin to sky":"Click name to order",90,138,DIM);
        }
    }

    private void back(Canvas c) { key(c,"Back",6,134,79,false,()->mode="dispatch"); }
    private void dome(String action) {
        var dome = selectedDome();
        if (dome != null) minecraft.player.connection.sendCommand("mctech dome at " + dome.id() + " " + action);
    }
}
