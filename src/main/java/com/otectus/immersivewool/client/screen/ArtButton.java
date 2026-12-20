package com.otectus.immersivewool.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;

/** Keeps vanilla focus, keyboard activation, tooltip and narration behavior; replaces only the button face. */
public final class ArtButton extends Button {
    public ArtButton(Button.Builder builder) { super(builder); }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        GuiArt.frame(g, !active ? "button_disabled" : isHoveredOrFocused() ? "button_hover" : "button", getX(), getY(), width, height);
        if (isFocused()) g.renderOutline(getX() + 1, getY() + 1, width - 2, height - 2, 0xFFFFEBC0);
        if (getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents translated) {
            String key = translated.getKey();
            if (key.equals("tooltip.immersive_wool.scroll_up") || key.equals("tooltip.immersive_wool.scroll_down")) {
                GuiArt.icon(g, key.endsWith("up") ? "up" : "down", getX() + (width - 12) / 2, getY() + (height - 12) / 2);
                return;
            }
        }
        renderScrollingString(g, Minecraft.getInstance().font, 3, active ? 0xFFF6E3 : Panels.highContrast() ? 0xFFAAAAAA : 0xFF514A3C);
    }
}
