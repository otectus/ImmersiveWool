package com.otectus.immersivewool.station;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Shared local-space transform for all textile workstations.
 *
 * <p>Station models and block entity renderers author the front facing {@code -Z}
 * (horizontal north in block local space, {@code [0, 1]^3}). This class rotates
 * symmetrically around block center {@code (0.5, 0.5, 0.5)} to match
 * {@code StationRenderers.face(facing)} ({@code -facing.toYRot() + 180}) for all
 * four cardinal facings.
 */
public final class StationFrame {
    private static final double EPSILON = 1.0e-6;

    private StationFrame() {}

    /**
     * Quarter turns clockwise looking down (+Y up) relative to north-front local space:
     * NORTH=0 (0 deg), EAST=1 (-90 deg), SOUTH=2 (180 deg), WEST=3 (+90 deg).
     */
    public static int quarterTurns(Direction facing) {
        return (facing.get2DDataValue() + 2) & 3;
    }

    public static Vec3 localToWorld(BlockPos pos, Direction facing, double lx, double ly, double lz) {
        Vec3 dir = localDirToWorld(facing, lx - 0.5, ly - 0.5, lz - 0.5);
        return new Vec3(pos.getX() + 0.5 + dir.x, pos.getY() + 0.5 + dir.y, pos.getZ() + 0.5 + dir.z);
    }

    public static Vec3 localToWorld(BlockPos pos, Direction facing, Vec3 local) {
        return localToWorld(pos, facing, local.x, local.y, local.z);
    }

    public static Vec3 localDirToWorld(Direction facing, double lx, double ly, double lz) {
        return switch (quarterTurns(facing)) {
            case 1 -> new Vec3(-lz, ly, lx);
            case 2 -> new Vec3(-lx, ly, -lz);
            case 3 -> new Vec3(lz, ly, -lx);
            default -> new Vec3(lx, ly, lz);
        };
    }

    public static Vec3 localDirToWorld(Direction facing, Vec3 localDir) {
        return localDirToWorld(facing, localDir.x, localDir.y, localDir.z);
    }

    public static Vec3 worldToLocal(BlockPos pos, Direction facing, Vec3 world) {
        Vec3 rel = new Vec3(world.x - (pos.getX() + 0.5), world.y - (pos.getY() + 0.5), world.z - (pos.getZ() + 0.5));
        Vec3 dir = worldDirToLocal(facing, rel);
        return new Vec3(dir.x + 0.5, dir.y + 0.5, dir.z + 0.5);
    }

    public static Vec3 worldDirToLocal(Direction facing, Vec3 worldDir) {
        return switch (quarterTurns(facing)) {
            case 1 -> new Vec3(worldDir.z, worldDir.y, -worldDir.x);
            case 2 -> new Vec3(-worldDir.x, worldDir.y, -worldDir.z);
            case 3 -> new Vec3(-worldDir.z, worldDir.y, worldDir.x);
            default -> worldDir;
        };
    }

    public static AABB pxBox(double x1, double y1, double z1, double x2, double y2, double z2) {
        return new AABB(
                Math.min(x1, x2) / 16.0, Math.min(y1, y2) / 16.0, Math.min(z1, z2) / 16.0,
                Math.max(x1, x2) / 16.0, Math.max(y1, y2) / 16.0, Math.max(z1, z2) / 16.0
        );
    }

    @Nullable
    public static Vec3 rayToLocalPlaneY(BlockPos pos, Direction facing, Vec3 worldOrigin, Vec3 worldDir, double localY) {
        Vec3 o = worldToLocal(pos, facing, worldOrigin);
        Vec3 d = worldDirToLocal(facing, worldDir);
        if (Math.abs(d.y) < EPSILON) return null;
        double t = (localY - o.y) / d.y;
        if (t <= 0.0) return null;
        return o.add(d.scale(t));
    }

    @Nullable
    public static Vec3 rayToLocalPlaneZ(BlockPos pos, Direction facing, Vec3 worldOrigin, Vec3 worldDir, double localZ) {
        Vec3 o = worldToLocal(pos, facing, worldOrigin);
        Vec3 d = worldDirToLocal(facing, worldDir);
        if (Math.abs(d.z) < EPSILON) return null;
        double t = (localZ - o.z) / d.z;
        if (t <= 0.0) return null;
        return o.add(d.scale(t));
    }

    @Nullable
    public static LocalRayHit rayToLocalBox(BlockPos pos, Direction facing, Vec3 worldOrigin, Vec3 worldDir, AABB localBox) {
        Vec3 o = worldToLocal(pos, facing, worldOrigin);
        Vec3 d = worldDirToLocal(facing, worldDir);
        return intersectLocalBox(o, d, localBox);
    }

    @Nullable
    public static LocalRayHit intersectLocalBox(Vec3 o, Vec3 d, AABB box) {
        double tMin = 0.0;
        double tMax = 16.0;
        Direction hitFace = Direction.UP;

        double[] orig = {o.x, o.y, o.z};
        double[] dir = {d.x, d.y, d.z};
        double[] minB = {box.minX, box.minY, box.minZ};
        double[] maxB = {box.maxX, box.maxY, box.maxZ};
        Direction[] negFaces = {Direction.WEST, Direction.DOWN, Direction.NORTH};
        Direction[] posFaces = {Direction.EAST, Direction.UP, Direction.SOUTH};

        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(dir[axis]) < EPSILON) {
                if (orig[axis] < minB[axis] || orig[axis] > maxB[axis]) return null;
            } else {
                double inv = 1.0 / dir[axis];
                double t1 = (minB[axis] - orig[axis]) * inv;
                double t2 = (maxB[axis] - orig[axis]) * inv;
                Direction f1 = negFaces[axis];
                Direction f2 = posFaces[axis];
                if (t1 > t2) {
                    double tmp = t1;
                    t1 = t2;
                    t2 = tmp;
                    f1 = posFaces[axis];
                }
                if (t1 > tMin) {
                    tMin = t1;
                    hitFace = f1;
                }
                if (t2 < tMax) {
                    tMax = t2;
                }
                if (tMin > tMax) return null;
            }
        }
        return new LocalRayHit(tMin, o.add(d.scale(tMin)), hitFace);
    }

    public record LocalRayHit(double distance, Vec3 localPoint, Direction localFace) {}
}
