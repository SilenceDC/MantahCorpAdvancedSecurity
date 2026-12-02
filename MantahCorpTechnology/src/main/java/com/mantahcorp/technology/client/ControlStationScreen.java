package com.mantahcorp.technology.client;

import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Mouse-operated Mantah Corp operator console. The physical block is the 3D
 * workstation; this screen supplies its clickable operator display.
 */
public final class ControlStationScreen extends ResponsiveSecurityScreen {
    private static final int PANEL_W = 520;
    private static final int PANEL_H = 320;

    private final BlockPos monitorPos;
    private final List<BlockPos> monitors = new ArrayList<>();
    private final List<BlockPos> cameras = new ArrayList<>();

    private int left;
    private int top;
    private int selectedTab;
    private int activeDroneCount;
    private int refreshTicks;
    private String lastCommand = "SYSTEM READY // AWAITING OPERATOR INPUT";

    public ControlStationScreen(BlockPos monitorPos) {
        super(Component.literal("Mantah Corp // Island Security Control Centre"));
        this.monitorPos = monitorPos.immutable();
    }

    @Override
    protected void init() {
        setupResponsiveLayout(PANEL_W, PANEL_H);
        left = 0;
        top = 0;
        refreshNetwork();
        refreshDroneCount();

        addButton("OVERVIEW", 12, 40, 104, 22, () -> selectTab(0));
        addButton("DRONE OPS", 122, 40, 104, 22, () -> selectTab(1));
        addButton("CAMERAS", 232, 40, 104, 22, () -> selectTab(2));
        addButton("NETWORK", 342, 40, 104, 22, () -> selectTab(3));
        addButton("X", 480, 7, 26, 20, this::onClose);

        if (selectedTab == 0) {
            addButton("OPEN DRONE OPERATIONS", 16, 250, 190, 24, () -> selectTab(1));
            addButton("OPEN CAMERA NETWORK", 214, 250, 190, 24, () -> selectTab(2));
            addButton("REFRESH SYSTEMS", 412, 250, 94, 24, this::refreshAndRebuild);
        } else if (selectedTab == 1) {
            // Eight by eight mouse-operated destination surface.
            int gridX = 18;
            int gridY = 88;
            for (int z = 0; z < 8; z++) {
                for (int x = 0; x < 8; x++) {
                    final int worldX = monitorPos.getX() - 3 + x;
                    final int worldZ = monitorPos.getZ() - 3 + z;
                    String label = (x == 3 && z == 3) ? "+" : "·";
                    addButton(label, gridX + x * 19, gridY + z * 19, 17, 17,
                            () -> sendDestination(worldX, worldZ));
                }
            }
            addButton("DEPLOY ON AIMED DINOSAUR", 190, 90, 316, 24,
                    () -> sendCommand("mctech deploydrones"));
            addButton("MOVE SQUAD TO AIMED BLOCK", 190, 122, 316, 24,
                    this::sendDronesToAimedBlock);
            addButton("RECALL ALL DRONE SQUADS", 190, 154, 316, 24,
                    () -> sendCommand("mctech recalldrones"));
            addButton("REFRESH DRONE STATUS", 190, 186, 316, 24, () -> {
                refreshDroneCount();
                lastCommand = "Drone telemetry refreshed";
            });
        } else if (selectedTab == 2) {
            for (int i = 0; i < Math.min(cameras.size(), 6); i++) {
                final BlockPos camera = cameras.get(i);
                addButton("OPEN CAMERA " + (i + 1) + "  //  " + camera.toShortString(),
                        16, 88 + i * 27, 300, 22,
                        () -> minecraft.setScreen(new SecurityCameraScreen(camera)));
            }
            addButton("REFRESH CAMERA NETWORK", 342, 88, 164, 24, this::refreshAndRebuild);
        } else {
            addButton("RESCAN MONITOR ARRAY", 16, 250, 190, 24, this::refreshAndRebuild);
            addButton("RESCAN CAMERA NODES", 214, 250, 190, 24, this::refreshAndRebuild);
        }
    }

