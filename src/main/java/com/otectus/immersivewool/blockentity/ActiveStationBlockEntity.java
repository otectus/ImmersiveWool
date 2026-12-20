package com.otectus.immersivewool.blockentity;

import com.otectus.immersivewool.api.ImmersiveWoolAPI;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.session.SessionManager;
import com.otectus.immersivewool.session.SessionResult;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.Notice;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Spinning Wheel and Weaver's Loom: one job at a time, either an active skill session (controlled by one player
 * through {@link SessionManager}) or a short unscored passive job. Completion runs once on the server thread:
 * revalidate, compute output, commit output, apply tool wear, close the ledger, then fire events and feedback.
 */
public abstract class ActiveStationBlockEntity extends StationBlockEntity {
    @Nullable protected TextileJob job;
    // Visual state (server writes, clients read)
    protected String controllerName = "";
    protected int[] sessionVisual = new int[0];
    @Nullable protected JobView view;

    protected ActiveStationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int size) {
        super(type, pos, state, size);
    }

    public abstract JobPlan plan();

    protected abstract int toolSlot();

    /** Builds the output of a finished active job and fills the job's score fields. */
    protected abstract ActiveOutcome activeOutcome(TextileJob job, int score);

    /** Posts the completion event for this station's operation (after output is committed). */
    protected abstract void postEvent(TextileJob job, ActiveOutcome outcome);

    protected abstract boolean autoStartAllowed();

    public record ActiveOutcome(List<ItemStack> output, SessionResult result, String milestone, @Nullable String extraMilestone) {}

    @Nullable
    public TextileJob job() {
        return job;
    }

    @Override
    public boolean slotLocked(int slot) {
        return slot == toolSlot() && job != null;
    }

    // ------------------------------------------------------------------------------------------------------ start

    @Nullable
    public Notice start(@Nullable ServerPlayer player) {
        if (job != null) {
            String controller = SessionManager.controllerName(this);
            return controller == null ? Notice.of("station.busy") : Notice.of("in_use", controller);
        }
        JobPlan plan = plan();
        if (!plan.ready()) return plan.blocker;
        if (player == null && plan.operation.active()) return Notice.of("station.busy");
        if (player == null && plan.approximate) return Notice.of("import.approximate_manual");
        if (player != null) {
            if (plan.operation.active() && SessionManager.hasSession(player)) return Notice.of("session.already");
            Component denial = ImmersiveWoolAPI.checkGates(player, plan.operation, plan.recipe == null ? null : plan.recipe.getId());
            if (denial != null) {
                player.displayClientMessage(denial, true);
                return null;
            }
        }
        TextileJob reserved = JobRunner.reserve(plan, items, player, JobRunner.dataGeneration());
        reserved.gradeResult = plan.recipe instanceof com.otectus.immersivewool.recipe.SpinningRecipe spinning
                && spinning.gradePolicy() == com.otectus.immersivewool.recipe.SpinningRecipe.GradePolicy.SPINNING_GRADE;
        job = reserved;
        if (plan.operation.active()) {
            reserved.seed = level.random.nextLong();
            reserved.assist = SessionManager.approvedAssist(player, plan.operation);
            Notice refusal = SessionManager.begin(player, this, reserved, false);
            if (refusal != null) {
                // Could not open a session: release the exact reservation back into the slots it came from.
                refund(player);
                return refusal;
            }
        } else {
            reserved.state = JobState.RUNNING;
        }
        changedState();
        flushVisual(true);
        return null;
    }

    /** Reserves a hands-on focus job directly on the station without opening the legacy session screen. */
    @Nullable
    public Notice reserveHandsOn(ServerPlayer player, JobPlan plan, int[] initialSimState) {
        if (job != null) {
            String controller = SessionManager.controllerName(this);
            return controller == null ? Notice.of("station.busy") : Notice.of("in_use", controller);
        }
        if (plan == null || !plan.ready()) {
            return plan == null ? Notice.of("station.busy") : plan.blocker;
        }
        if (player != null) {
            Component denial = ImmersiveWoolAPI.checkGates(player, plan.operation, plan.recipe == null ? null : plan.recipe.getId());
            if (denial != null) {
                player.displayClientMessage(denial, true);
                return Notice.of("station.busy");
            }
        }
        TextileJob reserved = JobRunner.reserve(plan, items, player, JobRunner.dataGeneration());
        reserved.gradeResult = plan.recipe instanceof com.otectus.immersivewool.recipe.SpinningRecipe spinning
                && spinning.gradePolicy() == com.otectus.immersivewool.recipe.SpinningRecipe.GradePolicy.SPINNING_GRADE;
        reserved.seed = level == null ? 0L : level.random.nextLong();
        reserved.assist = SessionManager.approvedAssist(player, plan.operation);
        reserved.simState = initialSimState != null ? initialSimState : new int[0];
        reserved.state = JobState.RUNNING;
        job = reserved;
        changedState();
        flushVisual(true);
        return null;
    }

    @Nullable
    public Notice resume(ServerPlayer player) {
        if (job == null || !job.operation.active()) return null;
        if (job.state != JobState.SEALED && job.state != JobState.COUNT_IN) return Notice.of("session.not_sealed");
        if (SessionManager.isControlled(this)) return Notice.of("in_use", SessionManager.controllerName(this));
        if (SessionManager.hasSession(player)) return Notice.of("session.already");
        return SessionManager.begin(player, this, job, true);
    }

    /** Exact cancellation before scored work: every reserved stack and the tool go back to the player once. */
    public void cancel(ServerPlayer player) {
        if (job == null) return;
        if (job.isHeld() || job.state == JobState.READY || job.state == JobState.RUNNING && !job.operation.active()) {
            notify(player, Notice.of("cancel.not_now"));
            return;
        }
        if (job.workStarted) {
            notify(player, Notice.of("cancel.work_started"));
            return;
        }
        if (SessionManager.isControlled(this) && !SessionManager.controls(player, this)) {
            notify(player, Notice.of("in_use", SessionManager.controllerName(this)));
            return;
        }
        SessionManager.discardSession(this);
        refund(player);
        notify(player, Notice.of("cancel.done"));
    }

    private void refund(@Nullable ServerPlayer player) {
        TextileJob refunded = job;
        job = null;
        if (refunded == null) return;
        List<ItemStack> back = new ArrayList<>(refunded.reserved);
        if (!refunded.tool.isEmpty()) back.add(refunded.tool);
        for (ItemStack stack : back) {
            if (player != null) give(player, stack.copy());
            else net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, stack.copy());
        }
        changedState();
    }

    // ------------------------------------------------------------------------------------------------------ ticks

    @Override
    protected void tickServer() {
        if (job == null) {
            if (autoStart && autoStartAllowed() && level.getGameTime() % 20 == 0 && level.getGameTime() - lastInputChange >= 40) {
                start(null);
            }
            return;
        }
        if (job.state == JobState.RUNNING && !job.operation.active()) {
            job.progressTicks++;
            if (job.progressTicks >= job.durationTicks) completePassive();
            else if (job.progressTicks % 10 == 0) markVisualDirty();
        } else if (job.state == JobState.READY && level.getGameTime() % 20 == 0) {
            if (JobRunner.retryDelivery(job, items, outputSlots())) {
                job = null;
                changedState();
            }
        }
    }

    private void completePassive() {
        TextileJob finished = job;
        finished.progressTicks = finished.durationTicks;
        ServerLevel server = (ServerLevel) level;
        ServerPlayer starter = JobRunner.onlinePlayer(server, finished.starter);
        boolean delivered = JobRunner.deliver(finished, items, outputSlots(), finished.guaranteedStacks(0));
        ItemStack tool = JobRunner.wearTool(finished, server, null, worldPosition);
        JobRunner.returnTool(finished, tool, items, toolSlot());
        job = delivered && finished.pendingOutput.isEmpty() ? null : finished;
        if (job != null) job.state = JobState.READY;
        safely(() -> postPassiveEvent(finished));
        JobRunner.finishedCue(level, worldPosition);
        JobRunner.milestone(starter, "passive_" + finished.operation.name().toLowerCase(java.util.Locale.ROOT));
        changedState();
        flushVisual(true);
    }

    protected void postPassiveEvent(TextileJob finished) {
    }

    /** Completion state is already final; a failing listener is logged, never allowed to break the station tick. */
    private static void safely(Runnable post) {
        try {
            post.run();
        } catch (RuntimeException e) {
            com.otectus.immersivewool.ImmersiveWool.LOGGER.error("Immersive Wool: a completion event listener failed; the job was already committed", e);
        }
    }

    /**
     * Completes the active job exactly once. Returns null (and does nothing) if there is no running active job: a
     * duplicate finish request finds nothing to resolve.
     */
    @Nullable
    public SessionResult completeActive(ServerPlayer finisher, int score, int[] simState) {
        if (job == null || job.state != JobState.RUNNING || !job.operation.active()) return null;
        TextileJob finished = job;
        finished.simState = simState;
        finished.finisher = finisher.getUUID();
        finished.finisherName = finisher.getGameProfile().getName();
        ActiveOutcome outcome = activeOutcome(finished, score);
        ServerLevel server = (ServerLevel) level;
        boolean delivered = JobRunner.deliver(finished, items, outputSlots(), outcome.output());
        ItemStack tool = JobRunner.wearTool(finished, server, finisher, worldPosition);
        JobRunner.returnTool(finished, tool, items, toolSlot());
        job = delivered && finished.pendingOutput.isEmpty() ? null : finished;
        if (job != null) job.state = JobState.READY;
        changedState();
        flushVisual(true);
        // Events and feedback only after the ledger is closed.
        safely(() -> postEvent(finished, outcome));
        JobRunner.finishedCue(level, worldPosition);
        JobRunner.milestone(finisher, outcome.milestone());
        if (outcome.extraMilestone() != null) JobRunner.milestone(finisher, outcome.extraMilestone());
        int xp = EffectiveSettings.server().experience();
        if (xp > 0) ExperienceOrb.award(server, Vec3.atCenterOf(worldPosition).add(0, 0.6, 0), xp);
        return outcome.result();
    }

    /** Called by the session manager: keeps the authoritative state and leaves the job resumable. */
    public void seal(int[] simState, boolean workStarted) {
        if (job == null || !job.operation.active()) return;
        job.simState = simState;
        job.workStarted |= workStarted;
        job.state = JobState.SEALED;
        controllerName = "";
        sessionVisual = new int[0];
        changedState();
        flushVisual(true);
    }

    /** Called by the session manager when the count-in ends and scored work may begin. */
    public void markRunning(ServerPlayer controller) {
        if (job == null) return;
        job.state = JobState.RUNNING;
        if (job.starter != null && !job.starter.equals(controller.getUUID())) job.finisher = controller.getUUID();
        changedState();
    }

    public void sessionVisual(String controller, int[] visual) {
        this.controllerName = controller;
        this.sessionVisual = visual;
        markVisualDirty();
    }

    // ------------------------------------------------------------------------------------------------ interaction

    public void handleAction(ServerPlayer player, StationAction action) {
        switch (action) {
            case START -> {
                Notice refusal = start(player);
                if (refusal != null) notify(player, refusal);
            }
            case RESUME -> {
                Notice refusal = resume(player);
                if (refusal != null) notify(player, refusal);
            }
            case CANCEL -> cancel(player);
            case PACKAGE -> packageJob(player);
            case TAKE_OUTPUT -> takePending(player);
            case TOGGLE_AUTO -> toggleAutoStart();
            case TOGGLE_COMPARATOR -> toggleComparatorMode();
            case RECOVER_HELD -> recoverHeld(player);
            default -> stationAction(player, action);
        }
    }

    protected void stationAction(ServerPlayer player, StationAction action) {
    }

    /** Moves a sealed, passive or held job out as one recovery item. Never while a session runs. */
    private void packageJob(ServerPlayer player) {
        if (job == null || job.state == JobState.READY) return;
        if (SessionManager.isControlled(this)) {
            notify(player, Notice.of("in_use", SessionManager.controllerName(this)));
            return;
        }
        if (job.state == JobState.COUNT_IN) job.state = JobState.SEALED;
        give(player, UnfinishedTextileBatchItem.of(job));
        job = null;
        changedState();
    }

    public void takePending(ServerPlayer player) {
        if (job == null || job.state != JobState.READY) return;
        for (ItemStack stack : new ArrayList<>(job.pendingOutput)) give(player, stack.copy());
        job.pendingOutput.clear();
        job = null;
        changedState();
    }

    /** Collects both pending overflow and station output slots into the player inventory cleanly. */
    public boolean collectOutputsToPlayer(ServerPlayer player) {
        if (player == null) return false;
        boolean collected = false;
        if (job != null && job.state == JobState.READY) {
            for (ItemStack stack : new ArrayList<>(job.pendingOutput)) {
                if (!stack.isEmpty()) {
                    give(player, stack.copy());
                    collected = true;
                }
            }
            job.pendingOutput.clear();
            job = null;
        }
        for (int slot : outputSlots()) {
            ItemStack out = items.getStackInSlot(slot);
            if (!out.isEmpty()) {
                give(player, out.copy());
                items.setStackInSlot(slot, ItemStack.EMPTY);
                collected = true;
            }
        }
        if (collected) {
            changedState();
            flushVisual(true);
        }
        return collected;
    }

    private void recoverHeld(ServerPlayer player) {
        if (job == null || !job.isHeld()) return;
        TextileJob reread = TextileJob.load(job.save());
        if (reread.isHeld()) {
            notify(player, Notice.of("held.still_missing", reread.heldReason));
            return;
        }
        job = reread;
        changedState();
        notify(player, Notice.of("held.recovered"));
    }

    @Override
    @Nullable
    protected Notice install(TextileJob installed, BlockHitResult hit) {
        if (job != null) return Notice.of("station.busy");
        if (installed.operation.active() && (installed.state == JobState.COUNT_IN || installed.state == JobState.RUNNING)) {
            installed.state = JobState.SEALED;
        }
        if (!installed.operation.active() && (installed.state == JobState.COUNT_IN || installed.state == JobState.SEALED)) {
            installed.state = JobState.RUNNING;
        }
        job = installed;
        return null;
    }

    // ------------------------------------------------------------------------------------------- station contract

    @Override
    protected int dataValue(int index) {
        return switch (index) {
            case 0 -> job == null ? 0 : job.state.ordinal() + 1;
            case 1 -> job == null ? 0 : job.operation.ordinal() + 1;
            case 2 -> job == null ? 0 : job.passiveProgress() / 10;
            case 3 -> mode();
            case 4 -> flags() | (SessionManager.isControlled(this) ? FLAG_SESSION : 0)
                    | (job != null && job.finisher != null && job.starter != null && !job.finisher.equals(job.starter) ? FLAG_SHARED : 0);
            case 5 -> job != null && job.workStarted ? 1 : 0;
            case 6 -> job == null ? 0 : Math.max(0, job.durationTicks - job.progressTicks);
            case 7 -> job == null ? 0 : job.pendingOutput.stream().mapToInt(ItemStack::getCount).sum();
            default -> 0;
        };
    }

    protected int mode() {
        return 0;
    }

    @Override
    protected List<TextileJob> allJobs() {
        return job == null ? List.of() : List.of(job);
    }

    @Override
    protected void clearJobs() {
        job = null;
    }

    @Override
    protected int stateSignal() {
        if (job == null) return items.getStackInSlot(0).isEmpty() ? 0 : 1;
        return switch (job.state) {
            case READY -> 15;
            case HELD -> 1;
            default -> 7;
        };
    }

    @Override
    protected void saveJobs(CompoundTag tag) {
        if (job != null) tag.put("Job", job.save());
    }

    @Override
    protected void loadJobs(CompoundTag tag) {
        job = tag.contains("Job") ? TextileJob.load(tag.getCompound("Job")) : null;
        // A session never survives a save: a job that was counting in or running loads sealed.
        if (job != null && job.operation.active() && (job.state == JobState.COUNT_IN || job.state == JobState.RUNNING)) {
            job.state = JobState.SEALED;
        }
    }

    @Override
    protected void writeVisual(CompoundTag tag) {
        if (job != null) tag.put("Job", JobView.of(job, controllerName).save());
        if (sessionVisual.length > 0) tag.putIntArray("Session", sessionVisual);
        ItemStack tool = items.getStackInSlot(toolSlot());
        if (!tool.isEmpty() || (job != null && !job.tool.isEmpty())) tag.putBoolean("Tool", true);
        writeStationVisual(tag);
    }

    @Override
    protected void readVisual(CompoundTag tag) {
        view = tag.contains("Job") ? JobView.load(tag.getCompound("Job")) : null;
        sessionVisual = tag.getIntArray("Session");
        readStationVisual(tag);
    }

    protected void writeStationVisual(CompoundTag tag) {
    }

    protected void readStationVisual(CompoundTag tag) {
    }

    @Nullable
    public JobView view() {
        return view;
    }

    public int[] sessionVisual() {
        return sessionVisual;
    }
}
