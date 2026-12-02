package com.mantahcorp.technology.client;

import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Low-cost dinosaur alert panel for a security camera.
 *
 * The camera does not render another view of the world. It performs one bounded
 * entity query every five seconds, and only while this screen is open.
 */
public final class SecurityCameraScreen extends ResponsiveSecurityScreen {
    private static final double SENSOR_HORIZONTAL_RANGE = 32.0D;
    private static final double SENSOR_VERTICAL_RANGE = 18.0D;
    private static final int SCAN_INTERVAL_TICKS = 100; // 5 seconds at 20 TPS
    private static final int MAX_VISIBLE_CONTACTS = 4;

    private final BlockPos cameraPos;
    private final List<LivingEntity> detections = new ArrayList<>();
    private int left;
    private int top;
    private int ticksUntilScan;

    public SecurityCameraScreen(BlockPos cameraPos) {
        super(Component.literal("Mantah Corp // Dinosaur Detection"));
        this.cameraPos = cameraPos.immutable();
    }

    @Override
    protected void init() {
        setupResponsiveLayout(460, 270);
        left = 0;
        top = 0;
        scanForDinosaurs();
        addRenderableWidget(Button.builder(Component.literal("SCAN NOW"), button -> scanForDinosaurs())
                .bounds(left + 12, top + 230, 110, 22).build());
        addRenderableWidget(Button.builder(Component.literal("CLOSE"), button -> onClose())
                .bounds(left + 350, top + 230, 96, 22).build());
    }

    /**
     * Runs only on demand or on the five-second screen timer. The query is
     * limited to the camera's sensor volume and filters to living dinosaurs.
     */
    private void scanForDinosaurs() {
        detections.clear();
        if (minecraft != null && minecraft.level != null) {
            AABB sensorArea = new AABB(cameraPos).inflate(
                    SENSOR_HORIZONTAL_RANGE, SENSOR_VERTICAL_RANGE, SENSOR_HORIZONTAL_RANGE);

            detections.addAll(minecraft.level.getEntitiesOfClass(LivingEntity.class, sensorArea, entity ->
                    entity.isAlive()
                            && !(entity instanceof Player)
                            && JurassicRebornBridge.isDinosaur(entity)));

            detections.sort(Comparator.comparingDouble(entity ->
                    entity.distanceToSqr(
                            cameraPos.getX() + 0.5D,
                            cameraPos.getY() + 0.5D,
                            cameraPos.getZ() + 0.5D)));
        }
        ticksUntilScan = SCAN_INTERVAL_TICKS;
    }

    @Override
    public void tick() {
        super.tick();
        if (--ticksUntilScan <= 0) {
            scanForDinosaurs();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        beginResponsiveRender(graphics);

        graphics.fill(left, top, left + 460, top + 270, 0xEE101820);
        graphics.fill(left, top, left + 460, top + 32, 0xFF203746);
        graphics.drawString(font, "MANTAH CORP  //  DINOSAUR DETECTION NETWORK",
                left + 12, top + 12, 0xFFE7F4FA, false);

        graphics.drawString(font, "CAMERA NODE: " + cameraPos.toShortString(),
                left + 14, top + 43, 0xFF8FD3E8, false);
        graphics.drawString(font, "SENSOR RANGE: 32 BLOCKS HORIZONTAL / 18 VERTICAL",
                left + 14, top + 59, 0xFF8FD3E8, false);
        graphics.drawString(font, "NEXT AUTOMATIC SCAN: " + ((ticksUntilScan + 19) / 20) + "s",
                left + 14, top + 75, 0xFF8499A5, false);

        if (detections.isEmpty()) {
            graphics.fill(left + 14, top + 101, left + 446, top + 205, 0xFF123326);
            graphics.drawString(font, "ALL CLEAR", left + 34, top + 126, 0xFF55E08A, false);
            graphics.drawString(font, "NO LOOSE DINOSAURS DETECTED",
                    left + 34, top + 151, 0xFFE7F4FA, false);
            graphics.drawString(font, "This camera's sensor area is currently clear.",
                    left + 34, top + 173, 0xFFB8C6CE, false);
        } else {
            graphics.fill(left + 14, top + 101, left + 446, top + 205, 0xFF401719);
            graphics.drawString(font, "!", left + 30, top + 111, 0xFFFF3434, false);
            graphics.drawString(font, "DINOSAUR DETECTED",
                    left + 52, top + 111, 0xFFFF5555, false);
            graphics.drawString(font, detections.size() + " dinosaur(s) inside sensor range",
                    left + 52, top + 128, 0xFFFFC5C5, false);

            int visible = Math.min(detections.size(), MAX_VISIBLE_CONTACTS);
            for (int i = 0; i < visible; i++) {
                LivingEntity dinosaur = detections.get(i);
                String displayName = dinosaur.hasCustomName()
                        ? dinosaur.getCustomName().getString()
                        : dinosaur.getType().getDescription().getString();
                double distance = Math.sqrt(dinosaur.distanceToSqr(
                        cameraPos.getX() + 0.5D,
                        cameraPos.getY() + 0.5D,
                        cameraPos.getZ() + 0.5D));
                String row = (i + 1) + ". " + displayName + "  //  "
                        + String.format(java.util.Locale.ROOT, "%.1f blocks", distance);
                graphics.drawString(font, font.plainSubstrByWidth(row, 390),
                        left + 30, top + 148 + i * 13, 0xFFFFE6E6, false);
            }
            if (detections.size() > MAX_VISIBLE_CONTACTS) {
                graphics.drawString(font, "...and " + (detections.size() - MAX_VISIBLE_CONTACTS) + " more",
                        left + 30, top + 148 + MAX_VISIBLE_CONTACTS * 13, 0xFFFFC5C5, false);
            }
        }

        graphics.drawString(font, "Sensor-only detection. No CCTV rendering or background scans.",
                left + 14, top + 215, 0xFF8499A5, false);
        finishResponsiveRender(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
