package com.otectus.immersivewool.blockentity;

import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.StationKind;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.menu.DryingRackMenu;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.minigame.DryingMath;
import com.otectus.immersivewool.registry.ModBlockEntities;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.Notice;
import com.otectus.immersivewool.station.Planners;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.EmptyHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Fleece Drying Rack (spec 6): four independent lanes of up to sixteen matching Wet Fleece, each with its own passive
 * job. A lane loads while fleece is added, then starts drying once it has settled for two seconds or is full; from
 * then on nothing can merge into it, so added material never inherits nearly-finished progress. The environment is
 * sampled every 20 ticks (and right after a neighbouring block changes); rain reaching the rack pauses drying without
 * ever erasing progress. Work is integer milli-work, so saves and fractional rates stay exact.
 */
public class DryingRackBlockEntity extends StationBlockEntity {
    public static final int LANE_EMPTY = 0;
    public static final int LANE_LOADING = 1;
    public static final int LANE_DRYING = 2;
    public static final int LANE_DONE = 3;
    public static final int LANE_HELD = 4;
    public static final int LANE_READY = 5;
    public static final int REASON_SHELTERED = 0;
    public static final int REASON_SUNLIT = 1;
    public static final int REASON_COLD = 2;
    public static final int REASON_RAIN = 3;
    public static final int REASON_SUNLIT_COLD = 4;
    private static final int SETTLE_TICKS = 40;

