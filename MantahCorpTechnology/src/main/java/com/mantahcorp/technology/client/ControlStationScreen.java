package com.mantahcorp.technology.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;
import org.lwjgl.glfw.GLFW;

/** Mouse-operated 8x8 drone destination pad linked to a nearby security monitor. */
public final class ControlStationScreen extends ResponsiveSecurityScreen {
    private final BlockPos monitorPos;
    private int left;
    private int top;
    private String lastCommand = "Awaiting operator input";

    public ControlStationScreen(BlockPos monitorPos) {
        super(Component.literal("Mantah Corp // Drone Control Station"));
        this.monitorPos = monitorPos.immutable();
    }

    @Override
    protected void init() {
        this.left = (this.width - 430) / 2;
        this.top = (this.height - 300) / 2;
        addRenderableWidget(Button.builder(Component.literal("CLOSE"), b -> onClose())
                .bounds(left + 346, top + 264, 72, 22).build());

        int gridX = left + 24;
        int gridY = top + 58;
        for (int z = 0; z < 8; z++) {
            for (int x = 0; x < 8; x++) {
                final int dx = x - 4;
                final int dz = z - 4;
                int worldX = monitorPos.getX() + dx;
                int worldZ = monitorPos.getZ() + dz;
                String label = (x == 4 && z == 4) ? "+" : ".";
                addRenderableWidget(Button.builder(Component.literal(label), b -> sendDestination(worldX, worldZ))
                        .bounds(gridX + x * 22, gridY + z * 22, 20, 20).build());
            }
        }
        addRenderableWidget(Button.builder(Component.literal("RECALL ALL DRONES"), b -> {
            sendCommand("mctech recalldrones");
            lastCommand = "Recall order sent to owned squads";
        }).bounds(left + 220, top + 82, 195, 22).build());
    }

    private void sendDestination(int x, int z) {
        int y = this.minecraft != null && this.minecraft.level != null
                ? this.minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z)
                : monitorPos.getY() + 1;
        sendCommand("mctech dronegoto -1 " + x + " " + y + " " + z);
        lastCommand = "Destination uploaded: " + x + ", " + y + ", " + z;
    }

    private void sendCommand(String command) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand(command);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_LEFT_SHIFT || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        beginResponsiveRender(graphics);
        graphics.fill(left, top, left + 430, top + 300, 0xEE101820);
        graphics.fill(left, top, left + 430, top + 32, 0xFF203746);
        graphics.drawString(font, "MANTAH CORP  //  REMOTE DRONE CONTROL", left + 12, top + 12, 0xFFE7F4FA, false);
        graphics.drawString(font, "MONITOR LINK: " + monitorPos.toShortString()
                + "  |  8 x 8 LOCAL NAVIGATION GRID", left + 18, top + 40, 0xFFFFA23A, false);
        graphics.drawString(font, "Click a grid cell to send owned containment squads to that position.",
                left + 220, top + 58, 0xFFE7F4FA, false);
        graphics.drawString(font, "Mouse control active  |  Press SHIFT to exit",
                left + 220, top + 112, 0xFF8FD3E8, false);
        graphics.drawString(font, lastCommand, left + 220, top + 148, 0xFFFFC56E, false);
        graphics.drawString(font, "Destination Y is set one block above the monitor level.",
                left + 220, top + 176, 0xFFB8C6CE, false);
        finishResponsiveRender(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
