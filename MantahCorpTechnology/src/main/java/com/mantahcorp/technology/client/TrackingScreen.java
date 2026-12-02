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

/** A local radar that refreshes only while open, once per second. */
public final class TrackingScreen extends Screen {
    private static final int PANEL_W = 500;
    private static final int PANEL_H = 300;
    private final List<LivingEntity> tracked = new ArrayList<>();
    private int left;
    private int top;
    private int refreshTicks;

    public TrackingScreen() { super(Component.literal("Mantah Corp // Dinosaur Tracking")); }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        refreshTargets();
        addRenderableWidget(Button.builder(Component.literal("REFRESH NOW"), b -> refreshTargets())
                .bounds(left + 12, top + 264, 110, 22).build());
        addRenderableWidget(Button.builder(Component.literal("BACK TO TABLET"), b ->
                minecraft.setScreen(new CommandTabletScreen()))
                .bounds(left + 342, top + 264, 145, 22).build());
    }

    private void refreshTargets() {
        tracked.clear();
        if (minecraft == null || minecraft.player == null || minecraft.level == null) return;
        var player = minecraft.player;
        AABB range = new AABB(player.blockPosition()).inflate(96.0D, 64.0D, 96.0D);
        tracked.addAll(minecraft.level.getEntitiesOfClass(LivingEntity.class, range, entity -> {
            if (!entity.isAlive() || entity.getCustomName() == null) return false;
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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x66000000);
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xEE101820);
        graphics.fill(left, top, left + PANEL_W, top + 32, 0xFF203746);
        graphics.drawString(font, "MANTAH CORP  //  DINOSAUR TRACKING NETWORK", left + 12, top + 12, 0xFFE7F4FA, false);
        graphics.drawString(font, "LOCAL RADAR  |  96-BLOCK RANGE  |  REFRESH: 1 SECOND", left + 14, top + 42, 0xFFFFA23A, false);

        graphics.fill(left + 18, top + 66, left + 240, top + 250, 0xFF0A1118);
        graphics.fill(left + 126, top + 66, left + 128, top + 250, 0xFF314757);
        graphics.fill(left + 18, top + 157, left + 240, top + 159, 0xFF314757);
        graphics.fill(left + 72, top + 66, left + 74, top + 250, 0xFF243845);
        graphics.fill(left + 182, top + 66, left + 184, top + 250, 0xFF243845);
        graphics.fill(left + 18, top + 111, left + 240, top + 113, 0xFF243845);
        graphics.fill(left + 18, top + 203, left + 240, top + 205, 0xFF243845);
        graphics.fill(left + 124, top + 155, left + 130, top + 161, 0xFF55D8FF);

        if (minecraft != null && minecraft.player != null) {
            var player = minecraft.player;
            for (LivingEntity entity : tracked) {
                double dx = entity.getX() - player.getX();
                double dz = entity.getZ() - player.getZ();
                int px = left + 127 + (int) Math.round(dx / 96.0D * 105.0D);
                int py = top + 158 + (int) Math.round(dz / 96.0D * 88.0D);
                if (px >= left + 22 && px <= left + 236 && py >= top + 70 && py <= top + 246)
                    graphics.fill(px - 2, py - 2, px + 3, py + 3, 0xFFFF8138);
            }
        }

        graphics.drawString(font, "TRACKED ANIMALS  (" + tracked.size() + ")", left + 255, top + 68, 0xFF8FD3E8, false);
        for (int i = 0; i < Math.min(tracked.size(), 9); i++) {
            LivingEntity entity = tracked.get(i);
            String name = TrackingTagItem.displayName(entity.getCustomName().getString());
            String line = name + "  " + entity.blockPosition().toShortString()
                    + "  " + (int) Math.sqrt(minecraft.player.distanceToSqr(entity)) + "m";
            graphics.drawString(font, font.plainSubstrByWidth(line, 228), left + 255, top + 88 + i * 18, 0xFFE7F4FA, false);
        }
        if (tracked.isEmpty()) {
            graphics.drawString(font, "No tagged dinosaurs detected in loaded nearby chunks.", left + 255, top + 92, 0xFFFFC56E, false);
            graphics.drawString(font, "Use a Tracking Tag on a Jurassic Reborn dinosaur.", left + 255, top + 110, 0xFFB8C6CE, false);
        }
        graphics.drawString(font, "Orange = tracked dinosaur     Blue = your position", left + 18, top + 245, 0xFFB8C6CE, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
