package com.otectus.immersivewool.work;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.network.packet.StationCommandPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Authoritative server dispatcher for focused workstation gesture commands. */
public final class WorkCommandHandler {
    private WorkCommandHandler() {}

    public record CommandResult(boolean accepted, String reason) {
        public static CommandResult ok() {
            return new CommandResult(true, "");
        }

        public static CommandResult reject(String reason) {
            return new CommandResult(false, reason == null ? "rejected" : reason);
        }
    }

    public static void handle(ServerPlayer player, StationCommandPacket cmd) {
        if (player == null || cmd == null) return;
        BlockPos pos = cmd.pos();
        int seq = cmd.sequence();

        if (cmd.action() == WorkAction.FOCUS_RELEASE) {
            StationLeases.release(player, "player_exit");
            WorkNet.sendAck(player, pos, seq, true, "released");
            return;
        }

        if (!(player.level() instanceof ServerLevel level) || !level.isLoaded(pos)) {
            WorkNet.sendAck(player, pos, seq, false, "unloaded");
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof StationBlockEntity station) || station.isRemoved()) {
            StationLeases.release(player, "station_removed");
            WorkNet.sendAck(player, pos, seq, false, "missing_station");
            return;
        }
        if (cmd.instanceId() != station.instanceId()) {
            StationLeases.release(player, "instance_mismatch");
            WorkNet.sendAck(player, pos, seq, false, "stale_instance");
            return;
        }
        if (!WorkRules.canInteract(player, station)) {
            StationLeases.release(player, "reach_or_sight");
            WorkNet.sendAck(player, pos, seq, false, "invalid_reach");
            return;
        }

        StationLease lease = StationLeases.getForPlayer(player);
        if (lease == null || !lease.pos().equals(pos) || !lease.dimension().equals(level.dimension())
                || lease.instanceId() != station.instanceId()) {
            WorkNet.sendAck(player, pos, seq, false, "no_lease");
            return;
        }
        if (!lease.acceptSequence(seq)) {
            WorkNet.sendAck(player, pos, seq, false, "stale_sequence");
            return;
        }

        long now = level.getGameTime();
        lease.touchCommand(now);

        if (cmd.action() == WorkAction.FOCUS_HEARTBEAT) {
            WorkNet.sendAck(player, pos, seq, true, "ok");
            return;
        }

        if (cmd.action() == WorkAction.OPEN_CLASSIC_MENU) {
            StationLeases.release(player, "classic_menu");
            station.openMenu(player);
            WorkNet.sendAck(player, pos, seq, true, "classic_menu");
            return;
        }

        CommandResult res = station.handleWorkCommand(player, cmd);
        WorkNet.sendAck(player, pos, seq, res.accepted(), res.reason());
    }
}
