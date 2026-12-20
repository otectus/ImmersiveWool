package com.otectus.immersivewool.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.otectus.immersivewool.config.ClientConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** Original native-density pixel art. Frames retain their corners; animation never writes simulation state. */
public final class GuiArt {
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

    private static ResourceLocation texture(String name) {
        return TEXTURES.computeIfAbsent(name, n -> new ResourceLocation("immersive_wool", "textures/gui/" + n + ".png"));
    }

    public static void sprite(GuiGraphics g, String name, int x, int y, int w, int h, int tw, int th) {
        RenderSystem.enableBlend();
        g.blit(texture(name), x, y, w, h, 0, 0, tw, th, tw, th);
    }

    public static void tint(GuiGraphics g, int rgb, float alpha) {
        g.setColor(((rgb >> 16) & 255) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F, alpha);
    }

    public static void reset(GuiGraphics g) { g.setColor(1, 1, 1, 1); }

    /** Nine slices, each a single quad. No per-pixel runtime drawing. */
    public static void frame(GuiGraphics g, String name, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        if (name.equals("paper") && (w == 189 || w == 286) && h == 94) {
            sprite(g, "paper_" + w + (Panels.highContrast() ? "_hc" : ""), x, y, w, h, w, h);
            return;
        }
        String themed = name + (Panels.highContrast() ? "_hc" : "");
        int b = Math.min(4, Math.min(w, h) / 2);
        int[] xs = {x, x + b, x + w - b}, ys = {y, y + b, y + h - b};
        int[] ws = {b, w - 2 * b, b}, hs = {b, h - 2 * b, b};
        int[] uv = {0, 4, 20}, size = {4, 16, 4};
        RenderSystem.enableBlend();
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
            if (ws[c] > 0 && hs[r] > 0) g.blit(texture(themed), xs[c], ys[r], ws[c], hs[r],
                    uv[c], uv[r], size[c], size[r], 24, 24);
        }
    }

    public static void icon(GuiGraphics g, String name, int x, int y) {
        sprite(g, name, x, y, 12, 12, 12, 12);
    }

    public static void rotated(GuiGraphics g, String name, float cx, float cy, int w, int h, int tw, int th, float radians) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotation(radians));
        sprite(g, name, -w / 2, -h / 2, w, h, tw, th);
        g.pose().popPose();
    }

    public static void cloth(GuiGraphics g, int x, int y, int w, int h, int color) {
        tint(g, color, 1);
        // Fixed-size repeats preserve visible over-under threads even in large cloth panels.
        for (int yy = 0; yy < h; yy += 16) for (int xx = 0; xx < w; xx += 32) {
            int cw = Math.min(32, w - xx), ch = Math.min(16, h - yy);
            g.blit(texture("cloth"), x + xx, y + yy, 0, 0, cw, ch, 32, 16);
        }
        reset(g);
    }

    public static void fill(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        tint(g, color, 1);
        for (int xx = 0; xx < w; xx += 16) {
            int cw = Math.min(16, w - xx);
            g.blit(texture("fill"), x + xx, y, cw, h, 0, 0, cw, 8, 16, 8);
        }
        reset(g);
    }

    public static void target(GuiGraphics g, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        for (int xx = 0; xx < w; xx += 8) {
            int cw = Math.min(8, w - xx);
            g.blit(texture("target"), x + xx, y, cw, h, 0, 0, cw, 12, 8, 12);
        }
    }

    public static void needle(GuiGraphics g, int x, int y, int h) {
        int w = Math.round(7 * ClientConfig.MARKER_SCALE.get().floatValue());
        sprite(g, "needle", x - w / 2, y, w, h, 7, 20);
    }

    public static void bobbin(GuiGraphics g, int x, int y, float progress, int color) {
        sprite(g, "bobbin", x, y, 18, 28, 18, 28);
        int width = Mth.clamp(Math.round(2 + 10 * progress), 2, 12);
        if (progress > 0) cloth(g, x + 9 - width / 2, y + 5, width, 18, color);
    }

    public static void vessel(GuiGraphics g, int x, int y, float fraction, float phase) {
        sprite(g, "vessel", x, y, 12, 46, 12, 46);
        int h = Mth.clamp(Math.round(38 * fraction), 0, 38);
        if (h == 0) return;
        int offset = ClientConfig.REDUCED_MOTION.get() ? 0 : ((int) phase / 3) % 16;
        for (int yy = 0; yy < h;) {
            int v = (yy + offset) % 16;
            int chunk = Math.min(h - yy, 16 - v);
            g.blit(texture("water"), x + 3, y + 42 - h + yy, 0, v, 6, chunk, 8, 16);
            yy += chunk;
        }
    }

    private GuiArt() {}
}
