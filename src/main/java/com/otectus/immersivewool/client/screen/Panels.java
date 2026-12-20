package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.config.ClientConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;

import java.util.List;

/** Textured vanilla-density controls; high contrast changes framing without relying on colour alone. */
public final class Panels {
    public static boolean highContrast() {
        return ClientConfig.HIGH_CONTRAST.get();
    }

    public static int text() {
        return highContrast() ? 0xFFFFFF : 0x404040;
    }

    public static int dim() {
        return highContrast() ? 0xD0D0D0 : 0x514A40;
    }

    public static int warn() {
        return highContrast() ? 0xFF6060 : 0xA01818;
    }

    public static int good() {
        return highContrast() ? 0x60FF60 : 0x1E6B1E;
    }

    public static int accent() {
        return highContrast() ? 0xFFFF55 : 0x2D3F8F;
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        if (w == 300 && (h == 236 || h == 164) || w == 320 && h == 236 || w == 316 && h == 226)
            GuiArt.sprite(g, "panel_" + w + "_" + h + (highContrast() ? "_hc" : ""), x, y, w, h, w, h);
        else GuiArt.frame(g, "panel", x, y, w, h);
    }

    /** An 18x18 slot frame whose item area starts at (x, y). */
    public static void slot(GuiGraphics g, int x, int y) {
        GuiArt.sprite(g, highContrast() ? "slot_hc" : "slot", x - 1, y - 1, 18, 18, 18, 18);
    }

    public static void outputSlot(GuiGraphics g, int x, int y) {
        GuiArt.sprite(g, highContrast() ? "output_slot_hc" : "output_slot", x - 4, y - 4, 24, 24, 24, 24);
    }

    public static void header(GuiGraphics g, int x, int y, int w) {
        GuiArt.frame(g, "header", x + 3, y + 3, w - 6, 21);
    }

    /** Bounded copy with an ellipsis; the caller can expose the full text as a tooltip. */
    public static int bounded(GuiGraphics g, Font font, Component text, int x, int y, int width, int maxLines, int color) {
        List<FormattedCharSequence> lines = font.split(text, width);
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            if (i == maxLines - 1 && lines.size() > maxLines) {
                g.enableScissor(x, y, x + width - 9, y + 10);
                g.drawString(font, lines.get(i), x, y, color, false);
                g.disableScissor();
                g.drawString(font, "...", x + width - 9, y, color, false);
            } else g.drawString(font, lines.get(i), x, y, color, false);
            y += 10;
        }
        return y;
    }

    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        GuiArt.frame(g, "inset", x, y, w, h);
    }

    public static void bar(GuiGraphics g, int x, int y, int w, int h, float fraction, int color) {
        GuiArt.frame(g, "track", x, y, w, h);
        int filled = Mth.clamp(Math.round((w - 4) * fraction), 0, w - 4);
        GuiArt.fill(g, x + 2, y + 2, filled, h - 4, color);
    }

    /** Diagonal hatching inside a rectangle: the pattern that marks target zones. */
    public static void hatch(GuiGraphics g, int x, int y, int w, int h, int color) {
        for (int i = -h; i < w; i += 4) {
            for (int d = 0; d < h; d++) {
                int px = x + i + d;
                if (px >= x && px < x + w) g.fill(px, y + d, px + 1, y + d + 1, color);
            }
        }
    }

    /** Draws wrapped text; returns the y below it. */
    public static int wrapped(GuiGraphics g, Font font, Component text, int x, int y, int width, int color) {
        List<FormattedCharSequence> lines = font.split(text, width);
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    public static int lineCount(Font font, Component text, int width) {
        return font.split(text, width).size();
    }

    /** RGB of a vanilla colour for drawing threads and fleece. */
    public static int dyeRgb(DyeColor color) {
        float[] c = color.getTextureDiffuseColors();
        return ((int) (c[0] * 255) << 16) | ((int) (c[1] * 255) << 8) | (int) (c[2] * 255);
    }

    public static int darken(int rgb, float factor) {
        int r = (int) (((rgb >> 16) & 0xFF) * factor);
        int gr = (int) (((rgb >> 8) & 0xFF) * factor);
        int b = (int) ((rgb & 0xFF) * factor);
        return (r << 16) | (gr << 8) | b;
    }

    /** A 1-px line between two points (small GUI geometry: wheel spokes, strands). */
    public static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int argb) {
        int steps = (int) Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            float t = steps == 0 ? 0 : (float) i / steps;
            int px = Math.round(Mth.lerp(t, x0, x1));
            int py = Math.round(Mth.lerp(t, y0, y1));
            g.fill(px, py, px + 1, py + 1, argb);
        }
    }

    private Panels() {}
}
