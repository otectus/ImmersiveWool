package com.otectus.immersivewool.client.station;

import com.mojang.blaze3d.platform.Window;
import com.otectus.immersivewool.station.StationFrame;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Unprojects GUI pointer coordinates into 3D world and station-local rays.
 * Matrices MUST be captured during {@code RenderLevelStageEvent.Stage.AFTER_SKY}.
 */
public final class PointerRay {
    private static final Matrix4f INV_VP = new Matrix4f();
    private static Vec3 camPos = Vec3.ZERO;
    private static Vec3 camLook = new Vec3(0, 0, 1);
    private static boolean valid;

    private PointerRay() {}

    public static void capture(Camera camera, Matrix4f modelView, Matrix4f projection) {
        if (camera == null || modelView == null || projection == null) return;
        camPos = camera.getPosition();
        Vector3f look = camera.getLookVector();
        camLook = new Vec3(look.x(), look.y(), look.z());
        Matrix4f vp = new Matrix4f(projection).mul(modelView);
        if (Math.abs(vp.determinant()) > 1.0e-7f) {
            vp.invert(INV_VP);
            valid = true;
        }
    }

    public static void clear() {
        valid = false;
    }

    public record Ray(Vec3 origin, Vec3 dir) {
        @Nullable
        public StationFrame.LocalRayHit hitLocalBox(BlockPos pos, Direction facing, AABB localBox) {
            return StationFrame.rayToLocalBox(pos, facing, origin, dir, localBox);
        }

        @Nullable
        public Vec3 hitLocalPlaneY(BlockPos pos, Direction facing, double localY) {
            return StationFrame.rayToLocalPlaneY(pos, facing, origin, dir, localY);
        }

        @Nullable
        public Vec3 hitLocalPlaneZ(BlockPos pos, Direction facing, double localZ) {
            return StationFrame.rayToLocalPlaneZ(pos, facing, origin, dir, localZ);
        }
    }

    public static Ray rayForGui(double guiMouseX, double guiMouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (!valid || mc.getWindow() == null) {
            return new Ray(camPos, camLook.normalize());
        }
        Window win = mc.getWindow();
        double guiW = Math.max(1.0, win.getGuiScaledWidth());
        double guiH = Math.max(1.0, win.getGuiScaledHeight());
        float ndcX = (float) (2.0 * (guiMouseX / guiW) - 1.0);
        float ndcY = (float) (1.0 - 2.0 * (guiMouseY / guiH));

        Vector3f nearPt = new Vector3f();
        Vector3f farPt = new Vector3f();
        INV_VP.transformProject(ndcX, ndcY, -1.0f, nearPt);
        INV_VP.transformProject(ndcX, ndcY, 1.0f, farPt);

        Vec3 origin = camPos.add(nearPt.x, nearPt.y, nearPt.z);
        Vec3 dir = new Vec3(farPt.x - nearPt.x, farPt.y - nearPt.y, farPt.z - nearPt.z);
        double len = dir.length();
        if (len < 1.0e-6) {
            return new Ray(camPos, camLook.normalize());
        }
        return new Ray(origin, dir.scale(1.0 / len));
    }

    public static AABB expandBox(AABB box, double scaleMargin) {
        if (scaleMargin <= 1.0) return box;
        double padX = box.getXsize() * (scaleMargin - 1.0) * 0.5;
        double padY = box.getYsize() * (scaleMargin - 1.0) * 0.5;
        double padZ = box.getZsize() * (scaleMargin - 1.0) * 0.5;
        return box.inflate(padX, padY, padZ);
    }
}
