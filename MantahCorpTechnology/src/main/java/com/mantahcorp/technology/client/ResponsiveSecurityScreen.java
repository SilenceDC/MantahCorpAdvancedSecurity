package com.mantahcorp.technology.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Shared scale-to-fit layout for Mantah Corp control screens.
 * Widgets are rendered in the same transformed coordinate space as the panel,
 * and mouse input is inverse-transformed so every button remains clickable.
 */
public abstract class ResponsiveSecurityScreen extends Screen {
    private float uiScale = 1.0F;
    private double uiOffsetX;
    private double uiOffsetY;

    protected ResponsiveSecurityScreen(Component title) {
        super(title);
    }

    protected final void setupResponsiveLayout(int baseWidth, int baseHeight) {
        float widthScale = Math.max(0.55F, (width - 16.0F) / baseWidth);
        float heightScale = Math.max(0.55F, (height - 16.0F) / baseHeight);
        uiScale = Math.min(1.0F, Math.min(widthScale, heightScale));
        uiOffsetX = (width - baseWidth * uiScale) / 2.0D;
        uiOffsetY = (height - baseHeight * uiScale) / 2.0D;
    }

    protected final void beginResponsiveRender(GuiGraphics graphics) {
        graphics.fill(0, 0, width, height, 0xC0081016);
        graphics.pose().pushPose();
        graphics.pose().translate(uiOffsetX, uiOffsetY, 0.0D);
        graphics.pose().scale(uiScale, uiScale, 1.0F);
    }

    /**
     * These control panels draw their own crisp backdrop. Do not invoke Screen's
     * default background renderer here: it applies Minecraft's menu blur effect.
     */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Intentionally empty. The panel background is drawn in beginResponsiveRender().
    }

    protected final void finishResponsiveRender(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, (int) Math.round(toUiX(mouseX)), (int) Math.round(toUiY(mouseY)), partialTick);
        graphics.pose().popPose();
    }

    private double toUiX(double x) { return (x - uiOffsetX) / uiScale; }
    private double toUiY(double y) { return (y - uiOffsetY) / uiScale; }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(toUiX(mouseX), toUiY(mouseY), button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(toUiX(mouseX), toUiY(mouseY), button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return super.mouseDragged(toUiX(mouseX), toUiY(mouseY), button, dragX / uiScale, dragY / uiScale);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return super.mouseScrolled(toUiX(mouseX), toUiY(mouseY), scrollX, scrollY);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(toUiX(mouseX), toUiY(mouseY));
    }
}
