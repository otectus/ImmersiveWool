package com.otectus.immersivewool.station;

import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.minigame.HandsOnSpinning;
import com.otectus.immersivewool.minigame.SimMath;
import com.otectus.immersivewool.network.packet.StationCommandPacket;
import com.otectus.immersivewool.network.packet.StationEffectPacket;
import com.otectus.immersivewool.recipe.ImportResolver;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.registry.ModTags;
import com.otectus.immersivewool.session.SessionManager;
import com.otectus.immersivewool.session.SessionResult;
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
import org.jetbrains.annotations.Nullable;

/** Server-authoritative hands-on carding and spinning handler for {@link SpinningWheelBlockEntity}. */
public final class WheelStationLogic {
    private WheelStationLogic() {}

    public static WorkCommandHandler.CommandResult handle(SpinningWheelBlockEntity wheel, ServerPlayer player, StationCommandPacket cmd) {
        if (SessionManager.isControlled(wheel)) {
            WorkNet.sendNotice(player, wheel.getBlockPos(), "notice.immersive_wool.in_use", SessionManager.controllerName(wheel), true);
            return WorkCommandHandler.CommandResult.reject("classic_session_active");
        }
        return switch (cmd.action()) {
            case COLLECT_READY -> collectReady(wheel, player);
            case PICKUP_UNFINISHED -> packageUnfinished(wheel, player);
            case WHEEL_PLACE_RAW -> placeOrStart(wheel, player);
            case WHEEL_TOGGLE_CARDERS -> toggleCarders(wheel, player);
            case WHEEL_CARD_STROKE -> cardStroke(wheel, player, cmd.f0(), cmd.f1(), cmd.f2(), cmd.f3());
            case WHEEL_ROLL_ROLAG -> rollRolag(wheel, player);
            case WHEEL_CATCH_LEADER -> catchLeader(wheel, player);
            case WHEEL_PUSH_RIM -> pushRim(wheel, player, cmd.intArg0());
            case WHEEL_DRAW_STEP -> drawStep(wheel, player, cmd.intArg0(), cmd.f0(), cmd.f1() > 0.5f);
            case WHEEL_REJOIN_END -> rejoinEnd(wheel, player);
            default -> WorkCommandHandler.CommandResult.reject("unsupported_action");
        };
    }

    private static WorkCommandHandler.CommandResult collectReady(SpinningWheelBlockEntity wheel, ServerPlayer player) {
        if (wheel.collectOutputsToPlayer(player)) {
            playSound(wheel, ModSounds.FIBER_RUSTLE.get(), 0.55f, 1.05f);
            return WorkCommandHandler.CommandResult.ok();
        }
        return WorkCommandHandler.CommandResult.reject("no_output");
    }

