package com.otectus.immersivewool.work;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Unified server entry point for player right-clicks on textile stations in the world.
 *
 * <p>Outside focus:
 * <ul>
 *   <li>Empty hand focuses the station camera and hands-on controls.</li>
 *   <li>Compatible held items seat onto the station or perform immediate wet/rack actions.</li>
 *   <li>Sneak + empty hand opens the classic accessible station menu.</li>
 *   <li>Unfinished batch items restore directly back onto the matching station.</li>
 * </ul>
 */
public final class StationInteraction {
    private StationInteraction() {}

    public static InteractionResult handleBlockUse(ServerPlayer player, StationBlockEntity station,
                                                   InteractionHand hand, BlockHitResult hit) {
        if (player == null || station == null || station.isRemoved()) return InteractionResult.PASS;
        if (player instanceof FakePlayer) {
            station.legacyUse(player, hand, hit);
            return InteractionResult.CONSUME;
        }

        ItemStack held = player.getItemInHand(hand);
        if (held.is(ModItems.WOOLWORKERS_NOTES.get())) {
            return InteractionResult.PASS;
        }

        if (StationLeases.isFocusedByOther(player, station)) {
            WorkNet.sendNotice(player, station.getBlockPos(), "immersive_wool.notice.station_busy",
                    StationLeases.holderName(station.getLevel(), station.getBlockPos()), true);
            return InteractionResult.CONSUME;
        }

        if (player.isShiftKeyDown()) {
            if (held.getItem() instanceof UnfinishedTextileBatchItem) {
                if (station.tryInstallFromWorld(player, held, hit)) {
                    StationLeases.acquire(player, station, station.defaultShotHint());
                }
                return InteractionResult.CONSUME;
            }
            if (held.isEmpty()) {
                station.openMenu(player);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }

        if (held.getItem() instanceof UnfinishedTextileBatchItem) {
            if (station.tryInstallFromWorld(player, held, hit)) {
                StationLeases.acquire(player, station, station.defaultShotHint());
            }
            return InteractionResult.CONSUME;
        }

        if (station.tryDirectWorldUse(player, hand, hit)) {
            return InteractionResult.CONSUME;
        }

        if (!held.isEmpty()) {
            station.quickInsertFromWorld(player, held, hit);
        }

        StationLeases.acquire(player, station, station.defaultShotHint());
        return InteractionResult.CONSUME;
    }
}
