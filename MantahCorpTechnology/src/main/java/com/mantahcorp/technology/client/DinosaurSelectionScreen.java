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

/** Nearby dinosaur picker for quick, reliable drone deployment. */
public final class DinosaurSelectionScreen extends Screen {
    private final Screen parent;
    private final List<LivingEntity> targets = new ArrayList<>();
    private int left;
    private int top;

    public DinosaurSelectionScreen(Screen parent) {
        super(Component.literal("Mantah Corp // Select Containment Target"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.left = (this.width - 390) / 2;
        this.top = (this.height - 270) / 2;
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
                .bounds(left + 12, top + 230, 150, 22).build());
        int rows = Math.min(8, targets.size());
        for (int i = 0; i < rows; i++) {
            LivingEntity target = targets.get(i);
            int entityId = target.getId();
            String name = target.getDisplayName().getString();
            int distance = Math.round(this.minecraft.player.distanceTo(target));
            String label = name + "  |  " + distance + "m  |  DEPLOY";
            addRenderableWidget(Button.builder(Component.literal(label), button -> deploy(entityId))
                    .bounds(left + 12, top + 48 + i * 21, 366, 19).build());
        }
    }

    private void deploy(int entityId) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand("mctech deploy " + entityId);
        }
        onClose();
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x66000000);
        graphics.fill(left, top, left + 390, top + 270, 0xEE101820);
        graphics.fill(left, top, left + 390, top + 30, 0xFF203746);
        graphics.drawString(this.font, "MANTAH CORP  //  CONTAINMENT TARGET SELECTION",
                left + 12, top + 11, 0xFFE7F4FA, false);
        graphics.drawString(this.font, "DINOSAURS WITHIN 80 BLOCKS: " + targets.size(),
                left + 12, top + 34, 0xFFFFA23A, false);
        if (targets.isEmpty()) {
            graphics.drawString(this.font, "No compatible dinosaurs detected in deployment range.",
                    left + 18, top + 78, 0xFFB8C6CE, false);
        } else if (targets.size() > 8) {
            graphics.drawString(this.font, "Showing the 8 closest eligible targets.",
                    left + 190, top + 236, 0xFFB8C6CE, false);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
