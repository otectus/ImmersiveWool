package com.otectus.immersivewool.client.station;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Cursor hover readout and subtle interactive reticle during station focus. */
public final class FocusCursor {
    private String zoneId = "";
    @Nullable
    private Component hoverLabel;
    private double pointerX;
    private double pointerY;
    private boolean dragging;

    public void setPointer(double x, double y) {
        this.pointerX = x;
        this.pointerY = y;
    }

    public double pointerX() {
        return pointerX;
    }

    public double pointerY() {
        return pointerY;
    }

    public void setHover(String zoneId, @Nullable Component label) {
        this.zoneId = zoneId == null ? "" : zoneId;
        this.hoverLabel = label;
    }

    public String zoneId() {
        return zoneId;
    }

    public boolean dragging() {
        return dragging;
    }

    public void setDragging(boolean dragging) {
        this.dragging = dragging;
    }

    public void renderReticle(GuiGraphics gfx, int screenW, int screenH, boolean showHints) {
        int cx = (int) Math.round(pointerX);
        int cy = (int) Math.round(pointerY);
        if (cx <= 0 || cy <= 0 || cx >= screenW || cy >= screenH) return;

        int ringColor = !zoneId.isEmpty() ? 0xE6FFE8B0 : 0xB0FFFFFF;
        if (dragging) ringColor = 0xFFF7C96B;

        int r = dragging ? 4 : (!zoneId.isEmpty() ? 5 : 3);
        gfx.fill(cx - r, cy, cx - 1, cy + 1, ringColor);
        gfx.fill(cx + 2, cy, cx + r + 1, cy + 1, ringColor);
        gfx.fill(cx, cy - r, cx + 1, cy - 1, ringColor);
        gfx.fill(cx, cy + 2, cx + 1, cy + r + 1, ringColor);

        if (showHints && hoverLabel != null && !hoverLabel.getString().isEmpty()) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            int w = font.width(hoverLabel);
            int tx = Math.min(screenW - w - 8, cx + 10);
            int ty = Math.max(8, cy - 12);
            gfx.fill(tx - 3, ty - 2, tx + w + 3, ty + 10, 0x8814100C);
            gfx.drawString(font, hoverLabel, tx, ty, 0xFFF4EFE4, false);
        }
    }

    public void reset() {
        zoneId = "";
        hoverLabel = null;
        dragging = false;
    }
}
