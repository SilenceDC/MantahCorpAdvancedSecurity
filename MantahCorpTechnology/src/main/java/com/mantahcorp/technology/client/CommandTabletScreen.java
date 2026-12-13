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

/**
 * The MC Command Tablet. The panel now fits the window at any GUI scale, rows are laid out from the
 * bottom up so nothing overlaps, buttons size themselves to their text, and the background is a plain
 * dim instead of the blurred background, so text stays sharp and readable.
 */
public final class CommandTabletScreen extends Screen {
    private static final int MAX_W = 500;
    private static final int MAX_H = 310;
    private final List<BradEntity> brads = new ArrayList<>();
    private int selectedId = -1;
    private int selectedWaypoint = 0;
    private int panelW;
    private int panelH;
    private int left;
    private int top;
    private int droneInfoY;
    private int routeLabelY;
    private EditBox routeName;
    private int lastRouteCount = -1;
    private boolean initializedSelection;

    public CommandTabletScreen() {
        super(Component.literal("Mantah Corp Command Tablet"));
    }

    @Override
    protected void init() {
        this.panelW = Math.min(MAX_W, this.width - 8);
        this.panelH = Math.min(MAX_H, this.height - 8);
        this.left = (this.width - panelW) / 2;
        this.top = (this.height - panelH) / 2;
        refreshBrads();
        if (!initializedSelection) {
            if (!brads.isEmpty()) selectedId = brads.get(0).getId();
            initializedSelection = true;
        }
        addRenderableWidget(Button.builder(Component.literal("\u00d7"), b -> onClose())
                .bounds(left + panelW - 25, top + 7, 18, 18).build());

        // Rows are positioned from the bottom of the panel upwards so they can never overlap.
        int actionsY = top + panelH - 28;
        int toolsY = actionsY - 24;
        int controlsBY = toolsY - 24;
        int controlsAY = controlsBY - 24;
        routeLabelY = controlsAY - 13;

        // Left column: unit list.
        int listTop = top + 48;
        int leftW = 150;
        addRenderableWidget(Button.builder(Component.literal(selectedId == -1 ? "\u00bb ALL OWNED UNITS" : "ALL OWNED UNITS"), b -> {
            selectedId = -1;
            selectedWaypoint = 0;
            rebuild();
        }).bounds(left + 10, listTop, leftW, 19).build());
        int maxRows = Math.max(1, Math.min(5, (toolsY - 18 - (listTop + 22)) / 21));
        int shown = 0;
        for (BradEntity brad : brads) {
            if (shown >= maxRows) break;
            final int id = brad.getId();
            String label = (id == selectedId ? "\u00bb " : "") + "BRAD-X #" + id + "  [" + brad.getOrderName() + "]";
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                selectedId = id;
                selectedWaypoint = 0;
                rebuild();
            }).bounds(left + 10, listTop + 22 + shown * 21, leftW, 19).build());
            shown++;
        }
        droneInfoY = listTop + 22 + shown * 21 + 4;

        // Right column: patrol route editor.
        int rightX = left + 170;
        int rightW = panelW - 180;
        routeName = new EditBox(this.font, rightX, top + 45, rightW, 20, Component.literal("Patrol name"));
        routeName.setMaxLength(32);
        BradEntity selected = selectedBrad();
        lastRouteCount = selected == null ? -1 : selected.getPatrolWaypointCount();
        routeName.setValue(selected == null ? "" : selected.getPatrolName());
        addRenderableWidget(routeName);

        if (selected != null) {
            List<BlockPos> points = selected.getPatrolWaypoints();
            int rows = Math.max(1, Math.min(6, (routeLabelY - 4 - (top + 82)) / 19));
            for (int i = 0; i < Math.min(points.size(), rows); i++) {
                final int index = i;
                BlockPos pos = points.get(i);
                String marker = index == selectedWaypoint ? "\u00bb " : "";
                String label = marker + (index + 1) + ".  " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
                addRenderableWidget(Button.builder(Component.literal(label), b -> {
                    selectedWaypoint = index;
                    rebuild();
                }).bounds(rightX, top + 82 + i * 19, rightW, 18).build());
            }
        }

        int x = rightX;
        x = flow(x, controlsAY, "Add point", () -> addWaypoint());
        x = flow(x, controlsAY, "Remove", () -> runSelected("remove " + selectedId + " " + selectedWaypoint));
        x = flow(x, controlsAY, "Up", () -> moveWaypoint(-1));
        x = flow(x, controlsAY, "Down", () -> moveWaypoint(1));
        flow(x, controlsAY, "Clear", () -> runSelected("clear " + selectedId));

        int afterSave = flow(rightX, controlsBY, "Save name", () ->
                run("rename " + selectedId + " " + StringArgumentType.escapeIfRequired(routeName.getValue())));
        int assignW = Math.max(60, left + panelW - 10 - afterSave);
        addRenderableWidget(Button.builder(Component.literal("Make / Assign Patrol"), b -> run("patrol " + selectedId))
                .bounds(afterSave, controlsBY, assignW, 20).build());

        // Tools row.
        int tx = left + 10;
        tx = flow(tx, toolsY, "Tracking map", () -> {
            if (this.minecraft != null) this.minecraft.setScreen(new TrackingScreen());
        });
        tx = flow(tx, toolsY, "Recall drones", () -> run("recalldrones"));
        tx = flow(tx, toolsY, "Drones to aimed block", () -> sendDronesToAimedBlock());
        flow(tx, toolsY, "DOME CLIMATE", () -> {
            if (this.minecraft != null) this.minecraft.setScreen(new ClimateControlScreen(this));
        });

        // BRAD actions row.
        int ax = left + 10;
        ax = flow(ax, actionsY, "Follow", () -> run("follow " + selectedId));
        ax = flow(ax, actionsY, "Hold", () -> run("hold " + selectedId));
        ax = flow(ax, actionsY, "Return dock", () -> run("returndock " + selectedId));
        ax = flow(ax, actionsY, "Recall BRAD", () -> run("recall " + selectedId));
        flow(ax, actionsY, "Choose dinosaur", () -> {
            if (this.minecraft != null) this.minecraft.setScreen(new DinosaurSelectionScreen(this));
        });
    }

    /** Adds a button as wide as its text needs and returns the x position for the next one. */
    private int flow(int x, int y, String label, Runnable action) {
        int width = this.font.width(label) + 14;
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, width, 20).build());
        return x + width + 4;
    }

    private void refreshBrads() {
        brads.clear();
        if (this.minecraft == null || this.minecraft.player == null) return;
        brads.addAll(this.minecraft.player.level().getEntitiesOfClass(BradEntity.class,
                this.minecraft.player.getBoundingBox().inflate(96.0D), b -> b.isOwnedBy(this.minecraft.player)));
        brads.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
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
        BradEntity selected = selectedBrad();
        int count = selected == null ? -1 : selected.getPatrolWaypointCount();
        if (selected != null && count != lastRouteCount) {
            selectedWaypoint = Math.min(selectedWaypoint, Math.max(0, count - 1));
            rebuild();
        }
    }

    /**
     * Everything that is not a widget is drawn here, before the widgets. Overriding this (and not
     * calling super) replaces the blurred background with a plain dim, which is what made the text hard
     * to read before.
     */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xAA000000);
        graphics.fill(left, top, left + panelW, top + panelH, 0xF2101820);
        graphics.fill(left, top, left + panelW, top + 30, 0xFF203746);
        graphics.drawString(this.font, "MANTAH CORP  //  AUTONOMOUS SECURITY CONTROL", left + 12, top + 11, 0xFFE7F4FA, false);
        graphics.drawString(this.font, "DEPLOYED BRAD-X UNITS", left + 10, top + 34, 0xFF8FD3E8, false);
        graphics.drawString(this.font, "PATROL ROUTE EDITOR", left + 170, top + 34, 0xFF8FD3E8, false);
        BradEntity selected = selectedBrad();
        if (selected == null) {
            graphics.drawString(this.font, "No owned BRAD-X units in range.", left + 170, top + 83, 0xFFFFC56E, false);
            graphics.drawString(this.font, "Use a BRAD-X deployment beacon to deploy one.", left + 170, top + 98, 0xFFB8C6CE, false);
        } else {
            graphics.drawString(this.font, "Selected: #" + selected.getId() + "  |  " + selected.getOrderName()
                    + "  |  Battery " + selected.getBatteryPercent() + "%", left + 170, top + 68, 0xFFE7F4FA, false);
            graphics.drawString(this.font, "Route: " + selected.getPatrolName() + "  |  "
                    + selected.getPatrolWaypointCount() + "/32 waypoints", left + 170, routeLabelY, 0xFFB8C6CE, false);
        }
        int droneCount = this.minecraft != null && this.minecraft.player != null
                ? this.minecraft.player.level().getEntitiesOfClass(com.mantahcorp.technology.entity.CaptureDroneEntity.class,
                    this.minecraft.player.getBoundingBox().inflate(128.0D, 64.0D, 128.0D),
                    d -> this.minecraft.player.getUUID().equals(d.getOwnerUuid())).size() : 0;
        graphics.drawString(this.font, "Drones nearby: " + droneCount, left + 10, droneInfoY, 0xFFB8C6CE, false);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
