package com.mantahcorp.technology.client;

import com.mantahcorp.technology.entity.BradEntity;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;

public final class CommandTabletScreen extends Screen {
    private static final int PANEL_W = 500;
    private static final int PANEL_H = 310;
    private final List<BradEntity> brads = new ArrayList<>();
    private int selectedId = -1;
    private int selectedWaypoint = 0;
    private int left;
    private int top;
    private EditBox routeName;
    private int lastRouteCount = -1;
    private boolean initializedSelection;
    // Rendering runs every frame; keep world queries out of render() and refresh this cache at 1 Hz.
    private int cachedDroneCount;
    private int droneCountRefreshTicks = 19;

    public CommandTabletScreen() {
        super(Component.literal("Mantah Corp Command Tablet"));
    }

    @Override
    protected void init() {
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;
        refreshBrads();
        if (!initializedSelection) {
            if (!brads.isEmpty()) selectedId = brads.get(0).getId();
            initializedSelection = true;
        }
        addRenderableWidget(Button.builder(Component.literal("×"), b -> onClose())
                .bounds(left + PANEL_W - 25, top + 7, 18, 18).build());

        int rowY = top + 48;
        addRenderableWidget(Button.builder(Component.literal(selectedId == -1 ? "» ALL OWNED UNITS" : "ALL OWNED UNITS"), b -> {
            selectedId = -1;
            selectedWaypoint = 0;
            rebuild();
        }).bounds(left + 12, rowY, 145, 19).build());
        int shown = 0;
        for (BradEntity brad : brads) {
            if (shown >= 5) break;
            final int id = brad.getId();
            String label = (id == selectedId ? "» " : "") + "BRAD-X #" + id + "  [" + brad.getOrderName() + "]";
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                selectedId = id;
                selectedWaypoint = 0;
                rebuild();
            }).bounds(left + 12, rowY + 22 + shown * 21, 145, 19).build());
            shown++;
        }

        routeName = new EditBox(this.font, left + 170, top + 45, 305, 20, Component.literal("Patrol name"));
        routeName.setMaxLength(32);
        BradEntity selected = selectedBrad();
        lastRouteCount = selected == null ? -1 : selected.getPatrolWaypointCount();
        routeName.setValue(selected == null ? "" : selected.getPatrolName());
        addRenderableWidget(routeName);

        if (selected != null) {
            List<BlockPos> points = selected.getPatrolWaypoints();
            for (int i = 0; i < Math.min(points.size(), 6); i++) {
                final int index = i;
                BlockPos pos = points.get(i);
                String marker = index == selectedWaypoint ? "» " : "";
                String label = marker + (index + 1) + ".  " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
                addRenderableWidget(Button.builder(Component.literal(label), b -> {
                    selectedWaypoint = index;
                    rebuild();
                }).bounds(left + 170, top + 72 + i * 19, 305, 18).build());
            }
        }

        int controlsY = top + 193;
        addButton("Add point", left + 170, controlsY, 70, () -> addWaypoint());
        addButton("Remove", left + 244, controlsY, 62, () -> runSelected("remove " + selectedId + " " + selectedWaypoint));
        addButton("Up", left + 310, controlsY, 42, () -> moveWaypoint(-1));
        addButton("Down", left + 356, controlsY, 52, () -> moveWaypoint(1));
        addButton("Clear", left + 412, controlsY, 63, () -> runSelected("clear " + selectedId));

        addButton("Save name", left + 170, controlsY + 25, 82, () -> {
            run("rename " + selectedId + " " + StringArgumentType.escapeIfRequired(routeName.getValue()));
        });
        addButton("Make / Assign Patrol", left + 258, controlsY + 25, 217, () -> run("patrol " + selectedId));

        int actionsY = top + 258;
        addButton("Follow", left + 12, actionsY, 66, () -> run("follow " + selectedId));
        addButton("Hold", left + 82, actionsY, 60, () -> run("hold " + selectedId));
        addButton("Return dock", left + 146, actionsY, 86, () -> run("returndock " + selectedId));
        addButton("Recall BRAD", left + 236, actionsY, 90, () -> run("recall " + selectedId));
        addButton("Choose dinosaur", left + 330, actionsY, 88, () -> {
            if (this.minecraft != null) this.minecraft.setScreen(new DinosaurSelectionScreen(this));
        });
        addButton("Recall drones", left + 422, actionsY, 78, () -> run("recalldrones"));
        addButton("Tracking map", left + 12, top + 230, 112, () -> {
            if (this.minecraft != null) this.minecraft.setScreen(new TrackingScreen());
        });
        addButton("Move drones to aimed block", left + 130, top + 230, 190, () -> sendDronesToAimedBlock());
    }

    private void addButton(String label, int x, int y, int width, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, width, 20).build());
    }

    private void refreshBrads() {
        brads.clear();
        if (this.minecraft == null || this.minecraft.player == null) return;
        var player = this.minecraft.player;
        brads.addAll(player.level().getEntitiesOfClass(BradEntity.class,
                player.getBoundingBox().inflate(96.0D), b -> b.isOwnedBy(player)));
        brads.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
    }

    /** Performs a bounded, infrequent query; never call this from render(). */
    private void refreshDroneCount() {
        if (this.minecraft == null || this.minecraft.player == null) {
            cachedDroneCount = 0;
            return;
        }
        var player = this.minecraft.player;
        var searchArea = player.getBoundingBox().inflate(64.0D, 32.0D, 64.0D);
        var ownerId = player.getUUID();
        cachedDroneCount = player.level().getEntitiesOfClass(
                com.mantahcorp.technology.entity.CaptureDroneEntity.class,
                searchArea,
                drone -> ownerId.equals(drone.getOwnerUuid())
        ).size();
    }

    private BradEntity selectedBrad() {
        for (BradEntity brad : brads) if (brad.getId() == selectedId) return brad;
        return null;
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void run(String command) {
        if (this.minecraft != null && this.minecraft.player != null)
            this.minecraft.player.connection.sendCommand("mctech " + command);
    }

    private void runSelected(String command) { run(command); }

    private void sendDronesToAimedBlock() {
        if (this.minecraft == null || this.minecraft.player == null) return;
        BlockPos destination = this.minecraft.player.blockPosition().below();
        HitResult hit = this.minecraft.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK)
            destination = blockHit.getBlockPos().above();
        run("dronegoto -1 " + destination.getX() + " " + destination.getY() + " " + destination.getZ());
    }

    private void addWaypoint() {
        if (this.minecraft == null || this.minecraft.player == null) return;
        BlockPos pos = this.minecraft.player.blockPosition().below();
        HitResult hit = this.minecraft.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK)
            pos = blockHit.getBlockPos().above();
        run("add " + selectedId + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
        rebuild();
    }

    private void moveWaypoint(int delta) {
        BradEntity brad = selectedBrad();
        if (brad == null) return;
        int destination = selectedWaypoint + delta;
        if (destination < 0 || destination >= brad.getPatrolWaypointCount()) return;
        run("move " + selectedId + " " + selectedWaypoint + " " + destination);
        selectedWaypoint = destination;
        rebuild();
    }

    @Override
    public void tick() {
        super.tick();
        if (++droneCountRefreshTicks >= 20) {
            droneCountRefreshTicks = 0;
            refreshDroneCount();
        }
        BradEntity selected = selectedBrad();
        int count = selected == null ? -1 : selected.getPatrolWaypointCount();
        if (selected != null && count != lastRouteCount) {
            selectedWaypoint = Math.min(selectedWaypoint, Math.max(0, count - 1));
            rebuild();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xEE101820);
        graphics.fill(left, top, left + PANEL_W, top + 30, 0xFF203746);
        graphics.drawString(this.font, "MANTAH CORP  //  AUTONOMOUS SECURITY CONTROL", left + 12, top + 11, 0xFFE7F4FA, false);
        graphics.drawString(this.font, "DEPLOYED BRAD-X UNITS", left + 12, top + 34, 0xFF8FD3E8, false);
        graphics.drawString(this.font, "PATROL ROUTE EDITOR", left + 170, top + 31, 0xFF8FD3E8, false);
        BradEntity selected = selectedBrad();
        if (selected == null) {
            graphics.drawString(this.font, "No owned BRAD-X units in range.", left + 170, top + 83, 0xFFFFC56E, false);
            graphics.drawString(this.font, "Use a BRAD-X deployment beacon to deploy one.", left + 170, top + 98, 0xFFB8C6CE, false);
        } else {
            graphics.drawString(this.font, "Selected: #" + selected.getId() + "  |  " + selected.getOrderName()
                    + "  |  Battery " + selected.getBatteryPercent() + "%", left + 170, top + 68, 0xFFE7F4FA, false);
            graphics.drawString(this.font, "Route: " + selected.getPatrolName() + "  |  "
                    + selected.getPatrolWaypointCount() + "/32 waypoints", left + 170, top + 181, 0xFFB8C6CE, false);
        }
        graphics.drawString(this.font, "Owned containment drones nearby: " + cachedDroneCount,
                left + 12, top + 216, 0xFFB8C6CE, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
