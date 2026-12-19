package com.mantahcorp.technology.client;

import com.mantahcorp.technology.client.climate.ClientDomeState;
import com.mantahcorp.technology.client.climate.AdvancedWeatherBridge;
import com.mantahcorp.technology.client.climate.DomeObservation;
import com.mantahcorp.technology.dome.climate.ClimatePreset;
import com.mantahcorp.technology.dome.climate.WeatherMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Dome climate and observation controls, opened from the MC Command Tablet. Climate, weather, the
 * climate switch and the artificial sky switch send the server commands /mctech dome climate|weather|
 * active|sky (allowed for the player who built the dome and for operators). Choosing dinosaurs to watch
 * on the big screen in the sky is client-only.
 */
public final class ClimateControlScreen extends Screen {
    private static final int MAX_W = 420;
    private static final int MAX_H = 290;
    private final Screen parent;
    private int panelW;
    private int panelH;
    private int left;
    private int top;
    private int builtVersion = -1;
    private boolean liveAvailable;
    private int climateLabelY;
    private int weatherLabelY;
    private int togglesLabelY;
    private int observeLabelY;
    private int page;
    private java.util.UUID selectedId;

    private ClientDomeState.ClientDome selectedDome() {
        var domes = ClientDomeState.domes();
        return domes.stream().filter(d -> d.id().equals(selectedId)).findFirst()
                .orElseGet(() -> domes.isEmpty() ? null : domes.getFirst());
    }

    private void nextDome() {
        var domes = ClientDomeState.domes();
        if (domes.isEmpty()) return;
        selectedId = domes.get((domes.indexOf(selectedDome()) + 1) % domes.size()).id();
        page = 0;
        rebuild();
    }
    private String notice = "";

    public ClimateControlScreen(Screen parent) {
        super(Component.literal("Dome Climate Control"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.panelW = Math.min(MAX_W, this.width - 8);
        this.panelH = Math.min(MAX_H, this.height - 8);
        this.left = (this.width - panelW) / 2;
        this.top = (this.height - panelH) / 2;
        this.builtVersion = ClientDomeState.syncVersion();

        addRenderableWidget(Button.builder(Component.literal("\u00d7"), b -> onClose())
                .bounds(left + panelW - 25, top + 7, 18, 18).build(ConsoleButton::new));

        ClientDomeState.ClientDome dome = selectedDome();
        if (dome != null && ClientDomeState.domes().size() > 1) {
            flow(left + panelW - 95, top + 29, "Next dome", this::nextDome);
        }
        int y = top + 58;
        if (dome != null && dome.ready()) {
            climateLabelY = y - 12;
            int x = left + 10;
            for (ClimatePreset preset : ClimatePreset.values()) {
                String label = (dome.preset() == preset ? "\u00bb " : "") + capitalise(preset.id);
                x = flow(x, y, label, () -> run("dome climate " + preset.id));
            }
            y += 32;
            weatherLabelY = y - 12;
            x = left + 10;
            liveAvailable = AdvancedWeatherBridge.sample(dome.preset()) != null;
            for (WeatherMode mode : WeatherMode.values()) {
                if (mode == WeatherMode.LIVE && !liveAvailable) continue;
                String effect = switch (mode) {
                    case STORM -> dome.preset() == ClimatePreset.DESERT ? "Sandstorm" : dome.preset().snow ? "Blizzard" : "Storm";
                    case RAIN -> dome.preset().snow ? "Snow" : "Rain";
                    case LIVE -> "Live weather";
                    case CLEAR -> "Clear";
                };
                String label = (dome.weather() == mode ? "» " : "") + effect;
                x = flow(x, y, label, () -> run("dome weather " + mode.id));
            }
            y += 32;
            togglesLabelY = y - 12;
            final boolean climateOn = dome.active();
            final boolean skyOn = dome.sky();
            x = left + 10;
            x = flow(x, y, "Climate: " + (climateOn ? "ON" : "OFF"), () -> run("dome active " + !climateOn));
            flow(x, y, skyOn ? "Panels: Artificial sky" : "Panels: Glass", () -> run("dome sky " + !skyOn));
            y += 22;
            var wind = addRenderableWidget(new net.minecraft.client.gui.components.AbstractSliderButton(
                    left + 10, y, panelW - 84, 20, Component.empty(), dome.wind() / 360.0) {
                { updateMessage(); }
                public int degrees() { return (int)Math.round(value * 360); }
                protected void applyValue() {}
                protected void updateMessage() {
                    String[] compass = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
                    setMessage(Component.literal("From " + degrees() + "°  " + compass[((degrees()+22)/45)%8]));
                }
            });
            flow(left + panelW - 70, y, "Apply", () -> run("dome wind " + wind.degrees()));
            y += 23;
        } else {
            climateLabelY = -100;
            weatherLabelY = -100;
            togglesLabelY = -100;
            y += 34;
        }

        observeLabelY = y;
        y += 12;
        int bottomY = top + panelH - 28;
        int pages = 1;
        if (dome != null && dome.ready() && this.minecraft != null && this.minecraft.level != null && this.minecraft.player != null) {
            Vec3 here = this.minecraft.player.position();
            List<LivingEntity> candidates = DomeObservation.candidates(this.minecraft.level, dome.shape(), here);
            int rows = Math.max(1, Math.min(6, (bottomY - 4 - y) / 21));
            pages = Math.max(1, (candidates.size() + rows - 1) / rows);
            page = Math.min(page, pages - 1);
            candidates = candidates.subList(page * rows, candidates.size());
            for (int i = 0; i < Math.min(rows, candidates.size()); i++) {
                LivingEntity entity = candidates.get(i);
                final int id = entity.getId();
                boolean picked = DomeObservation.selected(dome.id()).contains(id);
                int distance = (int) Math.round(entity.position().distanceTo(here));
                String label = (picked ? "[x] " : "[  ] ") + DomeObservation.displayName(entity) + "   " + distance + " m";
                addRenderableWidget(Button.builder(Component.literal(label), b -> {
                    if (!DomeObservation.toggle(dome.id(), id)) {
                        notice = "Untick a dinosaur first.";
                    } else {
                        notice = "";
                    }
                    rebuild();
                }).bounds(left + 10, y + i * 21, panelW - 20, 19).build(ConsoleButton::new));
            }
        }

        int bx = left + 10;
        bx = flow(bx, bottomY, "Clear selection", () -> {
            if (dome != null) DomeObservation.selected(dome.id()).clear();
            notice = "";
            rebuild();
        });
        bx = flow(bx, bottomY, "Back", this::onClose);
        if (page > 0) bx = flow(bx, bottomY, "<", () -> { page--; rebuild(); });
        if (page + 1 < pages) flow(bx, bottomY, ">", () -> { page++; rebuild(); });
    }

    private int flow(int x, int y, String label, Runnable action) {
        int width = this.font.width(label) + 14;
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, width, 20).build(ConsoleButton::new));
        return x + width + 4;
    }

