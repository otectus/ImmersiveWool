package com.otectus.immersivewool.station;

import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.network.packet.StationCommandPacket;
import com.otectus.immersivewool.network.packet.StationEffectPacket;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.work.WorkCommandHandler;
import com.otectus.immersivewool.work.WorkNet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Server-authoritative hands-on Drying Rack lane hanging and skein lift logic. */
public final class RackStationLogic {
    private RackStationLogic() {}

    public static WorkCommandHandler.CommandResult handle(DryingRackBlockEntity rack, ServerPlayer player, StationCommandPacket cmd) {
        int lane = Math.max(0, Math.min(Slots.RACK_LANES - 1, cmd.intArg0()));
        return switch (cmd.action()) {
            case RACK_HANG_LANE -> hangLane(rack, player, lane);
            case RACK_TAKE_LANE, COLLECT_READY -> takeLane(rack, player, cmd.intArg0() < 0 ? -1 : lane);
            case PICKUP_UNFINISHED -> packageLane(rack, player, lane);
            default -> WorkCommandHandler.CommandResult.reject("unsupported_action");
        };
    }

    private static WorkCommandHandler.CommandResult hangLane(DryingRackBlockEntity rack, ServerPlayer player, int targetLane) {
        Level lvl = rack.getLevel();
        if (lvl == null) return WorkCommandHandler.CommandResult.reject("unloaded");

        int chosen = findAcceptableLane(rack, player, targetLane);
        if (chosen < 0) {
            if (rack.takeFinishedLane(player, targetLane)) {
                playSound(rack, ModSounds.FIBER_RUSTLE.get(), 0.55f, 1.08f);
                return WorkCommandHandler.CommandResult.ok();
            }
            WorkNet.sendNotice(player, rack.getBlockPos(), "immersive_wool.notice.rack_need_wet_or_full", "", false);
            return WorkCommandHandler.CommandResult.reject("cannot_hang");
        }

        boolean hungAny = false;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && rack.acceptsFromPlayer(chosen, held)) {
                ItemStack rem = rack.inventory().insertItem(chosen, held.copy(), false);
                int moved = held.getCount() - rem.getCount();
                if (moved > 0) {
                    held.setCount(rem.getCount());
                    hungAny = true;
                    break;
                }
            }
        }
        if (!hungAny) {
            Inventory pinv = player.getInventory();
            for (int i = 0; i < pinv.getContainerSize(); i++) {
                ItemStack st = pinv.getItem(i);
                if (!st.isEmpty() && rack.acceptsFromPlayer(chosen, st)) {
                    ItemStack rem = rack.inventory().insertItem(chosen, st.copy(), false);
                    int moved = st.getCount() - rem.getCount();
                    if (moved > 0) {
                        st.setCount(rem.getCount());
                        hungAny = true;
                        break;
                    }
                }
            }
        }
        if (!hungAny) {
            return WorkCommandHandler.CommandResult.reject("no_wet_fleece");
        }

        if (lvl instanceof ServerLevel srv) {
            var anchor = RackGeometry.laneAnchor(chosen);
            WorkNet.broadcastEffect(srv, rack.getBlockPos(), StationEffectPacket.EffectKind.WATER_DRIP,
                    false, 0x3F76E4, (float) anchor.x, (float) anchor.y, (float) anchor.z, 3);
        }
        playSound(rack, ModSounds.FIBER_RUSTLE.get(), 0.55f, 0.92f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult takeLane(DryingRackBlockEntity rack, ServerPlayer player, int laneOrAll) {
        boolean took = laneOrAll < 0 ? rack.takeAllFinishedLanes(player) : rack.takeFinishedLane(player, laneOrAll);
        if (!took && laneOrAll >= 0) {
            took = rack.takeAllFinishedLanes(player);
        }
        if (took) {
            playSound(rack, ModSounds.FIBER_RUSTLE.get(), 0.6f, 1.1f);
            return WorkCommandHandler.CommandResult.ok();
        }
        WorkNet.sendNotice(player, rack.getBlockPos(), "immersive_wool.notice.rack_still_drying", "", false);
        return WorkCommandHandler.CommandResult.reject("still_drying");
    }

    private static WorkCommandHandler.CommandResult packageLane(DryingRackBlockEntity rack, ServerPlayer player, int lane) {
        TextileJob job = rack.job(lane);
        if (job == null) return WorkCommandHandler.CommandResult.reject("lane_idle");
        StationAction act = switch (lane) {
            case 0 -> StationAction.PACKAGE_LANE_0;
            case 1 -> StationAction.PACKAGE_LANE_1;
            case 2 -> StationAction.PACKAGE_LANE_2;
            default -> StationAction.PACKAGE_LANE_3;
        };
        rack.handleAction(player, act);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static int findAcceptableLane(DryingRackBlockEntity rack, ServerPlayer player, int preferred) {
        for (int pass = 0; pass < 2; pass++) {
            for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
                if (pass == 0 && lane != preferred) continue;
                for (InteractionHand hand : InteractionHand.values()) {
                    ItemStack held = player.getItemInHand(hand);
                    if (!held.isEmpty() && rack.acceptsFromPlayer(lane, held)) return lane;
                }
                Inventory pinv = player.getInventory();
                for (int i = 0; i < pinv.getContainerSize(); i++) {
                    ItemStack st = pinv.getItem(i);
                    if (!st.isEmpty() && rack.acceptsFromPlayer(lane, st)) return lane;
                }
            }
        }
        return -1;
    }

    private static void playSound(DryingRackBlockEntity rack, net.minecraft.sounds.SoundEvent sound, float vol, float pitch) {
        if (rack.getLevel() instanceof ServerLevel srv) {
            srv.playSound(null, rack.getBlockPos(), sound, SoundSource.BLOCKS, vol, pitch);
        }
    }
}