    private void addButton(String label, int x, int y, int width, int height, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.run())
                .bounds(left + x, top + y, width, height).build());
    }

    private void selectTab(int tab) {
        selectedTab = tab;
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void refreshAndRebuild() {
        refreshNetwork();
        refreshDroneCount();
        rebuild();
    }

    private void refreshNetwork() {
        monitors.clear();
        cameras.clear();
        if (minecraft == null || minecraft.level == null) return;

        List<BlockPos> queue = new ArrayList<>();
        queue.add(monitorPos);
        int minX = monitorPos.getX();
        int maxX = minX;
        int minZ = monitorPos.getZ();
        int maxZ = minZ;

        for (int i = 0; i < queue.size() && i < 64; i++) {
            BlockPos current = queue.get(i);
            if (monitors.contains(current) || !minecraft.level.hasChunkAt(current)
                    || !minecraft.level.getBlockState(current).is(ModBlocks.SECURITY_MONITOR.get())) {
                continue;
            }
            monitors.add(current.immutable());

            for (BlockPos next : List.of(current.east(), current.west(), current.north(), current.south())) {
                int nextMinX = Math.min(minX, next.getX());
                int nextMaxX = Math.max(maxX, next.getX());
                int nextMinZ = Math.min(minZ, next.getZ());
                int nextMaxZ = Math.max(maxZ, next.getZ());
                if (nextMaxX - nextMinX > 7 || nextMaxZ - nextMinZ > 7
                        || queue.contains(next) || monitors.contains(next)) {
                    continue;
                }
                if (minecraft.level.hasChunkAt(next)
                        && minecraft.level.getBlockState(next).is(ModBlocks.SECURITY_MONITOR.get())) {
                    minX = nextMinX;
                    maxX = nextMaxX;
                    minZ = nextMinZ;
                    maxZ = nextMaxZ;
                    queue.add(next);
                }
            }
        }

        if (monitors.isEmpty()) return;
        // Cameras are discovered within the same 8x8 horizontal network footprint.
        minX = monitors.stream().mapToInt(BlockPos::getX).min().orElse(monitorPos.getX());
        minZ = monitors.stream().mapToInt(BlockPos::getZ).min().orElse(monitorPos.getZ());
        maxX = minX + 7;
        maxZ = minZ + 7;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = monitorPos.getY() - 8; y <= monitorPos.getY() + 8; y++) {
                    BlockPos candidate = new BlockPos(x, y, z);
                    if (minecraft.level.hasChunkAt(candidate)
                            && minecraft.level.getBlockState(candidate).is(ModBlocks.SECURITY_CAMERA.get())) {
                        cameras.add(candidate.immutable());
                    }
                }
            }
        }
    }

    private void refreshDroneCount() {
        if (minecraft == null || minecraft.player == null || minecraft.level == null) {
            activeDroneCount = 0;
            return;
        }
        var player = minecraft.player;
        var owner = player.getUUID();
        activeDroneCount = player.level().getEntitiesOfClass(CaptureDroneEntity.class,
                player.getBoundingBox().inflate(96.0D, 48.0D, 96.0D),
                drone -> owner.equals(drone.getOwnerUuid())).size();
    }

    private void sendDestination(int x, int z) {
        int y = minecraft != null && minecraft.level != null
                ? minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z)
                : monitorPos.getY() + 1;
        sendCommand("mctech dronegoto -1 " + x + " " + y + " " + z);
        lastCommand = "NAVIGATION ORDER SENT  //  " + x + ", " + y + ", " + z;
    }

    private void sendDronesToAimedBlock() {
        if (minecraft == null || minecraft.player == null) return;
        BlockPos destination = minecraft.player.blockPosition().below();
        HitResult hit = minecraft.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            destination = blockHit.getBlockPos().above();
        }
        sendCommand("mctech dronegoto -1 " + destination.getX() + " "
                + destination.getY() + " " + destination.getZ());
        lastCommand = "AIMED DESTINATION UPLOADED";
    }

    private void sendCommand(String command) {
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.connection.sendCommand(command);
            lastCommand = "COMMAND SENT  //  " + command.toUpperCase(java.util.Locale.ROOT);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (++refreshTicks >= 40) {
            refreshTicks = 0;
            refreshDroneCount();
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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        beginResponsiveRender(graphics);
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xF5101820);
        graphics.fill(left, top, left + PANEL_W, top + 32, 0xFF203746);
        graphics.drawString(font, "MANTAH CORP  //  ISLAND SECURITY CONTROL CENTRE",
                left + 12, top + 12, 0xFFE7F4FA, false);

        if (selectedTab == 0) {
            graphics.drawString(font, "OPERATOR OVERVIEW", left + 16, top + 82, 0xFF8FD3E8, false);
            graphics.drawString(font, "MONITOR LINK: " + monitorPos.toShortString(),
                    left + 16, top + 108, 0xFFE7F4FA, false);
            graphics.drawString(font, "CONNECTED MONITORS: " + monitors.size(),
                    left + 16, top + 136, 0xFF55D8FF, false);
            graphics.drawString(font, "CAMERA NODES: " + cameras.size(),
                    left + 16, top + 160, 0xFFFFC56E, false);
            graphics.drawString(font, "OWNED CONTAINMENT DRONES: " + activeDroneCount,
                    left + 16, top + 184, 0xFF8FD3E8, false);
            graphics.drawString(font, "Select a console tab to operate the park systems.",
                    left + 16, top + 218, 0xFFB8C6CE, false);
        } else if (selectedTab == 1) {
            graphics.drawString(font, "DRONE NAVIGATION PAD  //  8 x 8",
                    left + 16, top + 72, 0xFF8FD3E8, false);
            graphics.drawString(font, "CLICK A GRID CELL TO SET THE SQUAD DESTINATION",
                    left + 190, top + 218, 0xFFB8C6CE, false);
            graphics.drawString(font, "ACTIVE UNITS: " + activeDroneCount,
                    left + 190, top + 242, 0xFFFFC56E, false);
        } else if (selectedTab == 2) {
            graphics.drawString(font, "CONNECTED CAMERA NODES",
                    left + 16, top + 72, 0xFF8FD3E8, false);
            graphics.drawString(font, "CAMERAS FOUND: " + cameras.size(),
                    left + 342, top + 128, 0xFFFFC56E, false);
            graphics.drawString(font, "Open a camera to view and refresh its dinosaur detection console.",
                    left + 342, top + 156, 0xFFB8C6CE, false);
            if (cameras.isEmpty()) {
                graphics.drawString(font, "NO CAMERA NODES FOUND IN THIS 8 x 8 NETWORK",
                        left + 16, top + 104, 0xFFFFC56E, false);
            } else if (cameras.size() > 6) {
                graphics.drawString(font, "+" + (cameras.size() - 6) + " more camera nodes",
                        left + 16, top + 264, 0xFFB8C6CE, false);
            }
        } else {
            graphics.drawString(font, "SECURITY NETWORK STATUS",
                    left + 16, top + 82, 0xFF8FD3E8, false);
            graphics.drawString(font, "NETWORK ROOT: " + monitorPos.toShortString(),
                    left + 16, top + 112, 0xFFE7F4FA, false);
            graphics.drawString(font, "MONITOR ARRAY SIZE: " + monitors.size() + " / 64 BLOCKS",
                    left + 16, top + 140, 0xFF55D8FF, false);
            graphics.drawString(font, "CAMERAS IN 8 x 8 FOOTPRINT: " + cameras.size(),
                    left + 16, top + 168, 0xFFFFC56E, false);
            graphics.drawString(font, "MAXIMUM FOOTPRINT: 8 BLOCKS WIDE x 8 BLOCKS DEEP",
                    left + 16, top + 198, 0xFFB8C6CE, false);
        }

        graphics.fill(left + 12, top + 286, left + 508, top + 310, 0xFF142A35);
        graphics.drawString(font, "STATUS: " + font.plainSubstrByWidth(lastCommand, 440),
                left + 18, top + 294, 0xFF9AB9C8, false);
        graphics.drawString(font, "SHIFT TO EXIT", left + 410, top + 270, 0xFFFFC56E, false);
        finishResponsiveRender(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