    private final TextileJob[] jobs = new TextileJob[Slots.RACK_LANES];
    private final long[] lastInsert = new long[Slots.RACK_LANES];
    private final long[] lastCredit = new long[Slots.RACK_LANES];
    private int rate = DryingMath.BASE_RATE;
    private int reason = REASON_SHELTERED;
    private long nextSample;
    // Client view
    private final JobView[] views = new JobView[Slots.RACK_LANES];
    private final ItemStack[] clientLanes = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};

    public DryingRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRYING_RACK.get(), pos, state, Slots.RACK_LANES);
    }

    @Override
    public StationKind kind() {
        return StationKind.DRYING_RACK;
    }

    @Override
    protected int slotLimit(int slot) {
        return Slots.RACK_LANE_CAPACITY;
    }

    @Nullable
    public TextileJob job(int lane) {
        return jobs[lane];
    }

    public int laneState(int lane) {
        TextileJob job = jobs[lane];
        if (job != null) {
            return switch (job.state) {
                case HELD -> LANE_HELD;
                case READY -> LANE_READY;
                default -> LANE_DRYING;
            };
        }
        ItemStack contents = items.getStackInSlot(lane);
        if (contents.isEmpty()) return LANE_EMPTY;
        return level != null && Planners.dryable(level, contents) ? LANE_LOADING : LANE_DONE;
    }

    @Override
    public boolean acceptsFromPlayer(int lane, ItemStack stack) {
        if (level == null || jobs[lane] != null || !Planners.dryable(level, stack)) return false;
        ItemStack contents = items.getStackInSlot(lane);
        return contents.isEmpty() || (ItemStack.isSameItemSameTags(contents, stack) && Planners.dryable(level, contents));
    }

    @Override
    public boolean slotLocked(int lane) {
        return jobs[lane] != null;
    }

    /** True if a menu or hopper may take the lane's contents: only when no job owns the lane. */
    public boolean canTake(int lane) {
        return jobs[lane] == null;
    }

    @Override
    protected void onItemsChanged(int slot) {
        super.onItemsChanged(slot);
        if (level != null && slot >= 0 && slot < Slots.RACK_LANES) lastInsert[slot] = level.getGameTime();
    }

    // ------------------------------------------------------------------------------------------------ environment

    public void requestSample() {
        nextSample = 0;
    }

    /**
     * Exposure uses the motion-blocking heightmap (the same column rule vanilla uses for rain reaching a block), so it
     * is deterministic and independent of light-engine timing: any roof that stops rain also shelters the rack.
     */
    private void sample() {
        BlockPos above = worldPosition.above();
        boolean exposed = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, above).getY() <= above.getY();
        Biome biome = level.getBiome(above).value();
        boolean precipitation = exposed && level.isRaining() && biome.getPrecipitationAt(above) != Biome.Precipitation.NONE;
        boolean sunlit = exposed && !level.isRaining() && level.isDay();
        boolean cold = !biome.warmEnoughToRain(above);
        int newRate = DryingMath.rate(precipitation, sunlit, cold);
        int newReason = precipitation ? REASON_RAIN : sunlit && cold ? REASON_SUNLIT_COLD : sunlit ? REASON_SUNLIT : cold ? REASON_COLD : REASON_SHELTERED;
        if (newRate != rate || newReason != reason) {
            rate = newRate;
            reason = newReason;
            markVisualDirty();
        }
    }

    public int rate() {
        return rate;
    }

    public int reason() {
        return reason;
    }

    // ------------------------------------------------------------------------------------------------------ ticks

    @Override
    protected void tickServer() {
        long now = level.getGameTime();
        boolean busy = false;
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            TextileJob job = jobs[lane];
            if (job != null && (job.state == JobState.RUNNING || job.state == JobState.READY)) busy = true;
            else if (job == null && !items.getStackInSlot(lane).isEmpty() && laneState(lane) == LANE_LOADING) busy = true;
        }
        if (!busy) return;
        boolean sampleTick = now >= nextSample;
        if (sampleTick) {
            sample();
            nextSample = now + DryingMath.SAMPLE_INTERVAL;
        }
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            TextileJob job = jobs[lane];
            if (job == null) {
                ItemStack contents = items.getStackInSlot(lane);
                if (!contents.isEmpty() && sampleTick && (now - lastInsert[lane] >= SETTLE_TICKS || contents.getCount() >= Slots.RACK_LANE_CAPACITY)
                        && laneState(lane) == LANE_LOADING) {
                    startLane(lane, now);
                }
                continue;
            }
            if (job.state == JobState.RUNNING && sampleTick) {
                long elapsed = Math.max(0, now - lastCredit[lane]);
                lastCredit[lane] = now;
                job.progressTicks = (int) Math.min(72_000, job.progressTicks + elapsed);
                job.milliWork += DryingMath.earned((int) Math.min(elapsed, 200), rate);
                if (job.milliWork >= job.requiredMilliWork) {
                    completeLane(lane);
                } else {
                    markVisualDirty();
                    if (level instanceof ServerLevel srv && reason != REASON_RAIN
                            && job.requiredMilliWork > 0
                            && job.milliWork * 4 < job.requiredMilliWork * 3
                            && ((lane + (now / DryingMath.SAMPLE_INTERVAL)) & 1) == 0) {
                        var anchor = com.otectus.immersivewool.station.RackGeometry.laneAnchor(lane);
                        com.otectus.immersivewool.work.WorkNet.broadcastEffect(
                                srv, worldPosition,
                                com.otectus.immersivewool.network.packet.StationEffectPacket.EffectKind.WATER_DRIP,
                                false, 0x3F76E4, (float) anchor.x, (float) anchor.y - 0.08f, (float) anchor.z, 1);
                    }
                }
            } else if (job.state == JobState.READY && sampleTick) {
                if (JobRunner.retryDelivery(job, items, new int[]{lane})) {
                    jobs[lane] = null;
                    changedState();
                }
            }
        }
    }

    private void startLane(int lane, long now) {
        JobPlan plan = Planners.dry(level, items.getStackInSlot(lane));
        if (!plan.ready()) return;
        plan.takes = new int[Slots.RACK_LANES];
        plan.takes[lane] = items.getStackInSlot(lane).getCount();
        TextileJob job = JobRunner.reserve(plan, items, null, JobRunner.dataGeneration());
        job.state = JobState.RUNNING;
        jobs[lane] = job;
        lastCredit[lane] = now;
        changedState();
    }

    private void completeLane(int lane) {
        TextileJob job = jobs[lane];
        job.milliWork = job.requiredMilliWork;
        boolean delivered = JobRunner.deliver(job, items, new int[]{lane}, job.guaranteedStacks(0));
        jobs[lane] = delivered ? null : job;
        level.playSound(null, worldPosition, ModSounds.FIBER_RUSTLE.get(), SoundSource.BLOCKS, 0.6F, 1.1F);
        changedState();
        flushVisual(true);
    }

    // ------------------------------------------------------------------------------------------------ interaction

    /** Lane under the cursor: lane 0 is the top bar. */
    public static int laneAt(BlockHitResult hit) {
        double y = hit.getLocation().y - hit.getBlockPos().getY();
        return Math.max(0, Math.min(Slots.RACK_LANES - 1, Slots.RACK_LANES - 1 - (int) Math.floor(y * Slots.RACK_LANES)));
    }

    public net.minecraftforge.items.IItemHandlerModifiable inventory() {
        return items;
    }

    public boolean takeFinishedLane(ServerPlayer player, int lane) {
        if (lane < 0 || lane >= Slots.RACK_LANES) return false;
        if (laneState(lane) == LANE_DONE) {
            give(player, items.getStackInSlot(lane).copy());
            items.setStackInSlot(lane, ItemStack.EMPTY);
            changedState();
            flushVisual(true);
            return true;
        }
        if (laneState(lane) == LANE_READY) {
            TextileJob job = jobs[lane];
            if (job != null) {
                job.pendingOutput.forEach(s -> give(player, s.copy()));
                jobs[lane] = null;
                changedState();
                flushVisual(true);
                return true;
            }
        }
        return false;
    }

    public boolean takeAllFinishedLanes(ServerPlayer player) {
        boolean any = false;
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            if (takeFinishedLane(player, lane)) any = true;
        }
        return any;
    }

    @Override
    public String defaultShotHint() {
        return "rack";
    }

    @Override
    public boolean tryDirectWorldUse(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        int target = laneAt(hit);
        if (!held.isEmpty() && Planners.dryable(level, held)) {
            insertHeld(player, held, target);
            return true;
        }
        return false;
    }

    @Override
    public com.otectus.immersivewool.work.WorkCommandHandler.CommandResult handleWorkCommand(
            ServerPlayer player, com.otectus.immersivewool.network.packet.StationCommandPacket cmd) {
        return com.otectus.immersivewool.station.RackStationLogic.handle(this, player, cmd);
    }

    @Override
    public void use(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        int target = laneAt(hit);
        if (held.getItem() instanceof UnfinishedTextileBatchItem) {
            tryInstall(player, held, hit);
            return;
        }
        if (!held.isEmpty() && Planners.dryable(level, held)) {
            insertHeld(player, held, target);
            return;
        }
        if (held.isEmpty() && !player.isShiftKeyDown()) {
            if (takeDone(player, target)) return;
        }
        openMenu(player);
    }

    private void insertHeld(ServerPlayer player, ItemStack held, int target) {
        int lane = acceptsFromPlayer(target, held) ? target : -1;
        for (int i = 0; i < Slots.RACK_LANES && lane < 0; i++) {
            if (acceptsFromPlayer(i, held)) lane = i;
        }
        if (lane < 0) {
            notify(player, jobs[target] != null ? Notice.of("rack.lane_busy") : Notice.of("rack.full"));
            return;
        }
        ItemStack remainder = items.insertItem(lane, held.copy(), false);
        held.setCount(remainder.getCount());
        level.playSound(null, worldPosition, ModSounds.FIBER_RUSTLE.get(), SoundSource.BLOCKS, 0.5F, 0.9F);
    }

    /** Takes finished fleece: the targeted lane first, otherwise every finished lane. */
    private boolean takeDone(ServerPlayer player, int target) {
        boolean took = false;
        for (int pass = 0; pass < 2 && !took; pass++) {
            for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
                if (pass == 0 && lane != target) continue;
                if (laneState(lane) == LANE_DONE) {
                    give(player, items.getStackInSlot(lane).copy());
                    items.setStackInSlot(lane, ItemStack.EMPTY);
                    took = true;
                } else if (laneState(lane) == LANE_READY) {
                    TextileJob job = jobs[lane];
                    job.pendingOutput.forEach(s -> give(player, s.copy()));
                    jobs[lane] = null;
                    changedState();
                    took = true;
                }
            }
        }
        return took;
    }

    public void handleAction(ServerPlayer player, StationAction action) {
        switch (action) {
            case PACKAGE_LANE_0 -> packageLane(player, 0);
            case PACKAGE_LANE_1 -> packageLane(player, 1);
            case PACKAGE_LANE_2 -> packageLane(player, 2);
            case PACKAGE_LANE_3 -> packageLane(player, 3);
            case TOGGLE_COMPARATOR -> toggleComparatorMode();
            case RECOVER_HELD -> {
                for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
                    if (jobs[lane] != null && jobs[lane].isHeld()) {
                        TextileJob reread = TextileJob.load(jobs[lane].save());
                        if (!reread.isHeld()) {
                            jobs[lane] = reread;
                            lastCredit[lane] = level.getGameTime();
                        }
                    }
                }
                changedState();
            }
            default -> {
            }
        }
    }

    /** Partial-work removal: the lane's job leaves as one Unfinished Textile Batch, progress included. */
    private void packageLane(ServerPlayer player, int lane) {
        TextileJob job = jobs[lane];
        if (job == null || job.state == JobState.READY) return;
        give(player, UnfinishedTextileBatchItem.of(job));
        jobs[lane] = null;
        changedState();
    }

    @Override
    @Nullable
    protected Notice install(TextileJob job, BlockHitResult hit) {
        int target = laneAt(hit);
        int lane = -1;
        if (jobs[target] == null && items.getStackInSlot(target).isEmpty()) lane = target;
        for (int i = 0; i < Slots.RACK_LANES && lane < 0; i++) {
            if (jobs[i] == null && items.getStackInSlot(i).isEmpty()) lane = i;
        }
        if (lane < 0) return Notice.of("rack.no_empty_lane");
        if (job.state == JobState.COUNT_IN || job.state == JobState.SEALED) job.state = JobState.RUNNING;
        jobs[lane] = job;
        lastCredit[lane] = level.getGameTime();
        return null;
    }

    // ------------------------------------------------------------------------------------------- station contract

    @Override
    protected int dataValue(int index) {
        if (index >= 0 && index < 4) return laneState(index);
        if (index == 4) return flags();
        if (index == 5) return rate;
        if (index == 6) return reason;
        if (index >= 7 && index < 11) {
            TextileJob job = jobs[index - 7];
            return job == null ? 0 : job.passiveProgress() / 10;
        }
        if (index >= 11 && index < 15) {
            int lane = index - 11;
            if (jobs[lane] != null || level == null) return 0;
            return (int) Math.max(0, SETTLE_TICKS - (level.getGameTime() - lastInsert[lane]));
        }
        return 0;
    }

    @Override
    protected List<TextileJob> allJobs() {
        List<TextileJob> all = new ArrayList<>();
        for (TextileJob job : jobs) {
            if (job != null) all.add(job);
        }
        return all;
    }

    @Override
    protected void clearJobs() {
        java.util.Arrays.fill(jobs, null);
    }

    @Override
    protected IItemHandler automationHandler(@Nullable Direction side) {
        int[] lanes = {0, 1, 2, 3};
        if (side == Direction.UP) return FacadeHandler.insertOnly(items, lanes, this::acceptsFromPlayer);
        if (side == Direction.DOWN) return FacadeHandler.extractOnly(items, lanes, lane -> laneState(lane) == LANE_DONE);
        return EmptyHandler.INSTANCE;
    }

    @Override
    protected int[] outputSlots() {
        return new int[]{0, 1, 2, 3};
    }

    @Override
    public int comparatorSignal() {
        if (comparatorShowsState) return stateSignal();
        int done = 0;
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            if (laneState(lane) == LANE_DONE || laneState(lane) == LANE_READY) done++;
        }
        return done == 0 ? 0 : Math.min(15, done * 4 - 1);
    }

    @Override
    protected int stateSignal() {
        int signal = 0;
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            int state = laneState(lane);
            signal = Math.max(signal, switch (state) {
                case LANE_DONE, LANE_READY -> 15;
                case LANE_DRYING -> 7;
                case LANE_LOADING, LANE_HELD -> 1;
                default -> 0;
            });
        }
        return signal;
    }

    // ---------------------------------------------------------------------------------------------- persistence

    @Override
    protected void saveJobs(CompoundTag tag) {
        ListTag list = new ListTag();
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            CompoundTag laneTag = new CompoundTag();
            laneTag.putInt("Lane", lane);
            if (jobs[lane] != null) laneTag.put("Job", jobs[lane].save());
            list.add(laneTag);
        }
        tag.put("Lanes", list);
    }

    @Override
    protected void loadJobs(CompoundTag tag) {
        java.util.Arrays.fill(jobs, null);
        ListTag list = tag.getList("Lanes", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag laneTag = list.getCompound(i);
            int lane = laneTag.getInt("Lane");
            if (lane >= 0 && lane < Slots.RACK_LANES && laneTag.contains("Job")) jobs[lane] = TextileJob.load(laneTag.getCompound("Job"));
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            // Offline or unloaded time never counts: credit starts again from now.
            java.util.Arrays.fill(lastCredit, level.getGameTime());
            nextSample = 0;
        }
    }

    @Override
    protected void writeVisual(CompoundTag tag) {
        tag.putShort("Rate", (short) rate);
        tag.putByte("Reason", (byte) reason);
        ListTag lanes = new ListTag();
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            CompoundTag laneTag = new CompoundTag();
            ItemStack contents = items.getStackInSlot(lane);
            if (!contents.isEmpty()) laneTag.put("Contents", contents.save(new CompoundTag()));
            if (jobs[lane] != null) laneTag.put("Job", JobView.of(jobs[lane], "").save());
            lanes.add(laneTag);
        }
        tag.put("Lanes", lanes);
    }

    @Override
    protected void readVisual(CompoundTag tag) {
        rate = tag.getShort("Rate");
        reason = tag.getByte("Reason");
        ListTag lanes = tag.getList("Lanes", Tag.TAG_COMPOUND);
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            CompoundTag laneTag = lane < lanes.size() ? lanes.getCompound(lane) : new CompoundTag();
            clientLanes[lane] = laneTag.contains("Contents") ? ItemStack.of(laneTag.getCompound("Contents")) : ItemStack.EMPTY;
            views[lane] = laneTag.contains("Job") ? JobView.load(laneTag.getCompound("Job")) : null;
        }
    }

    @Nullable
    public JobView view(int lane) {
        return views[lane];
    }

    public ItemStack clientLane(int lane) {
        return clientLanes[lane];
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.immersive_wool.drying_rack");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new DryingRackMenu(id, inventory, this);
    }

    /** Server-side helper for tests and the inspect command. */
    public ServerLevel serverLevel() {
        return (ServerLevel) level;
    }
}
