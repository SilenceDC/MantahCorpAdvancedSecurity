package com.mantahcorp.technology.client;

import com.mantahcorp.technology.client.climate.DomeObservation;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import java.util.Comparator;

public final class DinosaurSelectionScreen extends Screen {
    private final Screen parent;
    private final String command;
    private int page, x, y, w, h, count;

    public DinosaurSelectionScreen(Screen parent, String title, String command) {
        super(Component.literal(title));
        this.parent = parent;
        this.command = command;
    }

    private void button(String label, int dx, int dy, int width, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x + dx, y + dy, width, 20).build(ConsoleButton::new));
    }

    @Override protected void init() {
        w = Math.min(404, width - 12);
        h = Math.min(284, height - 12);
        x = (width - w)/2;
        y = (height - h)/2;
        var player = minecraft.player;
        var targets = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(80),
                t -> t.isAlive() && player.distanceToSqr(t) <= 6400 && JurassicRebornBridge.isDinosaur(t));
        targets.sort(Comparator.comparingDouble(player::distanceToSqr));
        count = targets.size();
        int rows = Math.max(1, (h - 84)/22);
        page = Math.min(page, Math.max(0, (count-1)/rows));
        for (int i=0; i<rows && page*rows+i<count; i++) {
            var target = targets.get(page*rows+i);
            String label = font.plainSubstrByWidth(DomeObservation.displayName(target), w-145)
                    + "   " + Math.round(player.distanceTo(target)) + "m   " + Math.ceil(target.getHealth()) + " HP";
            button(label, 10, 48+i*22, w-20, () -> {
                minecraft.player.connection.sendCommand("mctech " + command + " " + target.getId());
                minecraft.setScreen(null);
            });
        }
        button("Back", 10, h-28, 54, this::onClose);
        button("Refresh", 68, h-28, 64, this::rebuildWidgets);
        if (page > 0) button("<", w-70, h-28, 28, () -> { page--; rebuildWidgets(); });
        if ((page+1)*rows < count) button(">", w-38, h-28, 28, () -> { page++; rebuildWidgets(); });
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0,0,width,height,0x99000000);
        g.fill(x,y,x+w,y+h,0xFF0D1922);
        g.fill(x,y,x+w,y+26,0xFF203746);
        g.drawString(font,title,x+10,y+9,0xFF88E6FA,false);
        g.drawString(font,"Select target to confirm   /   80 m   /   " + count + " found",x+10,y+33,0xFFFFC56E,false);
        if (count == 0) g.drawString(font,"No Jurassic Reborn dinosaurs nearby.",x+10,y+58,0xFFE7F4FA,false);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
