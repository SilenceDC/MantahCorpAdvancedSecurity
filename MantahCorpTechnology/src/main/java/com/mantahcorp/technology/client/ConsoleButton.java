package com.mantahcorp.technology.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;

/** Retain native focus, input and narration while matching the operations console. */
final class ConsoleButton extends Button {
    ConsoleButton(Builder builder) { super(builder); }

    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY(), end = x + getWidth(), bottom = y + getHeight();
        boolean focused = active && isHoveredOrFocused();
        boolean selected = getMessage().getString().startsWith("»") || getMessage().getString().startsWith("[x]");
        int accent = selected ? 0xFF53E5BA : 0xFF75D8F4;
        g.fill(x,y,end,bottom,focused || selected ? accent : 0xFF345165);
        g.fill(x+1,y+1,end-1,bottom-1,focused ? 0xFF2C5367 : selected ? 0xFF163E40 : 0xFF192F3E);
        if (selected) g.fill(x,y,x+3,bottom,accent);
        renderString(g, Minecraft.getInstance().font, !active ? 0xFF728796 : selected ? accent : 0xFFE2F1F6);
    }
}
