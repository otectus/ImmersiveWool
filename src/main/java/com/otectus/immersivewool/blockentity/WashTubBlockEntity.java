package com.otectus.immersivewool.blockentity;

import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.job.StationKind;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.menu.WashTubMenu;
import com.otectus.immersivewool.recipe.ImportResolver;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.registry.ModBlockEntities;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.Notice;
import com.otectus.immersivewool.station.Planners;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidActionResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.EmptyHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Wool Wash Tub (spec 6): 4,000 mB of water, Wash and Dye modes, one batch of up to sixteen units per job. Fleece and
 * water may arrive in either order; a batch starts only from an explicit Start (or Auto-start when the server allows
 * passive processing). Water and material are reserved atomically; once a job runs, interruptions package it rather
 * than refunding consumed water.
 */
public class WashTubBlockEntity extends StationBlockEntity {
    public static final int MODE_WASH = 0;
    public static final int MODE_DYE = 1;
    private static final int SETTLE_TICKS = 40;

    private final FluidTank tank = new FluidTank(Slots.TUB_CAPACITY_MB, fs -> fs.getFluid().isSame(Fluids.WATER)) {
        @Override
        protected void onContentsChanged() {
            changedState();
        }
    };
    private LazyOptional<IFluidHandler> fluidCap = LazyOptional.empty();
    private int mode = MODE_WASH;
    @Nullable private TextileJob job;
    // Client view
    @Nullable private JobView view;
    private int clientWater;
    private ItemStack clientInput = ItemStack.EMPTY;
    private boolean clientOutput;
    private int htSubmerge;
    private boolean htDraining;
    private int htDyeRgb = 0x3F76E4;
    private boolean htDyeStaged;
    private int htPreviewCost;
    private ItemStack clientOutStack = ItemStack.EMPTY;

