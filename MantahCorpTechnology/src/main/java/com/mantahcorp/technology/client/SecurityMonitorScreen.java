package com.mantahcorp.technology.client;

import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Mouse-operated Mantah Corp control centre opened from the physical security monitor.
 * The screen is deliberately non-pausing so the world continues running while an operator
 * uses the station. Shift (or Escape) releases the station.
 */
public final class SecurityMonitorScreen extends Screen {
    private static final int PANEL_WIDTH = 560;
    private static final int PANEL_HEIGHT = 340;

    private final BlockPos monitorPos;
    private final List<BradEntity> brads = new ArrayList<>();
    private final List<CaptureDroneEntity> drones = new ArrayList<>();
    private int cameraCount;
    private int left;
    private int top;
    private int selectedTab;
    private int refreshTicks;
    private String operatorMessage = "SYSTEM READY // OPERATOR INPUT REQUIRED";

    public SecurityMonitorScreen(BlockPos monitorPos) {
        super(Component.literal("Mantah Corp // Island Security Control Centre"));
        this.monitorPos = monitorPos.immutable();
    }

    @Override
    protected void init() {
        this.left = Math.max(8, (this.width - PANEL_WIDTH) / 2);
        this.top = Math.max(8, (this.height - PANEL_HEIGHT) / 2);
        refreshTelemetry();

        addRenderableWidget(Button.builder(Component.literal("OVERVIEW"), b -> selectTab(0))
                .bounds(left + 12, top + 43, 102, 22).build());
        addRenderableWidget(Button.builder(Component.literal("CAMERAS"), b -> selectTab(1))
                .bounds(left + 120, top + 43, 102, 22).build());
        addRenderableWidget(Button.builder(Component.literal("DRONES"), b -> selectTab(2))
                .bounds(left + 228, top + 43, 102, 22).build());
        addRenderableWidget(Button.builder(Component.literal("BRAD-X"), b -> selectTab(3))
                .bounds(left + 336, top + 43, 102, 22).build());
        addRenderableWidget(Button.builder(Component.literal("ALERTS"), b -> selectTab(4))
                .bounds(left + 444, top + 43, 102, 22).build());

        addRenderableWidget(Button.builder(Component.literal("REFRESH NETWORK"), b -> {
            refreshTelemetry();
            operatorMessage = "NETWORK TELEMETRY UPDATED";
        }).bounds(left + 14, top + 300, 132, 24).build());
        addRenderableWidget(Button.builder(Component.literal("DEPLOY DRONES"), b -> {
            sendCommand("mctech deploydrones");
            operatorMessage = "DRONE DEPLOYMENT ORDER SENT";
        }).bounds(left + 154, top + 300, 122, 24).build());
        addRenderableWidget(Button.builder(Component.literal("RECALL DRONES"), b -> {
            sendCommand("mctech recalldrones");
            operatorMessage = "DRONE RECALL ORDER SENT";
        }).bounds(left + 284, top + 300, 122, 24).build());
        addRenderableWidget(Button.builder(Component.literal("HOLD BRAD-X"), b -> {
            sendCommand("mctech hold -1");
            operatorMessage = "BRAD-X HOLD ORDER SENT";
        }).bounds(left + 414, top + 300, 132, 24).build());
    }

    private void selectTab(int tab) {
        selectedTab = tab;
        refreshTelemetry();
    }

