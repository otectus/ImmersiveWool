package com.otectus.immersivewool.work;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.UUID;

/** Server-authoritative focus lease binding one player to one loaded station instance. */
public final class StationLease {
    public record Key(ResourceKey<Level> dimension, BlockPos pos) {}

    private final Key key;
    private final UUID playerId;
    private final String playerName;
    private final long instanceId;
    private int lastSequence = -1;
    private long lastHeartbeatTick;
    private long lastCommandTick;
    private long lastPoseBroadcastTick = Long.MIN_VALUE;
    private String poseZone = "";
    private int poseFlags;
    private float poseParam0;
    private float poseParam1;

    public StationLease(Key key, UUID playerId, String playerName, long instanceId, long nowTick) {
        this.key = key;
        this.playerId = playerId;
        this.playerName = playerName == null ? "" : playerName;
        this.instanceId = instanceId;
        this.lastHeartbeatTick = nowTick;
        this.lastCommandTick = nowTick;
    }

    public Key key() {
        return key;
    }

    public BlockPos pos() {
        return key.pos();
    }

    public ResourceKey<Level> dimension() {
        return key.dimension();
    }

    public UUID playerId() {
        return playerId;
    }

    public String playerName() {
        return playerName;
    }

    public long instanceId() {
        return instanceId;
    }

    public int lastSequence() {
        return lastSequence;
    }

    public boolean acceptSequence(int seq) {
        if (seq <= lastSequence) return false;
        lastSequence = seq;
        return true;
    }

    public long lastActivityTick() {
        return Math.max(lastHeartbeatTick, lastCommandTick);
    }

    public void touchHeartbeat(long nowTick) {
        lastHeartbeatTick = Math.max(lastHeartbeatTick, nowTick);
    }

    public void touchCommand(long nowTick) {
        lastCommandTick = Math.max(lastCommandTick, nowTick);
        lastHeartbeatTick = Math.max(lastHeartbeatTick, nowTick);
    }

    public boolean updatePose(long nowTick, String zone, int flags, float p0, float p1) {
        String cleanZone = zone == null ? "" : zone;
        boolean changed = !cleanZone.equals(poseZone)
                || flags != poseFlags
                || Math.abs(p0 - poseParam0) > 0.015f
                || Math.abs(p1 - poseParam1) > 0.015f;
        poseZone = cleanZone;
        poseFlags = flags;
        poseParam0 = p0;
        poseParam1 = p1;
        if (!changed && nowTick - lastPoseBroadcastTick < 6) {
            return false;
        }
        if (nowTick - lastPoseBroadcastTick < 2) {
            return false;
        }
        lastPoseBroadcastTick = nowTick;
        return true;
    }

    public String poseZone() {
        return poseZone;
    }

    public int poseFlags() {
        return poseFlags;
    }

    public float poseParam0() {
        return poseParam0;
    }

    public float poseParam1() {
        return poseParam1;
    }
}
