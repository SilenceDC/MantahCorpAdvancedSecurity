package com.mantahcorp.technology.client;

import com.mantahcorp.technology.entity.BradEntity;
import com.mantahcorp.technology.entity.CaptureDroneEntity;
import com.mojang.brigadier.arguments.StringArgumentType;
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

/** Responsive, non-overlapping command tablet. World/entity queries are tick-cached, never run in render(). */
public final class CommandTabletScreen extends Screen {
    private static final int PANEL_W = 540, PANEL_H = 330;
    private final List<BradEntity> brads = new ArrayList<>();
    private int selectedId = -1, selectedWaypoint, left, top, cachedDroneCount, droneRefreshTicks = 19, lastRouteCount = -1;
    private EditBox routeName;

    public CommandTabletScreen() { super(Component.literal("Mantah Corp Command Tablet")); }

    @Override protected void init() {
        left = Math.max(8, (width - PANEL_W) / 2);
        top = Math.max(8, (height - PANEL_H) / 2);
        refreshBrads();
        if (selectedId != -1 && selectedBrad() == null) selectedId = -1;
        if (selectedId == -1 && !brads.isEmpty()) selectedId = brads.get(0).getId();
        addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose())
                .bounds(left + PANEL_W - 25, top + 7, 18, 18).build());

        addButton("ALL OWNED UNITS", left + 12, top + 48, 146, 19, () -> { selectedId = -1; selectedWaypoint = 0; rebuild(); });
        int shown = 0;
        for (BradEntity brad : brads) {
            if (shown >= 5) break;
            final int id = brad.getId();
            String label = (id == selectedId ? "> " : "") + "BRAD #" + id + " [" + brad.getOrderName() + "]";
            addButton(label, left + 12, top + 72 + shown * 22, 146, 20, () -> { selectedId = id; selectedWaypoint = 0; rebuild(); });
            shown++;
        }

        routeName = new EditBox(font, left + 174, top + 45, 352, 20, Component.literal("Patrol name"));
        routeName.setMaxLength(32);
        BradEntity selected = selectedBrad();
        lastRouteCount = selected == null ? -1 : selected.getPatrolWaypointCount();
        routeName.setValue(selected == null ? "" : selected.getPatrolName());
        addRenderableWidget(routeName);

        if (selected != null) {
            List<BlockPos> points = selected.getPatrolWaypoints();
            for (int i = 0; i < Math.min(points.size(), 5); i++) {
                final int index = i;
                BlockPos pos = points.get(i);
                addButton((index == selectedWaypoint ? "> " : "") + (index + 1) + ". " + pos.toShortString(),
                        left + 174, top + 72 + i * 21, 352, 19, () -> { selectedWaypoint = index; rebuild(); });
            }
        }

        int y = top + 184;
        addButton("Add map point", left + 174, y, 92, 20, this::addWaypoint);
        addButton("Remove", left + 270, y, 62, 20, () -> run("remove " + selectedId + " " + selectedWaypoint));
        addButton("Move up", left + 336, y, 64, 20, () -> moveWaypoint(-1));
        addButton("Move down", left + 404, y, 72, 20, () -> moveWaypoint(1));
        addButton("Clear", left + 480, y, 46, 20, () -> run("clear " + selectedId));

        addButton("Save route name", left + 174, top + 208, 112, 20,
                () -> run("rename " + selectedId + " " + StringArgumentType.escapeIfRequired(routeName.getValue())));
        addButton("Assign patrol", left + 292, top + 208, 234, 20, () -> run("patrol " + selectedId));

        addButton("Tracking map", left + 12, top + 248, 112, 20,
                () -> minecraft.setScreen(new TrackingScreen()));
        addButton("Move drones to aimed block", left + 130, top + 248, 190, 20, this::sendDronesToAimedBlock);
        addButton("Recall drones", left + 326, top + 248, 104, 20, () -> run("recalldrones"));
        addButton("Security monitor help", left + 436, top + 248, 90, 20, () ->
                minecraft.player.displayClientMessage(Component.literal("Use the Security Connector: click a monitor first, then the camera or station."), false));

        addButton("Follow", left + 12, top + 282, 70, 20, () -> run("follow " + selectedId));
        addButton("Hold", left + 86, top + 282, 62, 20, () -> run("hold " + selectedId));
        addButton("Return dock", left + 152, top + 282, 88, 20, () -> run("returndock " + selectedId));
        addButton("Recall BRAD", left + 244, top + 282, 92, 20, () -> run("recall " + selectedId));
        addButton("Choose dinosaur", left + 340, top + 282, 110, 20,
                () -> minecraft.setScreen(new DinosaurSelectionScreen(this)));
        addButton("Reload units", left + 454, top + 282, 72, 20, () -> { refreshBrads(); rebuild(); });
    }

    private void addButton(String label, int x, int y, int w, int h, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, h).build());
    }
    private void refreshBrads() {
        brads.clear();
        if (minecraft == null || minecraft.player == null || minecraft.level == null) return;
        var player = minecraft.player;
        brads.addAll(player.level().getEntitiesOfClass(BradEntity.class,
                player.getBoundingBox().inflate(96.0D), b -> b.isAlive() && b.isOwnedBy(player)));
        brads.sort((a,b) -> Integer.compare(a.getId(), b.getId()));
    }
    private void refreshDroneCount() {
        if (minecraft == null || minecraft.player == null || minecraft.level == null) { cachedDroneCount = 0; return; }
        var player = minecraft.player;
        var owner = player.getUUID();
        cachedDroneCount = player.level().getEntitiesOfClass(CaptureDroneEntity.class,
                player.getBoundingBox().inflate(64.0D, 32.0D, 64.0D), d -> owner.equals(d.getOwnerUuid())).size();
    }
    private BradEntity selectedBrad() {
        for (BradEntity brad : brads) if (brad.getId() == selectedId) return brad;
        return null;
    }
    private void rebuild() { clearWidgets(); init(); }
    private void run(String command) {
        if (minecraft != null && minecraft.player != null) minecraft.player.connection.sendCommand("mctech " + command);
    }
    private void sendDronesToAimedBlock() {
        if (minecraft == null || minecraft.player == null) return;
        BlockPos destination = minecraft.player.blockPosition().below();
        HitResult hit = minecraft.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) destination = blockHit.getBlockPos().above();
        run("dronegoto -1 " + destination.getX() + " " + destination.getY() + " " + destination.getZ());
    }
    private void addWaypoint() {
        if (minecraft == null || minecraft.player == null) return;
        BlockPos pos = minecraft.player.blockPosition().below();
        HitResult hit = minecraft.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) pos = blockHit.getBlockPos().above();
        run("add " + selectedId + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
        rebuild();
    }
    private void moveWaypoint(int delta) {
        BradEntity brad = selectedBrad();
        if (brad == null) return;
        int target = selectedWaypoint + delta;
        if (target < 0 || target >= brad.getPatrolWaypointCount()) return;
        run("move " + selectedId + " " + selectedWaypoint + " " + target);
        selectedWaypoint = target;
        rebuild();
    }
    @Override public void tick() {
        super.tick();
        if (++droneRefreshTicks >= 20) { droneRefreshTicks = 0; refreshDroneCount(); }
        BradEntity selected = selectedBrad();
        int count = selected == null ? -1 : selected.getPatrolWaypointCount();
        if (selected != null && count != lastRouteCount) {
            selectedWaypoint = Math.min(selectedWaypoint, Math.max(0, count - 1));
            rebuild();
        }
    }
    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g, mx, my, partial);
        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xF5101820);
        g.fill(left, top, left + PANEL_W, top + 32, 0xFF203746);
        g.fill(left + 8, top + 36, left + 162, top + 238, 0xFF111F29);
        g.fill(left + 168, top + 36, left + 532, top + 238, 0xFF111F29);
        g.drawString(font, "MANTAH CORP  //  AUTONOMOUS SECURITY CONTROL", left + 12, top + 12, 0xFFE7F4FA, false);
        g.drawString(font, "OWNED BRAD UNITS", left + 12, top + 38, 0xFF8FD3E8, false);
        g.drawString(font, "PATROL ROUTE EDITOR", left + 174, top + 31, 0xFF8FD3E8, false);
        BradEntity selected = selectedBrad();
        if (selected == null) {
            g.drawString(font, "No owned BRAD units nearby.", left + 174, top + 82, 0xFFFFC56E, false);
            g.drawString(font, "Deploy one with a BRAD beacon.", left + 174, top + 98, 0xFFB8C6CE, false);
        } else {
            g.drawString(font, "BRAD #" + selected.getId() + "  " + selected.getOrderName()
                    + "  BATTERY " + selected.getBatteryPercent() + "%", left + 174, top + 61, 0xFFE7F4FA, false);
            g.drawString(font, "PATROL: " + selected.getPatrolName() + "  |  "
                    + selected.getPatrolWaypointCount() + "/32 waypoints", left + 174, top + 174, 0xFFB8C6CE, false);
        }
        g.drawString(font, "Owned containment drones nearby: " + cachedDroneCount, left + 14, top + 222, 0xFFB8C6CE, false);
        g.drawString(font, "Map, patrol, unit and drone controls are separated into clear rows.", left + 174, top + 232, 0xFF8499A5, false);
        super.render(g, mx, my, partial);
    }
    @Override public boolean isPauseScreen() { return false; }
}
