package com.otectus.immersivewool.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.otectus.immersivewool.ImmersiveWool;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Textured, tinted cuboids for station contents and motion: a bounded handful per station, never one per item. */
public final class RenderUtil {
    public static final ResourceLocation WHITE = ImmersiveWool.id("textures/entity/white.png");
    public static final ResourceLocation FIBER_RAW = ImmersiveWool.id("textures/entity/fiber_raw.png");
    public static final ResourceLocation FIBER_WET = ImmersiveWool.id("textures/entity/fiber_wet.png");
    public static final ResourceLocation FIBER_CLEAN = ImmersiveWool.id("textures/entity/fiber_clean.png");
    public static final ResourceLocation YARN = ImmersiveWool.id("textures/entity/yarn_wound.png");
    public static final ResourceLocation CLOTH = ImmersiveWool.id("textures/entity/cloth_weave.png");
    public static final ResourceLocation WOOD = ImmersiveWool.id("textures/entity/station_wood.png");
    public static final ResourceLocation WOOD_DARK = ImmersiveWool.id("textures/entity/station_wood_dark.png");
    public static final ResourceLocation TWINE = ImmersiveWool.id("textures/entity/twine.png");

    /** A box in block units (0..1), tinted with an RGB colour; the caller selects its material texture. */
    public static void box(PoseStack pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                           int rgb, int light, int overlay) {
        float r = ((rgb >> 16) & 0xFF) / 255F;
        float g = ((rgb >> 8) & 0xFF) / 255F;
        float b = (rgb & 0xFF) / 255F;
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        // -Y, +Y, -Z, +Z, -X, +X (top slightly brighter for a vanilla-like shade)
        quad(vc, m, n, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.5F, g * 0.5F, b * 0.5F, light, overlay, 0, -1, 0);
        quad(vc, m, n, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, light, overlay, 0, 1, 0);
        quad(vc, m, n, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r * 0.8F, g * 0.8F, b * 0.8F, light, overlay, 0, 0, -1);
        quad(vc, m, n, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, r * 0.8F, g * 0.8F, b * 0.8F, light, overlay, 0, 0, 1);
        quad(vc, m, n, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, r * 0.6F, g * 0.6F, b * 0.6F, light, overlay, -1, 0, 0);
        quad(vc, m, n, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r * 0.6F, g * 0.6F, b * 0.6F, light, overlay, 1, 0, 0);
    }

    /** A square-section beam between two points, used for low-cost mechanical linkages. */
    public static void beam(PoseStack pose, VertexConsumer vc, float x0, float y0, float z0,
                            float x1, float y1, float z1, float radius, int rgb, int light, int overlay) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length <= 0.0001F) return;
        pose.pushPose();
        pose.translate(x0, y0, z0);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, dx / length, dy / length, dz / length));
        box(pose, vc, -radius, 0, -radius, radius, length, radius, rgb, light, overlay);
        pose.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float r, float g, float b, int light, int overlay, float nx, float ny, float nz) {
        vertex(vc, m, n, ax, ay, az, 0, 1, r, g, b, light, overlay, nx, ny, nz);
        vertex(vc, m, n, bx, by, bz, 1, 1, r, g, b, light, overlay, nx, ny, nz);
        vertex(vc, m, n, cx, cy, cz, 1, 0, r, g, b, light, overlay, nx, ny, nz);
        vertex(vc, m, n, dx, dy, dz, 0, 0, r, g, b, light, overlay, nx, ny, nz);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v,
                               float r, float g, float b, int light, int overlay, float nx, float ny, float nz) {
        vc.vertex(m, x, y, z).color(r, g, b, 1F).uv(u, v).overlayCoords(overlay).uv2(light).normal(n, nx, ny, nz).endVertex();
    }

    private RenderUtil() {}
}
