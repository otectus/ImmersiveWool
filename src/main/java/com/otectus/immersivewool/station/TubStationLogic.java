package com.otectus.immersivewool.station;

import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.network.packet.StationCommandPacket;
import com.otectus.immersivewool.network.packet.StationEffectPacket;
import com.otectus.immersivewool.recipe.ImportResolver;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.work.WorkCommandHandler;
import com.otectus.immersivewool.work.WorkNet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;

/** Server-authoritative hands-on Wash Tub washing, dye preview, dunk, and drain logic. */
public final class TubStationLogic {
    private TubStationLogic() {}

    public static WorkCommandHandler.CommandResult handle(WashTubBlockEntity tub, ServerPlayer player, StationCommandPacket cmd) {
        return switch (cmd.action()) {
            case COLLECT_READY, TUB_TAKE_OUTPUT -> collectReady(tub, player);
            case PICKUP_UNFINISHED -> packageUnfinished(tub, player);
            case TUB_FILL_WATER -> fillWater(tub, player);
            case TUB_INSERT_WOOL -> insertWool(tub, player);
            case TUB_STAGE_DYE -> stageDye(tub, player);
            case TUB_CLEAR_DYE -> clearDye(tub, player);
            case TUB_SUBMERGE_STEP -> submergeStep(tub, player, cmd.f0());
            case TUB_LIFT_DRAIN -> liftDrain(tub, player);
            default -> WorkCommandHandler.CommandResult.reject("unsupported_action");
        };
    }

    private static WorkCommandHandler.CommandResult collectReady(WashTubBlockEntity tub, ServerPlayer player) {
        if (tub.collectOutputsToPlayer(player)) {
            tub.setHandsOnState(0, false);
            playSound(tub, ModSounds.FIBER_RUSTLE.get(), 0.6f, 1.0f);
            return WorkCommandHandler.CommandResult.ok();
        }
        return WorkCommandHandler.CommandResult.reject("no_output");
    }

