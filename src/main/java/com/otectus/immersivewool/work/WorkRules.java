package com.otectus.immersivewool.work;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server-side reach, line-of-sight, and validity guards for focused workstation interactions. */
public final class WorkRules {
    private WorkRules() {}

    public static double maxReach() {
        return ServerConfig.maxStationDistance();
    }

    public static boolean withinReach(ServerPlayer player, BlockPos pos) {
        double limit = maxReach();
        Vec3 eye = player.getEyePosition();
        Vec3 center = Vec3.atCenterOf(pos);
        return eye.distanceToSqr(center) <= limit * limit;
    }

    public static boolean hasLineOfSight(ServerPlayer player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        Vec3 target = new Vec3(pos.getX() + 0.5, pos.getY() + 0.72, pos.getZ() + 0.5);
        if (eye.distanceToSqr(target) <= 6.25) {
            return true;
        }
        BlockHitResult hit = player.level().clip(new ClipContext(
                eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    public static boolean canInteract(ServerPlayer player, StationBlockEntity station) {
        if (player == null || station == null || station.isRemoved()) return false;
        if (!player.isAlive() || player.isSpectator()) return false;
        if (player.level() != station.getLevel()) return false;
        if (!withinReach(player, station.getBlockPos())) return false;
        return hasLineOfSight(player, station.getBlockPos());
    }
}
