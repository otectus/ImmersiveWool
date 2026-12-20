package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.network.ModNetwork;
import com.otectus.immersivewool.network.packet.LoomOffersPacket;
import com.otectus.immersivewool.network.packet.OperatorPosePacket;
import com.otectus.immersivewool.network.packet.OperatorPoseSyncPacket;
import com.otectus.immersivewool.network.packet.StationAckPacket;
import com.otectus.immersivewool.network.packet.StationCommandPacket;
import com.otectus.immersivewool.work.WorkAction;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Client-side workstation state cache, command sequencer, loom offer cache, and observer poses. */
public final class ClientWork {
    public record ObserverPose(
            BlockPos pos,
            UUID operatorId,
            boolean active,
            String zone,
            int poseFlags,
            float param0,
            float param1,
            long updatedAtTick
    ) {}

    private static final Map<BlockPos, LoomOffersPacket> LOOM_OFFERS = new HashMap<>();
    private static final Map<UUID, ObserverPose> OBSERVER_POSES = new HashMap<>();
    private static final Map<BlockPos, UUID> STATION_OPERATORS = new HashMap<>();

    private static int nextSequence = 1;
    private static int lastAckSequence;
    private static boolean lastAckAccepted = true;
    private static String lastAckReason = "";

    private ClientWork() {}

    public static int nextSeq() {
        return nextSequence++;
    }

    public static void send(BlockPos pos, long instanceId, WorkAction action) {
        send(pos, instanceId, action, 0, 0f, 0f, 0f, 0f, "");
    }

    public static void send(BlockPos pos, long instanceId, WorkAction action, int intArg0) {
        send(pos, instanceId, action, intArg0, 0f, 0f, 0f, 0f, "");
    }

    public static void send(BlockPos pos, long instanceId, WorkAction action,
                            int intArg0, float f0, float f1, float f2, float f3, String strArg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || pos == null) return;
        ModNetwork.CHANNEL.sendToServer(StationCommandPacket.of(
                pos, instanceId, nextSeq(), action, intArg0, f0, f1, f2, f3, strArg));
    }

    public static void sendPose(BlockPos pos, long instanceId, WorkArmPose.PoseSpec spec) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || pos == null || spec == null) return;
        ModNetwork.CHANNEL.sendToServer(new OperatorPosePacket(
                pos, instanceId, spec.zone(), spec.flags(), spec.param0(), spec.param1()));
    }

    public static void onAck(StationAckPacket pkt) {
        lastAckSequence = pkt.sequence();
        lastAckAccepted = pkt.accepted();
        lastAckReason = pkt.reason();
    }

    public static void onLoomOffers(LoomOffersPacket pkt) {
        if (pkt != null) {
            LOOM_OFFERS.put(pkt.pos().immutable(), pkt);
        }
    }

    @Nullable
    public static LoomOffersPacket loomOffers(BlockPos pos) {
        return pos == null ? null : LOOM_OFFERS.get(pos);
    }

    public static void onObserverPose(OperatorPoseSyncPacket pkt) {
        long now = clientTick();
        BlockPos pos = pkt.pos().immutable();
        if (!pkt.active()) {
            OBSERVER_POSES.remove(pkt.operatorId());
            UUID existing = STATION_OPERATORS.get(pos);
            if (pkt.operatorId().equals(existing)) {
                STATION_OPERATORS.remove(pos);
            }
            return;
        }
        ObserverPose pose = new ObserverPose(pos, pkt.operatorId(), true, pkt.zone(),
                pkt.poseFlags(), pkt.param0(), pkt.param1(), now);
        OBSERVER_POSES.put(pkt.operatorId(), pose);
        STATION_OPERATORS.put(pos, pkt.operatorId());
    }

    @Nullable
    public static ObserverPose poseForPlayer(UUID playerId) {
        ObserverPose pose = OBSERVER_POSES.get(playerId);
        if (pose == null) return null;
        if (clientTick() - pose.updatedAtTick() > 200) {
            OBSERVER_POSES.remove(playerId);
            return null;
        }
        return pose;
    }

    @Nullable
    public static ObserverPose poseForStation(BlockPos pos) {
        UUID id = STATION_OPERATORS.get(pos);
        return id == null ? null : poseForPlayer(id);
    }

    public static void tickPrune() {
        long now = clientTick();
        Iterator<Map.Entry<UUID, ObserverPose>> it = OBSERVER_POSES.entrySet().iterator();
        while (it.hasNext()) {
            ObserverPose pose = it.next().getValue();
            if (now - pose.updatedAtTick() > 200) {
                it.remove();
                STATION_OPERATORS.remove(pose.pos(), pose.operatorId());
            }
        }
    }

    public static int lastAckSequence() {
        return lastAckSequence;
    }

    public static boolean lastAckAccepted() {
        return lastAckAccepted;
    }

    public static String lastAckReason() {
        return lastAckReason;
    }

    public static void clear() {
        LOOM_OFFERS.clear();
        OBSERVER_POSES.clear();
        STATION_OPERATORS.clear();
        lastAckSequence = 0;
        lastAckAccepted = true;
        lastAckReason = "";
    }

    private static long clientTick() {
        var lvl = Minecraft.getInstance().level;
        return lvl != null ? lvl.getGameTime() : 0L;
    }
}