    private void refreshTelemetry() {
        brads.clear();
        drones.clear();
        cameraCount = 0;
        if (this.minecraft == null || this.minecraft.player == null || this.minecraft.level == null) return;

        var player = this.minecraft.player;
        UUID owner = player.getUUID();
        AABB sensor = new AABB(monitorPos).inflate(32.0D, 18.0D, 32.0D);
        brads.addAll(player.level().getEntitiesOfClass(BradEntity.class, sensor,
                brad -> owner.equals(brad.getOwnerUuid())));
        drones.addAll(player.level().getEntitiesOfClass(CaptureDroneEntity.class, sensor,
                drone -> owner.equals(drone.getOwnerUuid())));
        brads.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
        drones.sort((a, b) -> Integer.compare(a.getId(), b.getId()));

        // A bounded local scan, performed only during refresh, avoids a per-frame world scan.
        BlockPos min = monitorPos.offset(-16, -8, -16);
        BlockPos max = monitorPos.offset(16, 8, 16);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (player.level().hasChunkAt(pos)
                    && player.level().getBlockState(pos).is(ModBlocks.SECURITY_CAMERA.get())) {
                cameraCount++;
            }
        }
    }

    private void sendCommand(String command) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand(command);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (++refreshTicks >= 100) {
            refreshTicks = 0;
            refreshTelemetry();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_LEFT_SHIFT || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
                || keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.setScreen(null);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // No vanilla blur: the world remains sharp behind this operator overlay.
        graphics.fill(0, 0, this.width, this.height, 0x88050A0E);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xF00B151D);
        graphics.fill(left, top, left + PANEL_WIDTH, top + 34, 0xFF142B38);
        graphics.fill(left, top + 34, left + PANEL_WIDTH, top + 36, 0xFF38B9C9);
        graphics.drawString(font, "MANTAH CORP  //  ISLAND SECURITY CONTROL CENTRE",
                left + 14, top + 12, 0xFFEAF7FA, false);
        graphics.drawString(font, "NODE " + monitorPos.toShortString()
                        + "   |   NETWORK " + (cameraCount > 0 ? "ONLINE" : "STANDBY")
                        + "   |   OPERATOR MODE",
                left + 14, top + 76, 0xFF78D5E4, false);

        graphics.fill(left + 12, top + 102, left + PANEL_WIDTH - 12, top + 286, 0xFF101F29);
        graphics.fill(left + 12, top + 102, left + 15, top + 286, 0xFF38B9C9);

        switch (selectedTab) {
            case 1 -> renderCameras(graphics);
            case 2 -> renderDrones(graphics);
            case 3 -> renderBrads(graphics);
            case 4 -> renderAlerts(graphics);
            default -> renderOverview(graphics);
        }

        graphics.drawString(font, operatorMessage, left + 16, top + 289, 0xFFFFC56E, false);
        graphics.drawString(font, "MOUSE: SELECT / OPERATE     SHIFT: EXIT STATION",
                left + 16, top + 330, 0xFF9CB4BF, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderOverview(GuiGraphics g) {
        g.drawString(font, "ISLAND SECURITY OVERVIEW", left + 26, top + 116, 0xFFEAF7FA, false);
        drawMetric(g, "CAMERA NODES", String.valueOf(cameraCount), left + 28, top + 146);
        drawMetric(g, "BRAD-X UNITS", String.valueOf(brads.size()), left + 210, top + 146);
        drawMetric(g, "CONTAINMENT DRONES", String.valueOf(drones.size()), left + 392, top + 146);
        g.drawString(font, "PERIMETER MONITORING", left + 28, top + 214, 0xFF78D5E4, false);
        g.drawString(font, "Escape checks run on the server. Confirmed breaches trigger alerts for online staff.",
                left + 28, top + 234, 0xFFD4E2E8, false);
        g.drawString(font, "Select a section above to inspect units and issue control orders.",
                left + 28, top + 256, 0xFF9CB4BF, false);
    }

    private void renderCameras(GuiGraphics g) {
        g.drawString(font, "SECURITY CAMERA NETWORK", left + 26, top + 116, 0xFFEAF7FA, false);
        g.drawString(font, "CAMERAS IN 32-BLOCK LOCAL NETWORK: " + cameraCount,
                left + 28, top + 146, 0xFF78D5E4, false);
        g.drawString(font, cameraCount == 0 ? "NO CAMERA NODES DETECTED IN THIS AREA."
                : "CAMERA NODES DETECTED. PERIMETER SENSORS ARE REGISTERED SERVER-SIDE.",
                left + 28, top + 170, cameraCount == 0 ? 0xFFFFC56E : 0xFF9FE0B2, false);
        g.drawString(font, "Confirmed dinosaur escapes are broadcast to players by the server.",
                left + 28, top + 202, 0xFFD4E2E8, false);
        g.drawString(font, "Use REFRESH NETWORK to rescan nearby camera blocks.",
                left + 28, top + 226, 0xFF9CB4BF, false);
    }

    private void renderDrones(GuiGraphics g) {
        g.drawString(font, "CONTAINMENT DRONE OPERATIONS", left + 26, top + 116, 0xFFEAF7FA, false);
        g.drawString(font, "OWNED DRONES IN LOCAL SENSOR RANGE: " + drones.size(),
                left + 28, top + 146, 0xFF78D5E4, false);
        int y = top + 172;
        for (int i = 0; i < Math.min(5, drones.size()); i++) {
            CaptureDroneEntity drone = drones.get(i);
            String state = drone.isCaptured() ? "CONTAINMENT ACTIVE" : "STANDBY / DEPLOYING";
            g.drawString(font, "UNIT " + drone.getId() + "  //  " + state
                    + "  //  " + drone.blockPosition().toShortString(),
                    left + 28, y, 0xFFD4E2E8, false);
            y += 20;
        }
        if (drones.isEmpty()) g.drawString(font, "No owned drones detected near this station.",
                left + 28, y, 0xFFFFC56E, false);
    }

    private void renderBrads(GuiGraphics g) {
        g.drawString(font, "BRAD-X AUTONOMOUS UNIT CONTROL", left + 26, top + 116, 0xFFEAF7FA, false);
        g.drawString(font, "OWNED BRAD-X UNITS IN LOCAL SENSOR RANGE: " + brads.size(),
                left + 28, top + 146, 0xFF78D5E4, false);
        int y = top + 172;
        for (int i = 0; i < Math.min(5, brads.size()); i++) {
            BradEntity brad = brads.get(i);
            g.drawString(font, "BRAD #" + brad.getId() + "  //  " + brad.getOrderName()
                    + "  //  BATTERY " + brad.getBatteryPercent() + "%"
                    + "  //  " + brad.blockPosition().toShortString(),
                    left + 28, y, 0xFFD4E2E8, false);
            y += 20;
        }
        if (brads.isEmpty()) g.drawString(font, "No owned BRAD-X units detected near this station.",
                left + 28, y, 0xFFFFC56E, false);
    }

    private void renderAlerts(GuiGraphics g) {
        g.drawString(font, "PERIMETER ALERT SYSTEM", left + 26, top + 116, 0xFFEAF7FA, false);
        g.drawString(font, "SERVER-SIDE ESCAPE DETECTION: ACTIVE", left + 28, top + 146, 0xFF9FE0B2, false);
        g.drawString(font, "A breach is confirmed after consecutive perimeter scans.",
                left + 28, top + 176, 0xFFD4E2E8, false);
        g.drawString(font, "Confirmed escape alerts are sent to online players.",
                left + 28, top + 200, 0xFFD4E2E8, false);
        g.drawString(font, "This panel does not invent or cache unreceived incidents.",
                left + 28, top + 236, 0xFF9CB4BF, false);
    }

    private void drawMetric(GuiGraphics g, String label, String value, int x, int y) {
        g.fill(x, y, x + 150, y + 54, 0xFF1A303C);
        g.drawString(font, label, x + 10, y + 10, 0xFF9CB4BF, false);
        g.drawString(font, value, x + 10, y + 29, 0xFFEAF7FA, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
