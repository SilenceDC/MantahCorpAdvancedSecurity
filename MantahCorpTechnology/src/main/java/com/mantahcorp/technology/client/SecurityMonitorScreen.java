package com.mantahcorp.technology.client;

import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Read-only telemetry display for units inside the monitor's 8-block sensor cube. */
public final class SecurityMonitorScreen extends Screen {
    private final BlockPos monitorPos;
    private final List<BradEntity> brads = new ArrayList<>();
    private final List<CaptureDroneEntity> drones = new ArrayList<>();
    private int left;
    private int top;

    public SecurityMonitorScreen(BlockPos monitorPos) {
        super(Component.literal("Mantah Corp // Security Monitor"));
        this.monitorPos = monitorPos.immutable();
    }

    @Override
    protected void init() {
        this.left = (this.width - 500) / 2;
        this.top = (this.height - 300) / 2;
        refreshUnits();
        addRenderableWidget(Button.builder(Component.literal("REFRESH"), b -> {
            refreshUnits();
        }).bounds(left + 12, top + 264, 90, 22).build());
        addRenderableWidget(Button.builder(Component.literal("CLOSE"), b -> onClose())
                .bounds(left + 398, top + 264, 90, 22).build());
    }

    private void refreshUnits() {
        brads.clear();
        drones.clear();
        if (this.minecraft == null || this.minecraft.player == null) return;
        var player = this.minecraft.player;
        UUID owner = player.getUUID();
        AABB sensor = new AABB(monitorPos).inflate(8.0D, 8.0D, 8.0D);
        brads.addAll(player.level().getEntitiesOfClass(BradEntity.class, sensor,
                brad -> owner.equals(brad.getOwnerUuid())));
        drones.addAll(player.level().getEntitiesOfClass(CaptureDroneEntity.class, sensor,
                drone -> owner.equals(drone.getOwnerUuid())));
        brads.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
        drones.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x66000000);
        graphics.fill(left, top, left + 500, top + 300, 0xEE101820);
        graphics.fill(left, top, left + 500, top + 32, 0xFF203746);
        graphics.drawString(font, "MANTAH CORP  //  SECURITY MONITOR", left + 12, top + 12, 0xFFE7F4FA, false);
        graphics.drawString(font, "MONITOR NODE: " + monitorPos.toShortString()
                + "  |  SENSOR COVERAGE: 8 BLOCKS", left + 12, top + 42, 0xFFFFA23A, false);
        graphics.drawString(font, "BRAD-X UNITS  (" + brads.size() + ")", left + 16, top + 66, 0xFF8FD3E8, false);
        int row = 0;
        for (BradEntity brad : brads) {
            if (row >= 7) break;
            String text = "BRAD #" + brad.getId() + "  " + brad.getOrderName()
                    + "  BATTERY " + brad.getBatteryPercent() + "%  POS " + brad.blockPosition().toShortString();
            graphics.drawString(font, text, left + 18, top + 84 + row * 17, 0xFFE7F4FA, false);
            row++;
        }
        graphics.drawString(font, "CONTAINMENT DRONES  (" + drones.size() + ")", left + 16, top + 214, 0xFFFFA23A, false);
        Set<UUID> groups = new HashSet<>();
        List<CaptureDroneEntity> squadLeads = new ArrayList<>();
        for (CaptureDroneEntity drone : drones) {
            UUID group = drone.getGroupUuid();
            if (group != null && groups.add(group)) squadLeads.add(drone);
        }
        graphics.drawString(font, "ACTIVE SQUADS: " + groups.size()
                + "  |  DRONES IN SENSOR RANGE: " + drones.size(), left + 18, top + 232, 0xFFE7F4FA, false);
        int squadRow = 0;
        for (CaptureDroneEntity lead : squadLeads) {
            if (squadRow >= 2) break;
            UUID target = lead.getTargetUuid();
            String targetLabel = target == null ? "NO TARGET" : target.toString().substring(0, 8);
            String state = lead.isCaptured() ? "CONTAINMENT ACTIVE" : "DEPLOYING";
            graphics.drawString(font, "SQUAD " + (squadRow + 1) + "  TARGET " + targetLabel + "  " + state,
                    left + 18, top + 247 + squadRow * 12, 0xFFFFC56E, false);
            squadRow++;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
