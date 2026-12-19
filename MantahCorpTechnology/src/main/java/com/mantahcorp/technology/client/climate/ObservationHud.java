package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.dome.DomeShape;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * Draws up to three chosen dinosaurs on the dome sky: a panel pinned high on the inside of the dome in
 * the direction of the animal, with its name, health and stamina, plus a reticle and leader line to the
 * animal itself. It is drawn from the real entity data (nothing is invented), only while the player is
 * inside the dome, and costs nothing when nothing is selected.
 *
 * Health is the real health of the entity. Stamina is shown only if Jurassic Reborn exposes it;
 * otherwise the panel says it is not available.
 */
public final class ObservationHud {
    private static final int PANEL_W = 128;
    private static final int PANEL_H = 40;

    private ObservationHud() {}

    private record Panel(LivingEntity entity, int x, int y, int animalX, int animalY, boolean animalVisible) {}

    public static void render(GuiGraphics graphics, Minecraft minecraft) {
        List<Integer> ids = DomeObservation.selected();
        if (ids.isEmpty() || minecraft.level == null || minecraft.player == null) {
            return;
        }
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (dome == null || ClientDomeState.presenceWeight() < 0.5) {
            return;
        }
        DomeShape shape = dome.shape();
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 cameraPos = camera.getPosition();
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        double fov = minecraft.options.fov().get();

        List<Panel> panels = new ArrayList<>();
        Iterator<Integer> iterator = ids.iterator();
        while (iterator.hasNext()) {
            Entity entity = minecraft.level.getEntity(iterator.next());
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                iterator.remove();
                continue;
            }
            Vec3 animal = living.position().add(0.0, living.getBbHeight() * 0.5, 0.0);
            Vec3 base = new Vec3(shape.cx(), shape.cy(), shape.cz());
            Vec3 direction = animal.subtract(base);
            double horizontal = Math.sqrt(direction.x * direction.x + direction.z * direction.z);
            if (horizontal < 0.5) {
                direction = new Vec3(0.0, 1.0, 0.0);
                horizontal = 0.0;
            }
            // Lift the anchor so the panel hangs up in the sky, not down at the horizon.
            double lift = Math.max(direction.y, horizontal * 0.6 + 6.0);
            Vec3 shellDirection = new Vec3(direction.x, lift, direction.z);
            double shellDistance = Math.max(0.05, shape.normalisedDistance(base.x + shellDirection.x, base.y + shellDirection.y, base.z + shellDirection.z));
            Vec3 anchor = base.add(shellDirection.scale(0.94 / shellDistance));

            double[] anchorScreen = project(anchor, cameraPos, camera.getYRot(), camera.getXRot(), fov, width, height);
            if (anchorScreen == null) {
                continue;
            }
            double[] animalScreen = project(animal, cameraPos, camera.getYRot(), camera.getXRot(), fov, width, height);
            int px = (int) Math.max(4, Math.min(width - PANEL_W - 4, anchorScreen[0] - PANEL_W / 2.0));
            int py = (int) Math.max(4, Math.min(height - PANEL_H - 40, anchorScreen[1] - PANEL_H / 2.0));
            panels.add(new Panel(living, px, py,
                    animalScreen == null ? 0 : (int) animalScreen[0], animalScreen == null ? 0 : (int) animalScreen[1],
                    animalScreen != null));
        }

