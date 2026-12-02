package com.mantahcorp.technology.client;

import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Nearby dinosaur selector for drone deployment or a selected BRAD's medical mission. */
public final class DinosaurSelectionScreen extends Screen {
    private final Screen parent;
    private final int bradId;
    private final List<LivingEntity> targets = new ArrayList<>();
    private int left;
    private int top;

    /** Opens the normal drone deployment picker. */
    public DinosaurSelectionScreen(Screen parent) {
        this(parent, -1);
    }

    /** Opens the BRAD medical-action picker for a specific owned BRAD. */
    public DinosaurSelectionScreen(Screen parent, int bradId) {
        super(Component.literal(bradId < 0
                ? "Mantah Corp // Select Containment Target"
                : "Mantah Corp // BRAD Medical Operations"));
        this.parent = parent;
        this.bradId = bradId;
    }

    @Override
    protected void init() {
        this.left = (this.width - 540) / 2;
        this.top = (this.height - 340) / 2;
        this.targets.clear();
        if (this.minecraft != null && this.minecraft.player != null) {
            var player = this.minecraft.player;
            this.targets.addAll(player.level().getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().inflate(80.0D),
                    target -> target.isAlive() && player.distanceToSqr(target) <= 80.0D * 80.0D
                            && JurassicRebornBridge.isDinosaur(target)));
            this.targets.sort(Comparator.comparingDouble(player::distanceToSqr));
        }

        addRenderableWidget(Button.builder(Component.literal("BACK TO TABLET"), button -> onClose())
                .bounds(left + 12, top + 306, 150, 22).build());
        int rows = Math.min(8, targets.size());
        for (int i = 0; i < rows; i++) {
            LivingEntity target = targets.get(i);
            int entityId = target.getId();
            if (bradId < 0) {
                String label = target.getDisplayName().getString() + "  |  "
                        + Math.round(this.minecraft.player.distanceTo(target)) + "m  |  DEPLOY 4 DRONES";
                addRenderableWidget(Button.builder(Component.literal(label), button -> deploy(entityId))
                        .bounds(left + 12, top + 52 + i * 30, 516, 25).build());
            } else {
                addRenderableWidget(Button.builder(Component.literal("MEDICAL SCAN"), button -> order(entityId, false))
                        .bounds(left + 254, top + 52 + i * 30, 122, 25).build());
                addRenderableWidget(Button.builder(Component.literal("TRANQ GAS"), button -> order(entityId, true))
                        .bounds(left + 384, top + 52 + i * 30, 122, 25).build());
            }
        }
    }

    private void deploy(int entityId) {
        sendCommand("mctech deploy " + entityId);
        onClose();
    }

    private void order(int entityId, boolean tranquilize) {
        sendCommand("mctech " + (tranquilize ? "tranq " : "scan ") + bradId + " " + entityId);
        onClose();
    }

    private void sendCommand(String command) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand(command);
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left, top, left + 540, top + 340, 0xEE101820);
        graphics.fill(left, top, left + 540, top + 30, 0xFF203746);
        graphics.drawString(this.font, bradId < 0
                ? "MANTAH CORP  //  CONTAINMENT TARGET SELECTION"
                : "MANTAH CORP  //  BRAD MEDICAL OPERATIONS",
                left + 12, top + 11, 0xFFE7F4FA, false);
        graphics.drawString(this.font, "DINOSAURS WITHIN 80 BLOCKS: " + targets.size(),
                left + 12, top + 34, 0xFFFFA23A, false);
        if (bradId >= 0) {
            graphics.drawString(this.font, "TARGET", left + 16, top + 44, 0xFF8FD3E8, false);
            graphics.drawString(this.font, "SCAN FOR HEALTH", left + 254, top + 44, 0xFF8FD3E8, false);
            graphics.drawString(this.font, "TRANQUILIZER GAS", left + 384, top + 44, 0xFF8FD3E8, false);
            for (int i = 0; i < Math.min(8, targets.size()); i++) {
                LivingEntity target = targets.get(i);
                graphics.drawString(this.font, target.getDisplayName().getString() + "  |  "
                                + Math.round(this.minecraft.player.distanceTo(target)) + "m",
                        left + 16, top + 60 + i * 30, 0xFFE7F4FA, false);
            }
        }
        if (targets.isEmpty()) {
            graphics.drawString(this.font, "No compatible dinosaurs detected in deployment range.",
                    left + 18, top + 82, 0xFFB8C6CE, false);
        } else if (targets.size() > 8) {
            graphics.drawString(this.font, "Showing the 8 closest eligible targets.",
                    left + 352, top + 315, 0xFFB8C6CE, false);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}