    private static String capitalise(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void run(String command) {
        if (this.minecraft != null && this.minecraft.player != null) {
            var dome = selectedDome();
            if (dome != null) this.minecraft.player.connection.sendCommand(
                    "mctech dome at " + dome.id() + " " + command.substring("dome ".length()));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (ClientDomeState.syncVersion() != builtVersion) {
            rebuild();
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xAA000000);
        graphics.fill(left, top, left + panelW, top + panelH, 0xF2101820);
        graphics.fill(left, top, left + panelW, top + 30, 0xFF203746);
        graphics.drawString(this.font, "MANTAH CORP  //  DOME CLIMATE CONTROL", left + 12, top + 11, 0xFFE7F4FA, false);

        ClientDomeState.ClientDome dome = selectedDome();
        if (dome == null) {
            graphics.drawString(this.font, "No dome has been built in this dimension.", left + 10, top + 36, 0xFFFFC56E, false);
            graphics.drawString(this.font, "An operator can build one with /mctech dome build.", left + 10, top + 48, 0xFFB8C6CE, false);
        } else {
            String status = dome.ready() ? "READY" : "BUILDING";
            graphics.drawString(this.font, this.font.plainSubstrByWidth(dome.name() + "  /  " + status + "  /  Alerts " + dome.breaches(), Math.max(50, panelW - 112)), left + 10, top + 36, 0xFFE7F4FA, false);
            if (!dome.ready()) {
                graphics.drawString(this.font, "Controls unlock when the dome is finished.", left + 10, top + 48, 0xFFFFC56E, false);
            }
        }
        if (climateLabelY > 0) {
            graphics.drawString(this.font, "CLIMATE", left + 10, climateLabelY, 0xFF8FD3E8, false);
            graphics.drawString(this.font, liveAvailable ? "WEATHER   /   Live follows Advanced Weather" : "WEATHER   /   Advanced Weather offline", left + 10, weatherLabelY, 0xFF8FD3E8, false);
            graphics.drawString(this.font, "PANELS   /   Glass lets you see outside", left + 10, togglesLabelY, 0xFF8FD3E8, false);
        }
        graphics.drawString(this.font, "NORTH SKY SCREEN  (" + (dome == null ? 0 : DomeObservation.selected(dome.id()).size()) + "/" + DomeObservation.MAX
                + ")   Select dinosaurs", left + 10, observeLabelY, 0xFF8FD3E8, false);
        if (!notice.isEmpty()) {
            graphics.drawString(this.font, notice, left + panelW - 134, top + 36, 0xFFFFC56E, false);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
