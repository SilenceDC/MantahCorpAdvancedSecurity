package com.mantahcorp.technology.client;

import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lightweight camera sensor feed. It samples nearby entities only while this panel is open;
 * it intentionally avoids a second-world render target or continuous camera rendering.
 */
public final class SecurityCameraScreen extends Screen {
    private final net.minecraft.core.BlockPos cameraPos;
    private final List<LivingEntity> detections = new ArrayList<>();
    private int left;
    private int top;
    private int refreshTicks;

    public SecurityCameraScreen(net.minecraft.core.BlockPos cameraPos) {
        super(Component.literal("Mantah Corp // Camera Feed"));
        this.cameraPos = cameraPos.immutable();
    }

    @Override
    protected void init() {
        left = (width - 460) / 2;
        top = (height - 270) / 2;
        refreshDetections();
        addRenderableWidget(Button.builder(Component.literal("REFRESH FEED"), b -> refreshDetections())
                .bounds(left + 12, top + 230, 110, 22).build());
        addRenderableWidget(Button.builder(Component.literal("CLOSE"), b -> onClose())
                .bounds(left + 350, top + 230, 96, 22).build());
    }

    private void refreshDetections() {
        detections.clear();
        if (minecraft == null || minecraft.level == null) return;
        AABB area = new AABB(cameraPos).inflate(32.0D, 18.0D, 32.0D);
        detections.addAll(minecraft.level.getEntitiesOfClass(LivingEntity.class, area, entity ->
                !(entity instanceof Player) && entity.isAlive()
                        && (entity instanceof BradEntity || entity instanceof CaptureDroneEntity
                        || JurassicRebornBridge.isDinosaur(entity))));
        detections.sort(Comparator.comparingDouble(entity ->
                entity.distanceToSqr(cameraPos.getX() + 0.5D, cameraPos.getY() + 0.5D, cameraPos.getZ() + 0.5D)));
        refreshTicks = 20;
    }

    @Override
    public void tick() {
        super.tick();
        if (--refreshTicks <= 0) refreshDetections();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left, top, left + 460, top + 270, 0xEE101820);
        graphics.fill(left, top, left + 460, top + 32, 0xFF203746);
        graphics.drawString(font, "MANTAH CORP  //  SECURITY CAMERA NETWORK", left + 12, top + 12, 0xFFE7F4FA, false);
        graphics.fill(left + 12, top + 46, left + 448, top + 213, 0xFF080D12);
        graphics.drawString(font, "LIVE SENSOR FEED  //  NODE " + cameraPos.toShortString(),
                left + 22, top + 57, 0xFFFFA23A, false);
        graphics.drawString(font, "DETECTION RANGE: 32 BLOCKS  |  UPDATE: 1 SECOND",
                left + 22, top + 74, 0xFF8FD3E8, false);
        graphics.drawString(font, "CONTACTS: " + detections.size(), left + 22, top + 99, 0xFFE7F4FA, false);

        for (int i = 0; i < Math.min(detections.size(), 6); i++) {
            LivingEntity entity = detections.get(i);
            String kind = entity instanceof BradEntity ? "BRAD-X"
                    : entity instanceof CaptureDroneEntity ? "CONTAINMENT DRONE" : "DINOSAUR";
            String line = String.format("%s  |  %s  |  %s", kind,
                    entity.getType().getDescription().getString(), entity.blockPosition().toShortString());
            graphics.drawString(font, font.plainSubstrByWidth(line, 405), left + 22, top + 120 + i * 14, 0xFFE7F4FA, false);
        }
        if (detections.isEmpty()) {
            graphics.drawString(font, "NO TARGETS DETECTED IN THE CAMERA SENSOR AREA.", left + 22, top + 124, 0xFFB8C6CE, false);
        }
        graphics.drawString(font, "This is a low-cost sensor feed, not a second 3D world render.",
                left + 14, top + 218, 0xFF8499A5, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