    private static WorkCommandHandler.CommandResult packageUnfinished(WashTubBlockEntity tub, ServerPlayer player) {
        if (tub.job() == null || tub.job().state == JobState.READY) {
            return WorkCommandHandler.CommandResult.reject("nothing_to_package");
        }
        tub.handleAction(player, StationAction.PACKAGE);
        tub.setHandsOnState(0, false);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult fillWater(WashTubBlockEntity tub, ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && isWaterContainer(held)) {
                int before = tub.tank().getFluidAmount();
                tub.useFluidContainerDirect(player, hand, held);
                if (tub.tank().getFluidAmount() > before) {
                    emitSplash(tub, 0x3F76E4);
                    return WorkCommandHandler.CommandResult.ok();
                }
            }
        }
        Inventory pinv = player.getInventory();
        for (int i = 0; i < pinv.getContainerSize(); i++) {
            ItemStack st = pinv.getItem(i);
            if (!st.isEmpty() && isWaterContainer(st)) {
                ItemStack single = st.copyWithCount(1);
                var sim = FluidUtil.tryEmptyContainer(single, tub.tank(), tub.tank().getSpace(), player, true);
                if (sim.isSuccess()) {
                    if (!player.getAbilities().instabuild) {
                        st.shrink(1);
                        if (!sim.getResult().isEmpty()) tub.giveItemToPlayer(player, sim.getResult());
                    }
                    emitSplash(tub, 0x3F76E4);
                    playSound(tub, ModSounds.WATER_SLOSH.get(), 0.7f, 1.05f);
                    return WorkCommandHandler.CommandResult.ok();
                }
            }
        }
        WorkNet.sendNotice(player, tub.getBlockPos(), "notice.immersive_wool.tub.needs_water", "", true);
        return WorkCommandHandler.CommandResult.reject("no_water_bucket");
    }

    private static WorkCommandHandler.CommandResult insertWool(WashTubBlockEntity tub, ServerPlayer player) {
        if (tub.hasReadyOutputs()) {
            tub.collectOutputsToPlayer(player);
        }
        if (tub.job() != null) return WorkCommandHandler.CommandResult.reject("station_busy");

        var inv = tub.inventory();
        if (!inv.getStackInSlot(Slots.TUB_INPUT).isEmpty()) {
            return WorkCommandHandler.CommandResult.ok();
        }
        Level lvl = tub.getLevel();
        if (lvl == null) return WorkCommandHandler.CommandResult.reject("unloaded");

        boolean wantDyeMode = !inv.getStackInSlot(Slots.TUB_DYE).isEmpty();
        ItemStack pulled = pullMatchingTubInput(player, lvl, wantDyeMode);
        if (pulled.isEmpty() && !wantDyeMode) {
            pulled = pullMatchingTubInput(player, lvl, true);
        }
        if (!pulled.isEmpty()) {
            inv.setStackInSlot(Slots.TUB_INPUT, pulled);
            tub.setModeValue(wantDyeMode ? WashTubBlockEntity.MODE_DYE : deduceMode(lvl, inv));
            playSound(tub, ModSounds.FIBER_RUSTLE.get(), 0.5f, 0.95f);
            return WorkCommandHandler.CommandResult.ok();
        }
        WorkNet.sendNotice(player, tub.getBlockPos(), "immersive_wool.notice.need_fleece", "", true);
        return WorkCommandHandler.CommandResult.reject("need_wool");
    }

    private static ItemStack pullMatchingTubInput(ServerPlayer player, Level lvl, boolean dyeMode) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && isTubInput(lvl, held, dyeMode)) {
                return held.split(Math.min(16, held.getCount()));
            }
        }
        Inventory pinv = player.getInventory();
        for (int i = 0; i < pinv.getContainerSize(); i++) {
            ItemStack st = pinv.getItem(i);
            if (!st.isEmpty() && isTubInput(lvl, st, dyeMode)) {
                return st.split(Math.min(16, st.getCount()));
            }
        }
        return ItemStack.EMPTY;
    }

    private static WorkCommandHandler.CommandResult stageDye(WashTubBlockEntity tub, ServerPlayer player) {
        if (tub.job() != null) {
            WorkNet.sendNotice(player, tub.getBlockPos(), "immersive_wool.notice.batch_in_progress", "", true);
            return WorkCommandHandler.CommandResult.reject("job_running");
        }
        Level lvl = tub.getLevel();
        if (lvl == null) return WorkCommandHandler.CommandResult.reject("unloaded");

        var inv = tub.inventory();
        // If dye cup already filled and player holds nothing new, preview/switch cleanly or replace
        ItemStack source = findDyeInPlayer(player, lvl);
        if (source.isEmpty()) {
            if (!inv.getStackInSlot(Slots.TUB_DYE).isEmpty()) {
                return clearDye(tub, player);
            }
            WorkNet.sendNotice(player, tub.getBlockPos(), "immersive_wool.notice.need_dye", "", false);
            return WorkCommandHandler.CommandResult.reject("need_dye");
        }

        if (!inv.getStackInSlot(Slots.TUB_DYE).isEmpty()) {
            tub.giveItemToPlayer(player, inv.getStackInSlot(Slots.TUB_DYE).copy());
            inv.setStackInSlot(Slots.TUB_DYE, ItemStack.EMPTY);
        }
        int take = Math.min(8, source.getCount());
        inv.setStackInSlot(Slots.TUB_DYE, source.split(take));
        tub.setModeValue(WashTubBlockEntity.MODE_DYE);
        playSound(tub, ModSounds.WOOD_CLICK.get(), 0.45f, 1.15f);

        JobPlan preview = tub.plan();
        DyeColor dCol = RecipeIndex.get(lvl).dyeColor(inv.getStackInSlot(Slots.TUB_DYE).getItem());
        String colName = dCol != null ? dCol.getName() : "dye";
        int cost = preview.ready() && preview.takes != null && preview.takes.length > Slots.TUB_DYE
                ? Math.max(1, preview.takes[Slots.TUB_DYE]) : 1;
        WorkNet.sendNotice(player, tub.getBlockPos(), "immersive_wool.notice.dye_preview",
                colName + " (" + cost + ")", false);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult clearDye(WashTubBlockEntity tub, ServerPlayer player) {
        if (tub.job() != null) return WorkCommandHandler.CommandResult.reject("job_running");
        var inv = tub.inventory();
        ItemStack existing = inv.getStackInSlot(Slots.TUB_DYE);
        if (!existing.isEmpty()) {
            tub.giveItemToPlayer(player, existing.copy());
            inv.setStackInSlot(Slots.TUB_DYE, ItemStack.EMPTY);
            tub.setModeValue(WashTubBlockEntity.MODE_WASH);
            playSound(tub, ModSounds.WOOD_CLICK.get(), 0.4f, 0.92f);
        }
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult submergeStep(WashTubBlockEntity tub, ServerPlayer player, float depth) {
        float clampedDepth = Math.max(0.0f, Math.min(1.0f, depth));
        if (tub.hasReadyOutputs()) {
            tub.liftToDrain();
            return WorkCommandHandler.CommandResult.ok();
        }
        if (tub.job() == null) {
            if (tub.inventory().getStackInSlot(Slots.TUB_INPUT).isEmpty()) {
                insertWool(tub, player);
            }
            if (tub.inventory().getStackInSlot(Slots.TUB_INPUT).isEmpty()) {
                return WorkCommandHandler.CommandResult.reject("no_wool");
            }
            Notice refusal = tub.start(player, false);
            if (refusal != null) {
                WorkNet.sendNotice(player, tub.getBlockPos(), refusal.key(), "", true);
                return WorkCommandHandler.CommandResult.reject(refusal.key());
            }
        }

        boolean finishedNow = tub.advanceHandsOnPress(player, clampedDepth);
        if (clampedDepth >= 0.4f && tub.getLevel() instanceof ServerLevel srv) {
            DyeColor col = activeOrStagedColor(tub);
            int rgb = col != null ? WheelStationLogic.colorRgb(col) : 0x3F76E4;
            WorkNet.broadcastEffect(srv, tub.getBlockPos(),
                    tub.mode() == WashTubBlockEntity.MODE_DYE ? StationEffectPacket.EffectKind.DYE_SWIRL : StationEffectPacket.EffectKind.WATER_SPLASH,
                    false, rgb, 0.5f, (float) TubGeometry.WATER_SURFACE_MAX_Y, 0.5f, 4);
            playSound(tub, ModSounds.WATER_SLOSH.get(), 0.45f, 0.85f + clampedDepth * 0.25f);
        }
        if (finishedNow) {
            WorkNet.sendNotice(player, tub.getBlockPos(), "immersive_wool.notice.tub_draining", "", false);
        }
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult liftDrain(WashTubBlockEntity tub, ServerPlayer player) {
        if (tub.hasReadyOutputs()) {
            tub.liftToDrain();
            if (tub.getLevel() instanceof ServerLevel srv) {
                WorkNet.broadcastEffect(srv, tub.getBlockPos(), StationEffectPacket.EffectKind.WATER_DRIP,
                        false, 0x3F76E4, (float) TubGeometry.DRAIN_PERCH_CENTER.x,
                        (float) TubGeometry.DRAIN_PERCH_CENTER.y, (float) TubGeometry.DRAIN_PERCH_CENTER.z, 3);
            }
            playSound(tub, ModSounds.WATER_DRIP.get(), 0.55f, 1.05f);
            return WorkCommandHandler.CommandResult.ok();
        }
        tub.setHandsOnState(0, true);
        playSound(tub, ModSounds.WATER_DRIP.get(), 0.45f, 1.0f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static boolean isWaterContainer(ItemStack stack) {
        FluidStack fs = FluidUtil.getFluidContained(stack.copyWithCount(1)).orElse(FluidStack.EMPTY);
        return !fs.isEmpty() && fs.getFluid().isSame(Fluids.WATER);
    }

    private static boolean isTubInput(Level lvl, ItemStack stack, boolean dyeMode) {
        if (dyeMode) {
            return RecipeIndex.get(lvl).isDyeable(stack.getItem())
                    || ImportResolver.stageOf(stack, false) == Stage.CLEAN;
        }
        return ImportResolver.stageOf(stack, false) == Stage.RAW || RecipeIndex.get(lvl).washing(stack.getItem()) != null;
    }

    private static int deduceMode(Level lvl, net.minecraftforge.items.IItemHandler inv) {
        if (!inv.getStackInSlot(Slots.TUB_DYE).isEmpty()) return WashTubBlockEntity.MODE_DYE;
        ItemStack in = inv.getStackInSlot(Slots.TUB_INPUT);
        if (!in.isEmpty() && RecipeIndex.get(lvl).washing(in.getItem()) == null && RecipeIndex.get(lvl).isDyeable(in.getItem())) {
            return WashTubBlockEntity.MODE_DYE;
        }
        return WashTubBlockEntity.MODE_WASH;
    }

    private static ItemStack findDyeInPlayer(ServerPlayer player, Level lvl) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && RecipeIndex.get(lvl).dyeColor(held.getItem()) != null) return held;
        }
        Inventory pinv = player.getInventory();
        for (int i = 0; i < pinv.getContainerSize(); i++) {
            ItemStack st = pinv.getItem(i);
            if (!st.isEmpty() && RecipeIndex.get(lvl).dyeColor(st.getItem()) != null) return st;
        }
        return ItemStack.EMPTY;
    }

    public static @org.jetbrains.annotations.Nullable DyeColor activeOrStagedColor(WashTubBlockEntity tub) {
        if (tub.getLevel() == null) return null;
        ItemStack dye = tub.inventory().getStackInSlot(Slots.TUB_DYE);
        if (!dye.isEmpty()) {
            DyeColor c = RecipeIndex.get(tub.getLevel()).dyeColor(dye.getItem());
            if (c != null) return c;
        }
        TextileJob job = tub.job();
        if (job != null && job.color != null) return job.color;
        ItemStack in = tub.inventory().getStackInSlot(Slots.TUB_INPUT);
        if (in.getItem() instanceof MaterialItem m) return m.color();
        return null;
    }

    public static int previewColorRgb(WashTubBlockEntity tub) {
        if (tub.getLevel() == null) return 0x3F76E4;
        ItemStack dye = tub.inventory().getStackInSlot(Slots.TUB_DYE);
        if (!dye.isEmpty()) {
            DyeColor c = RecipeIndex.get(tub.getLevel()).dyeColor(dye.getItem());
            if (c != null) return WheelStationLogic.colorRgb(c);
        }
        TextileJob job = tub.job();
        if (job != null && job.operation == Operation.DYEING && job.color != null) {
            return WheelStationLogic.colorRgb(job.color);
        }
        return 0x3F76E4;
    }

    private static void emitSplash(WashTubBlockEntity tub, int rgb) {
        if (tub.getLevel() instanceof ServerLevel srv) {
            WorkNet.broadcastEffect(srv, tub.getBlockPos(), StationEffectPacket.EffectKind.WATER_SPLASH,
                    false, rgb, 0.5f, (float) TubGeometry.WATER_SURFACE_MAX_Y, 0.5f, 6);
        }
    }

    private static void playSound(WashTubBlockEntity tub, net.minecraft.sounds.SoundEvent sound, float vol, float pitch) {
        if (tub.getLevel() instanceof ServerLevel srv) {
            BlockPos pos = tub.getBlockPos();
            srv.playSound(null, pos, sound, SoundSource.BLOCKS, vol, pitch);
        }
    }
}