    public WashTubBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WASH_TUB.get(), pos, state, Slots.TUB_SIZE);
    }

    @Override
    public StationKind kind() {
        return StationKind.WASH_TUB;
    }

    public FluidTank tank() {
        return tank;
    }

    public int mode() {
        return mode;
    }

    @Nullable
    public TextileJob job() {
        return job;
    }

    @Override
    public boolean acceptsFromPlayer(int slot, ItemStack stack) {
        if (slot == Slots.TUB_INPUT) {
            return stack.getItem() instanceof MaterialItem || ImportResolver.resolve(stack, level != null && level.isClientSide()) != null
                    || (level != null && RecipeIndex.get(level).isDyeable(stack.getItem()));
        }
        if (slot == Slots.TUB_DYE) return level != null && RecipeIndex.get(level).dyeColor(stack.getItem()) != null;
        return false;
    }

    /** Stricter rule for hoppers and pipes: only what the selected mode can process. */
    private boolean automationAccepts(int slot, ItemStack stack) {
        if (level == null) return false;
        if (slot == Slots.TUB_DYE) return mode == MODE_DYE && RecipeIndex.get(level).dyeColor(stack.getItem()) != null;
        if (mode == MODE_WASH) return ImportResolver.stageOf(stack, false) == Stage.RAW;
        return RecipeIndex.get(level).isDyeable(stack.getItem());
    }

    // --------------------------------------------------------------------------------------------------- planning

    public JobPlan plan() {
        List<ItemStack> outputs = List.of(items.getStackInSlot(Slots.TUB_OUT_A), items.getStackInSlot(Slots.TUB_OUT_B));
        return mode == MODE_WASH
                ? Planners.wash(level, items.getStackInSlot(Slots.TUB_INPUT), tank.getFluidAmount(), outputs)
                : Planners.dye(level, items.getStackInSlot(Slots.TUB_INPUT), items.getStackInSlot(Slots.TUB_DYE), tank.getFluidAmount(), outputs);
    }

    /** Validated, atomic start. Returns a refusal or null. */
    @Nullable
    public Notice start(@Nullable ServerPlayer player, boolean automatic) {
        if (job != null) return Notice.of("station.busy");
        JobPlan plan = plan();
        if (!plan.ready()) return plan.blocker;
        if (automatic && plan.approximate) return Notice.of("import.approximate_manual");
        FluidStack drained = tank.drain(plan.water, IFluidHandler.FluidAction.SIMULATE);
        if (drained.getAmount() < plan.water) return Notice.of("tub.needs_water", plan.water - drained.getAmount(), plan.units);
        tank.drain(plan.water, IFluidHandler.FluidAction.EXECUTE);
        job = JobRunner.reserve(plan, items, player, JobRunner.dataGeneration());
        job.state = JobState.RUNNING;
        level.playSound(null, worldPosition, ModSounds.WATER_SLOSH.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
        changedState();
        flushVisual(true);
        return null;
    }

    @Override
    protected void tickServer() {
        if (job != null) {
            switch (job.state) {
                case RUNNING -> {
                    job.progressTicks++;
                    if (job.progressTicks >= job.durationTicks) complete();
                    else if (job.progressTicks % 10 == 0) {
                        markVisualDirty();
                        if (job.progressTicks % 40 == 0) {
                            level.playSound(null, worldPosition, ModSounds.WATER_SLOSH.get(), SoundSource.BLOCKS, 0.35F, 0.9F + level.random.nextFloat() * 0.2F);
                        }
                    }
                }
                case READY -> {
                    if (level.getGameTime() % 20 == 0 && JobRunner.retryDelivery(job, items, Slots.TUB_OUTPUTS)) {
                        job = null;
                        changedState();
                    }
                }
                default -> {
                }
            }
            return;
        }
        if (!autoStart || level.getGameTime() % 20 != 0 || level.getGameTime() - lastInputChange < SETTLE_TICKS) return;
        if (!EffectiveSettings.server().passiveProcessing() || items.getStackInSlot(Slots.TUB_INPUT).isEmpty()) return;
        start(null, true);
    }

    private void complete() {
        TextileJob finished = job;
        finished.progressTicks = finished.durationTicks;
        List<ItemStack> output = finished.guaranteedStacks(0);
        boolean delivered = JobRunner.deliver(finished, items, Slots.TUB_OUTPUTS, output);
        ServerPlayer starter = JobRunner.onlinePlayer((ServerLevel) level, finished.starter);
        job = delivered ? null : finished;
        htSubmerge = 0;
        htDraining = true;
        JobRunner.finishedCue(level, worldPosition);
        JobRunner.milestone(starter, finished.operation == Operation.WASHING ? "tub_wash" : "tub_dye");
        changedState();
        flushVisual(true);
    }

    public net.minecraftforge.items.IItemHandlerModifiable inventory() {
        return items;
    }

    public void setModeValue(int next) {
        if (job == null) {
            this.mode = (next == MODE_DYE) ? MODE_DYE : MODE_WASH;
            changedState();
            flushVisual(true);
        }
    }

    public void giveItemToPlayer(ServerPlayer player, ItemStack stack) {
        give(player, stack);
    }

    public void useFluidContainerDirect(ServerPlayer player, InteractionHand hand, ItemStack held) {
        useFluidContainer(player, hand, held);
    }

    public boolean hasReadyOutputs() {
        if (level != null && level.isClientSide) {
            return clientOutput || !clientOutStack.isEmpty() || (view != null && view.state() == JobState.READY);
        }
        if (job != null && job.state == JobState.READY && !job.pendingOutput.isEmpty()) return true;
        return !items.getStackInSlot(Slots.TUB_OUT_A).isEmpty() || !items.getStackInSlot(Slots.TUB_OUT_B).isEmpty();
    }

    public boolean collectOutputsToPlayer(ServerPlayer player) {
        if (player == null) return false;
        boolean collected = false;
        if (job != null && job.state == JobState.READY) {
            for (ItemStack s : new ArrayList<>(job.pendingOutput)) {
                if (!s.isEmpty()) {
                    give(player, s.copy());
                    collected = true;
                }
            }
            job.pendingOutput.clear();
            job = null;
        }
        for (int slot : Slots.TUB_OUTPUTS) {
            ItemStack out = items.getStackInSlot(slot);
            if (!out.isEmpty()) {
                give(player, out.copy());
                items.setStackInSlot(slot, ItemStack.EMPTY);
                collected = true;
            }
        }
        if (collected) {
            htDraining = false;
            htSubmerge = 0;
            changedState();
            flushVisual(true);
        }
        return collected;
    }

    public void liftToDrain() {
        htSubmerge = 0;
        htDraining = true;
        changedState();
        flushVisual(true);
    }

    public void setHandsOnState(int submergePermille, boolean draining) {
        this.htSubmerge = Math.max(0, Math.min(1000, submergePermille));
        this.htDraining = draining;
        markVisualDirty();
        flushVisual(false);
    }

    public boolean advanceHandsOnPress(ServerPlayer player, float depth) {
        int nextSub = Math.max(0, Math.min(1000, Math.round(depth * 1000f)));
        this.htSubmerge = nextSub;
        this.htDraining = false;
        if (job != null && job.state == JobState.RUNNING) {
            int boost = depth >= 0.40f ? Math.max(2, job.durationTicks / 5) : 1;
            job.progressTicks = Math.min(job.durationTicks, job.progressTicks + boost);
            if (job.progressTicks >= job.durationTicks) {
                complete();
                return true;
            }
            setChanged();
            flushVisual(true);
        } else {
            flushVisual(true);
        }
        return false;
    }

    @Override
    public String defaultShotHint() {
        return "tub";
    }

    @Override
    public boolean tryDirectWorldUse(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty() && FluidUtil.getFluidHandler(held.copyWithCount(1)).isPresent()) {
            useFluidContainer(player, hand, held);
            return true;
        }
        return false;
    }

    @Override
    public void onOperatorReleased(@Nullable ServerPlayer player, String reason) {
        htSubmerge = 0;
        markVisualDirty();
        flushVisual(false);
    }

    @Override
    public com.otectus.immersivewool.work.WorkCommandHandler.CommandResult handleWorkCommand(
            ServerPlayer player, com.otectus.immersivewool.network.packet.StationCommandPacket cmd) {
        return com.otectus.immersivewool.station.TubStationLogic.handle(this, player, cmd);
    }

    // ------------------------------------------------------------------------------------------------ interaction

    @Override
    public void use(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty() && FluidUtil.getFluidHandler(held.copyWithCount(1)).isPresent()) {
            useFluidContainer(player, hand, held);
            return;
        }
        if (held.isEmpty() && player.isShiftKeyDown() && job != null && job.state == JobState.READY) {
            takePending(player);
            return;
        }
        super.use(player, hand, hit);
    }

    /** Bucket and fluid-container handling: whole transfers only, the correct container returned once. */
    private void useFluidContainer(ServerPlayer player, InteractionHand hand, ItemStack held) {
        ItemStack single = held.copyWithCount(1);
        FluidStack contained = FluidUtil.getFluidContained(single).orElse(FluidStack.EMPTY);
        boolean creative = player.getAbilities().instabuild;
        if (!contained.isEmpty()) {
            if (!contained.getFluid().isSame(Fluids.WATER)) {
                notify(player, Notice.of("tub.only_water"));
                return;
            }
            FluidActionResult simulated = FluidUtil.tryEmptyContainer(single, tank, tank.getSpace(), null, false);
            if (!simulated.isSuccess()) {
                notify(player, Notice.of("tub.no_space", contained.getAmount(), tank.getSpace()));
                return;
            }
            FluidActionResult result = FluidUtil.tryEmptyContainer(single, tank, tank.getSpace(), player, true);
            if (!creative && result.isSuccess()) exchange(player, hand, held, result.getResult());
            return;
        }
        FluidActionResult simulated = FluidUtil.tryFillContainer(single, tank, tank.getFluidAmount(), null, false);
        if (!simulated.isSuccess()) {
            notify(player, Notice.of("tub.not_enough_to_fill"));
            return;
        }
        FluidActionResult result = FluidUtil.tryFillContainer(single, tank, tank.getFluidAmount(), player, true);
        if (!creative && result.isSuccess()) exchange(player, hand, held, result.getResult());
    }

    private static void exchange(ServerPlayer player, InteractionHand hand, ItemStack held, ItemStack result) {
        held.shrink(1);
        if (held.isEmpty()) player.setItemInHand(hand, result);
        else give(player, result);
    }

    public void takePending(ServerPlayer player) {
        if (job == null || job.state != JobState.READY) return;
        for (ItemStack stack : new ArrayList<>(job.pendingOutput)) give(player, stack.copy());
        job.pendingOutput.clear();
        job = null;
        changedState();
    }

    public void handleAction(ServerPlayer player, StationAction action) {
        switch (action) {
            case START -> {
                Notice refusal = start(player, false);
                if (refusal != null) notify(player, refusal);
            }
            case TOGGLE_MODE -> {
                if (job == null) {
                    mode = mode == MODE_WASH ? MODE_DYE : MODE_WASH;
                    changedState();
                }
            }
            case TOGGLE_AUTO -> toggleAutoStart();
            case TOGGLE_COMPARATOR -> toggleComparatorMode();
            case TAKE_OUTPUT -> takePending(player);
            case PACKAGE -> packageJob(player);
            case RECOVER_HELD -> recoverHeld(player);
            default -> {
            }
        }
    }

    /** Moves a running or held job out as one recovery item (no refund of consumed water). */
    private void packageJob(ServerPlayer player) {
        if (job == null || job.state == JobState.READY) return;
        give(player, com.otectus.immersivewool.item.UnfinishedTextileBatchItem.of(job));
        job = null;
        changedState();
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
        if (installed.state == JobState.COUNT_IN) installed.state = JobState.RUNNING;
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
            case 3 -> mode;
            case 4 -> flags();
            case 5 -> tank.getFluidAmount();
            case 6 -> job == null ? 0 : Math.max(0, job.durationTicks - job.progressTicks);
            case 7 -> job == null ? 0 : job.pendingOutput.stream().mapToInt(ItemStack::getCount).sum();
            default -> 0;
        };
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
    protected IItemHandler automationHandler(@Nullable Direction side) {
        if (side == Direction.UP) {
            return FacadeHandler.insertOnly(items, new int[]{Slots.TUB_INPUT, Slots.TUB_DYE}, this::automationAccepts);
        }
        if (side == Direction.DOWN) return FacadeHandler.extractOnly(items, Slots.TUB_OUTPUTS, slot -> true);
        return EmptyHandler.INSTANCE;
    }

    @Override
    protected int[] outputSlots() {
        return Slots.TUB_OUTPUTS;
    }

    @Override
    protected int stateSignal() {
        if (job == null) return items.getStackInSlot(Slots.TUB_INPUT).isEmpty() ? 0 : 1;
        return switch (job.state) {
            case READY -> 15;
            case HELD -> 1;
            default -> 7;
        };
    }

    // ------------------------------------------------------------------------------------------------- fluid cap

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER && side != Direction.DOWN && !remove) return fluidCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        fluidCap = LazyOptional.of(() -> tank);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        fluidCap = LazyOptional.of(() -> tank);
    }

    // ---------------------------------------------------------------------------------------------- persistence

    @Override
    protected void saveJobs(CompoundTag tag) {
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
        tag.putInt("Mode", mode);
        if (job != null) tag.put("Job", job.save());
    }

    @Override
    protected void loadJobs(CompoundTag tag) {
        tank.readFromNBT(tag.getCompound("Tank"));
        mode = tag.getInt("Mode") == MODE_DYE ? MODE_DYE : MODE_WASH;
        job = tag.contains("Job") ? TextileJob.load(tag.getCompound("Job")) : null;
    }

    @Override
    protected void writeVisual(CompoundTag tag) {
        tag.putShort("Water", (short) tank.getFluidAmount());
        tag.putByte("Mode", (byte) mode);
        ItemStack input = items.getStackInSlot(Slots.TUB_INPUT);
        if (!input.isEmpty()) tag.put("Input", input.copyWithCount(Math.min(4, input.getCount())).save(new CompoundTag()));
        ItemStack dye = items.getStackInSlot(Slots.TUB_DYE);
        ItemStack outStack = ItemStack.EMPTY;
        if (job != null && !job.pendingOutput.isEmpty()) outStack = job.pendingOutput.get(0);
        else if (!items.getStackInSlot(Slots.TUB_OUT_A).isEmpty()) outStack = items.getStackInSlot(Slots.TUB_OUT_A);
        else if (!items.getStackInSlot(Slots.TUB_OUT_B).isEmpty()) outStack = items.getStackInSlot(Slots.TUB_OUT_B);
        if (!outStack.isEmpty()) tag.put("OutStack", outStack.copyWithCount(1).save(new CompoundTag()));
        tag.putBoolean("Output", !items.getStackInSlot(Slots.TUB_OUT_A).isEmpty() || !items.getStackInSlot(Slots.TUB_OUT_B).isEmpty());
        if (job != null) tag.put("Job", JobView.of(job, "").save());
        tag.putShort("HtSub", (short) htSubmerge);
        tag.putBoolean("HtDrain", htDraining);
        tag.putInt("HtDyeRgb", com.otectus.immersivewool.station.TubStationLogic.previewColorRgb(this));
        tag.putBoolean("HtDyeStaged", !dye.isEmpty());
        int previewCost = 0;
        if (!dye.isEmpty() && level != null) {
            JobPlan preview = plan();
            previewCost = preview.ready() && preview.takes != null && preview.takes.length > Slots.TUB_DYE
                    ? Math.max(1, preview.takes[Slots.TUB_DYE]) : 1;
        }
        tag.putShort("HtDyeCost", (short) previewCost);
    }

    @Override
    protected void readVisual(CompoundTag tag) {
        clientWater = tag.getShort("Water");
        mode = tag.getByte("Mode");
        clientInput = tag.contains("Input") ? ItemStack.of(tag.getCompound("Input")) : ItemStack.EMPTY;
        clientOutStack = tag.contains("OutStack") ? ItemStack.of(tag.getCompound("OutStack")) : ItemStack.EMPTY;
        clientOutput = tag.getBoolean("Output");
        view = tag.contains("Job") ? JobView.load(tag.getCompound("Job")) : null;
        htSubmerge = tag.getShort("HtSub");
        htDraining = tag.getBoolean("HtDrain");
        htDyeRgb = tag.contains("HtDyeRgb") ? tag.getInt("HtDyeRgb") : 0x3F76E4;
        htDyeStaged = tag.getBoolean("HtDyeStaged");
        htPreviewCost = tag.getShort("HtDyeCost");
    }

    @Nullable
    public JobView view() {
        return view;
    }

    public int clientWater() {
        return clientWater;
    }

    public ItemStack clientInput() {
        return clientInput;
    }

    public ItemStack clientOutStack() {
        return clientOutStack;
    }

    public boolean clientOutput() {
        return clientOutput;
    }

    public float htSubmergeNorm() {
        return htSubmerge / 1000f;
    }

    public boolean htDraining() {
        return htDraining;
    }

    public int htDyeRgb() {
        return htDyeRgb;
    }

    public boolean htDyeStaged() {
        return htDyeStaged;
    }

    public int htPreviewCost() {
        return htPreviewCost;
    }

    // ------------------------------------------------------------------------------------------------------- menu

    @Override
    protected boolean quickInsertAccepts(int slot, ItemStack stack) {
        return automationAccepts(slot, stack);
    }

    @Override
    protected int[] quickInsertSlots() {
        return new int[]{Slots.TUB_INPUT, Slots.TUB_DYE};
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.immersive_wool.wash_tub");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new WashTubMenu(id, inventory, this);
    }

    @Override
    public boolean slotLocked(int slot) {
        return false;
    }
}