        panels.sort(Comparator.comparingInt(Panel::y));
        int lastBottom = Integer.MIN_VALUE;
        for (Panel panel : panels) {
            int y = Math.max(panel.y(), lastBottom + 4);
            y = Math.min(y, height - PANEL_H - 40);
            drawPanel(graphics, minecraft, panel, y);
            lastBottom = y + PANEL_H;
        }
    }

    private static void drawPanel(GuiGraphics graphics, Minecraft minecraft, Panel panel, int y) {
        LivingEntity entity = panel.entity();
        int x = panel.x();

        if (panel.animalVisible()) {
            graphics.renderOutline(panel.animalX() - 7, panel.animalY() - 7, 14, 14, 0xFF4FC3DC);
            drawLine(graphics, x + PANEL_W / 2, y + PANEL_H / 2, panel.animalX(), panel.animalY(), 0x884FC3DC);
        }

        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, 0xCC081822);
        graphics.renderOutline(x, y, PANEL_W, PANEL_H, 0xFF4FC3DC);

        String name = DomeObservation.displayName(entity);
        while (name.length() > 3 && minecraft.font.width(name) > PANEL_W - 8) {
            name = name.substring(0, name.length() - 2);
        }
        graphics.drawString(minecraft.font, name, x + 4, y + 3, 0xFFE7F4FA, false);

        float health = Math.max(0.0F, entity.getHealth());
        float maxHealth = Math.max(1.0F, entity.getMaxHealth());
        float fraction = Math.min(1.0F, health / maxHealth);
        int healthColor = fraction > 0.5F ? 0xFF4CD964 : fraction > 0.25F ? 0xFFFFC107 : 0xFFFF4D4D;
        bar(graphics, minecraft, x + 4, y + 15, PANEL_W - 8, "HP " + Math.round(health) + "/" + Math.round(maxHealth), fraction, healthColor);

        double[] stamina = JurassicRebornBridge.stamina(entity);
        if (stamina != null) {
            float staminaFraction = (float) Math.max(0.0, Math.min(1.0, stamina[0] / stamina[1]));
            bar(graphics, minecraft, x + 4, y + 27, PANEL_W - 8, "STA " + Math.round(stamina[0]) + "/" + Math.round(stamina[1]), staminaFraction, 0xFF4FC3DC);
        } else {
            graphics.drawString(minecraft.font, "STA not available", x + 4, y + 28, 0xFF8899A6, false);
        }
    }

    private static void bar(GuiGraphics graphics, Minecraft minecraft, int x, int y, int width, String label, float fraction, int color) {
        graphics.fill(x, y, x + width, y + 9, 0xFF1B2A33);
        graphics.fill(x, y, x + Math.round(width * fraction), y + 9, color);
        graphics.drawString(minecraft.font, label, x + 3, y + 1, 0xFFFFFFFF, true);
    }

    private static void drawLine(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
        int dx = x1 - x0;
        int dy = y1 - y0;
        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        if (steps == 0 || steps > 1500) {
            return;
        }
        for (int i = 0; i <= steps; i += 2) {
            int px = x0 + dx * i / steps;
            int py = y0 + dy * i / steps;
            graphics.fill(px, py, px + 1, py + 1, color);
        }
    }

    /** World point to GUI-scaled screen coordinates, or null if it is behind the camera. */
    private static double[] project(Vec3 point, Vec3 camera, float yawDegrees, float pitchDegrees, double fovDegrees, int width, int height) {
        double yaw = Math.toRadians(yawDegrees);
        double pitch = Math.toRadians(pitchDegrees);
        double sy = Math.sin(yaw);
        double cy = Math.cos(yaw);
        double sp = Math.sin(pitch);
        double cp = Math.cos(pitch);
        double fx = -sy * cp;
        double fy = -sp;
        double fz = cy * cp;
        double rx = -cy;
        double ry = 0.0;
        double rz = -sy;
        double ux = ry * fz - rz * fy;
        double uy = rz * fx - rx * fz;
        double uz = rx * fy - ry * fx;
        double dx = point.x - camera.x;
        double dy = point.y - camera.y;
        double dz = point.z - camera.z;
        double depth = dx * fx + dy * fy + dz * fz;
        if (depth < 0.1) {
            return null;
        }
        double right = dx * rx + dy * ry + dz * rz;
        double up = dx * ux + dy * uy + dz * uz;
        double tan = Math.tan(Math.toRadians(fovDegrees) / 2.0);
        double aspect = (double) width / (double) height;
        double nx = right / (depth * tan * aspect);
        double ny = up / (depth * tan);
        return new double[] {(nx * 0.5 + 0.5) * width, (0.5 - ny * 0.5) * height};
    }
}