    private static WorkCommandHandler.CommandResult packageUnfinished(SpinningWheelBlockEntity wheel, ServerPlayer player) {
        if (wheel.job() == null || wheel.job().state == JobState.READY) {
            return WorkCommandHandler.CommandResult.reject("nothing_to_package");
        }
        wheel.clearLiveSim();
        wheel.handleAction(player, com.otectus.immersivewool.menu.StationAction.PACKAGE);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult placeOrStart(SpinningWheelBlockEntity wheel, ServerPlayer player) {
        if (wheel.hasReadyOutputs()) {
            wheel.collectOutputsToPlayer(player);
        }
        if (wheel.job() != null) {
            HandsOnSpinning sim = wheel.ensureLiveSim();
            if (sim != null) {
                wheel.syncLiveSimToJob(true);
                return WorkCommandHandler.CommandResult.ok();
            }
            return WorkCommandHandler.CommandResult.reject("station_busy");
        }

        // Seat hand carders if wheel tool slot is empty
        var inv = wheel.inventory();
        if (inv.getStackInSlot(Slots.WHEEL_TOOL).isEmpty()) {
            seedCardersFromPlayer(player, inv);
        }

        // Pull clean fleece into WHEEL_INPUT if empty
        if (inv.getStackInSlot(Slots.WHEEL_INPUT).isEmpty()) {
            seedInputFromPlayer(wheel, player, inv);
        }

        JobPlan plan = wheel.plan();
        if (!plan.ready()) {
            if (plan.blocker != null) {
                WorkNet.sendNotice(player, wheel.getBlockPos(), plan.blocker.key(), "", true);
            } else {
                WorkNet.sendNotice(player, wheel.getBlockPos(), "immersive_wool.notice.need_clean_fleece", "", true);
            }
            return WorkCommandHandler.CommandResult.reject("not_ready");
        }
        if (!plan.operation.active()) {
            Notice ref = wheel.start(player);
            if (ref != null) {
                WorkNet.sendNotice(player, wheel.getBlockPos(), ref.key(), "", true);
                return WorkCommandHandler.CommandResult.reject("start_failed");
            }
            return WorkCommandHandler.CommandResult.ok();
        }

        HandsOnSpinning sim = new HandsOnSpinning(plan.units);
        sim.setCardersHeld(true);
        Notice ref = wheel.reserveHandsOn(player, plan, sim.saveState());
        if (ref != null) {
            WorkNet.sendNotice(player, wheel.getBlockPos(), ref.key(), "", true);
            return WorkCommandHandler.CommandResult.reject("reserve_failed");
        }
        wheel.setLiveSim(sim);
        wheel.syncLiveSimToJob(true);
        playSound(wheel, ModSounds.FIBER_RUSTLE.get(), 0.6f, 0.95f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult toggleCarders(SpinningWheelBlockEntity wheel, ServerPlayer player) {
        var inv = wheel.inventory();
        if (inv.getStackInSlot(Slots.WHEEL_TOOL).isEmpty()) {
            if (seedCardersFromPlayer(player, inv)) {
                wheel.syncLiveSimToJob(true);
                playSound(wheel, ModSounds.WOOD_CLICK.get(), 0.5f, 1.1f);
                return WorkCommandHandler.CommandResult.ok();
            }
            WorkNet.sendNotice(player, wheel.getBlockPos(), "immersive_wool.notice.need_carders", "", true);
            return WorkCommandHandler.CommandResult.reject("need_carders");
        }
        HandsOnSpinning sim = wheel.ensureLiveSim();
        if (sim == null) {
            return placeOrStart(wheel, player);
        }
        sim.setCardersHeld(!sim.cardersHeld());
        wheel.syncLiveSimToJob(true);
        playSound(wheel, ModSounds.WOOD_CLICK.get(), 0.4f, sim.cardersHeld() ? 1.15f : 0.92f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult cardStroke(SpinningWheelBlockEntity wheel, ServerPlayer player,
                                                              float lx, float lz, float vx, float vz) {
        HandsOnSpinning sim = wheel.ensureLiveSim();
        if (sim == null || wheel.job() == null || !wheel.job().operation.active()) {
            return WorkCommandHandler.CommandResult.reject("no_job");
        }
        if (sim.stage() != HandsOnSpinning.STAGE_CARDING) {
            return WorkCommandHandler.CommandResult.reject("wrong_stage");
        }
        sim.setCardersHeld(true);
        float clx = Math.max(0.05f, Math.min(0.95f, lx));
        float clz = Math.max(0.05f, Math.min(0.95f, lz));
        float cvx = Math.max(-2.0f, Math.min(2.0f, vx));
        float cvz = Math.max(-2.0f, Math.min(2.0f, vz));
        int prevStage = sim.stage();
        sim.applyCardStroke(clx, clz, cvx, cvz);
        wheel.syncLiveSimToJob(sim.stage() != prevStage);

        if (wheel.getLevel() instanceof ServerLevel srv) {
            WorkNet.broadcastEffect(srv, wheel.getBlockPos(), StationEffectPacket.EffectKind.CARD_FIBER,
                    false, colorRgb(wheel.job()), clx, (float) (WheelGeometry.BENCH_TOP_Y + 0.04), clz, 4);
        }
        if (sim.stage() == HandsOnSpinning.STAGE_ROLAG_READY && prevStage == HandsOnSpinning.STAGE_CARDING) {
            playSound(wheel, ModSounds.FIBER_RUSTLE.get(), 0.65f, 1.12f);
            wheel.syncLiveSimToJob(true);
        }
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult rollRolag(SpinningWheelBlockEntity wheel, ServerPlayer player) {
        HandsOnSpinning sim = wheel.ensureLiveSim();
        if (sim == null || wheel.job() == null) {
            return WorkCommandHandler.CommandResult.reject("no_job");
        }
        if (!sim.rollRolag()) {
            WorkNet.sendNotice(player, wheel.getBlockPos(), "immersive_wool.notice.card_more", "", false);
            return WorkCommandHandler.CommandResult.reject("not_aligned");
        }
        sim.setCardersHeld(false);
        wheel.syncLiveSimToJob(true);
        playSound(wheel, ModSounds.FIBER_RUSTLE.get(), 0.65f, 0.96f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult catchLeader(SpinningWheelBlockEntity wheel, ServerPlayer player) {
        HandsOnSpinning sim = wheel.ensureLiveSim();
        if (sim == null || wheel.job() == null) {
            return WorkCommandHandler.CommandResult.reject("no_job");
        }
        if (!sim.catchLeader()) {
            return WorkCommandHandler.CommandResult.reject("cannot_catch");
        }
        wheel.noteStepTick();
        wheel.syncLiveSimToJob(true);
        playSound(wheel, ModSounds.WOOD_CLICK.get(), 0.45f, 1.15f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult pushRim(SpinningWheelBlockEntity wheel, ServerPlayer player, int impulse) {
        HandsOnSpinning sim = wheel.ensureLiveSim();
        if (sim == null || wheel.job() == null) {
            return WorkCommandHandler.CommandResult.reject("no_job");
        }
        if (sim.stage() < HandsOnSpinning.STAGE_CATCH_LEADER) {
            WorkNet.sendNotice(player, wheel.getBlockPos(), "immersive_wool.notice.roll_rolag_first", "", false);
            return WorkCommandHandler.CommandResult.reject("wrong_stage");
        }
        if (sim.stage() == HandsOnSpinning.STAGE_CATCH_LEADER) {
            sim.catchLeader();
        }
        sim.pushRim(impulse <= 0 ? 340 : impulse);
        wheel.noteStepTick();
        wheel.syncLiveSimToJob(true);
        playSound(wheel, ModSounds.WOOD_CLICK.get(), 0.42f, 0.95f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult drawStep(SpinningWheelBlockEntity wheel, ServerPlayer player,
                                                            int dtTicks, float targetDrawNorm, boolean holdingHand) {
        TextileJob job = wheel.job();
        HandsOnSpinning sim = wheel.ensureLiveSim();
        if (job == null || sim == null || !job.operation.active()) {
            return WorkCommandHandler.CommandResult.reject("no_job");
        }
        if (sim.stage() == HandsOnSpinning.STAGE_CATCH_LEADER) {
            sim.catchLeader();
        }
        if (sim.stage() != HandsOnSpinning.STAGE_SPINNING) {
            return WorkCommandHandler.CommandResult.reject("wrong_stage");
        }

        int clampedDt = Math.max(1, Math.min(8, dtTicks));
        float clampedDraw = Math.max(0f, Math.min(1f, targetDrawNorm));
        float assistScale = Math.max(1.0f, Math.min(2.0f, SimMath.scaleUp(1000, job.assist) / 1000f));

        boolean prevSlipped = sim.slippedEnd();
        sim.step(clampedDt, clampedDraw, holdingHand, assistScale);
        wheel.noteStepTick();

        if (!prevSlipped && sim.slippedEnd()) {
            playSound(wheel, ModSounds.WOOD_CLICK.get(), 0.55f, 0.72f);
            WorkNet.sendNotice(player, wheel.getBlockPos(), "immersive_wool.notice.thread_slipped", "", true);
        }

        if (sim.isDone()) {
            SessionResult res = wheel.completeActive(player, sim.finalScore(), sim.saveState());
            wheel.clearLiveSim();
            if (res != null && res.grade() >= 0 && res.grade() < YarnGrade.values().length) {
                YarnGrade grade = YarnGrade.values()[res.grade()];
                WorkNet.sendNotice(player, wheel.getBlockPos(), "immersive_wool.notice.yarn_spun",
                        grade.name().toLowerCase(java.util.Locale.ROOT), false);
            }
            return WorkCommandHandler.CommandResult.ok();
        }

        if (holdingHand && !sim.slippedEnd() && sim.wheelSpeed() > 140
                && wheel.getLevel() instanceof ServerLevel srv && srv.getGameTime() % 6 == 0) {
            WorkNet.broadcastEffect(srv, wheel.getBlockPos(), StationEffectPacket.EffectKind.SPIN_DUST,
                    false, colorRgb(job),
                    (float) WheelGeometry.ORIFICE_POS.x, (float) WheelGeometry.ORIFICE_POS.y, (float) WheelGeometry.ORIFICE_POS.z, 2);
        }

        wheel.syncLiveSimToJob(!prevSlipped && sim.slippedEnd());
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult rejoinEnd(SpinningWheelBlockEntity wheel, ServerPlayer player) {
        HandsOnSpinning sim = wheel.ensureLiveSim();
        if (sim == null || wheel.job() == null) {
            return WorkCommandHandler.CommandResult.reject("no_job");
        }
        if (!sim.rejoinEnd()) {
            return WorkCommandHandler.CommandResult.reject("not_slipped");
        }
        wheel.noteStepTick();
        wheel.syncLiveSimToJob(true);
        playSound(wheel, ModSounds.FIBER_RUSTLE.get(), 0.5f, 1.08f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static boolean seedCardersFromPlayer(ServerPlayer player, net.minecraftforge.items.IItemHandlerModifiable inv) {
        ItemStack main = player.getMainHandItem();
        if (main.is(ModTags.CARDING_TOOLS)) {
            inv.setStackInSlot(Slots.WHEEL_TOOL, main.split(1));
            return true;
        }
        ItemStack off = player.getOffhandItem();
        if (off.is(ModTags.CARDING_TOOLS)) {
            inv.setStackInSlot(Slots.WHEEL_TOOL, off.split(1));
            return true;
        }
        Inventory pinv = player.getInventory();
        for (int i = 0; i < pinv.getContainerSize(); i++) {
            ItemStack st = pinv.getItem(i);
            if (st.is(ModTags.CARDING_TOOLS)) {
                inv.setStackInSlot(Slots.WHEEL_TOOL, st.split(1));
                return true;
            }
        }
        return false;
    }

    private static void seedInputFromPlayer(SpinningWheelBlockEntity wheel, ServerPlayer player, net.minecraftforge.items.IItemHandlerModifiable inv) {
        Level lvl = wheel.getLevel();
        if (lvl == null) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && isSpinInputCompatible(wheel, lvl, held)) {
                int take = Math.min(8, held.getCount());
                inv.setStackInSlot(Slots.WHEEL_INPUT, held.split(take));
                return;
            }
        }
        Inventory pinv = player.getInventory();
        for (int i = 0; i < pinv.getContainerSize(); i++) {
            ItemStack st = pinv.getItem(i);
            if (!st.isEmpty() && isSpinInputCompatible(wheel, lvl, st)) {
                int take = Math.min(8, st.getCount());
                inv.setStackInSlot(Slots.WHEEL_INPUT, st.split(take));
                return;
            }
        }
    }

    private static boolean isSpinInputCompatible(SpinningWheelBlockEntity wheel, Level lvl, ItemStack stack) {
        if (wheel.modeValue() == SpinningWheelBlockEntity.MODE_UNRAVEL) {
            return RecipeIndex.get(lvl).unraveling(stack.getItem()) != null;
        }
        if (wheel.modeValue() == SpinningWheelBlockEntity.MODE_SORT) {
            return ImportResolver.resolve(stack, false) != null;
        }
        return stack.getItem() instanceof MaterialItem m && m.stage() == Stage.CLEAN
                || ImportResolver.stageOf(stack, false) == Stage.CLEAN;
    }

    public static int colorRgb(@Nullable TextileJob job) {
        if (job != null && job.color != null) {
            return colorRgb(job.color);
        }
        return 0xEAE4D6;
    }

    public static int colorRgb(@Nullable DyeColor color) {
        if (color == null) return 0xEAE4D6;
        float[] c = color.getTextureDiffuseColors();
        int r = Math.max(0, Math.min(255, Math.round(c[0] * 255f)));
        int g = Math.max(0, Math.min(255, Math.round(c[1] * 255f)));
        int b = Math.max(0, Math.min(255, Math.round(c[2] * 255f)));
        return (r << 16) | (g << 8) | b;
    }

    private static void playSound(SpinningWheelBlockEntity wheel, net.minecraft.sounds.SoundEvent sound, float vol, float pitch) {
        if (wheel.getLevel() instanceof ServerLevel srv) {
            BlockPos pos = wheel.getBlockPos();
            srv.playSound(null, pos, sound, SoundSource.BLOCKS, vol, pitch);
        }
    }
}
