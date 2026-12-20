package com.otectus.immersivewool.blockentity;

import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.StationKind;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.session.SessionManager;
import com.otectus.immersivewool.station.Notice;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Shared station behaviour: a bounded public inventory, job ledgers, one centralised removal path, sided capabilities
 * with correct {@link LazyOptional} lifecycle, comparator output, and a compact visual sync for renderers and open
 * screens. Empty stations do no per-tick work beyond an immediate return.
 */
public abstract class StationBlockEntity extends BlockEntity implements MenuProvider {
    /** Ticks between visual update packets while something changes continuously. */
    private static final int VISUAL_SYNC_INTERVAL = 10;
    public static final int FLAG_AUTO = 1;
    public static final int FLAG_COMPARATOR_STATE = 2;
    public static final int FLAG_MIX_GRADES = 4;
    public static final int FLAG_SESSION = 8;
    public static final int FLAG_SHARED = 16;

    protected final ItemStackHandler items;
    protected boolean autoStart;
    protected boolean comparatorShowsState;
    protected int revision;
    protected long lastInputChange;
    protected long instanceId = nextInstanceId();
    private boolean removalHandled;
    private boolean visualDirty;
    private long lastVisualSync = -VISUAL_SYNC_INTERVAL;

    private static long nextInstanceId() {
        long id = java.util.concurrent.ThreadLocalRandom.current().nextLong();
        return id == 0L ? 1L : id;
    }

    private LazyOptional<IItemHandler> upCap = LazyOptional.empty();
    private LazyOptional<IItemHandler> sideCap = LazyOptional.empty();
    private LazyOptional<IItemHandler> downCap = LazyOptional.empty();

    protected final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return dataValue(index);
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };
    public static final int DATA_COUNT = 24;

    protected StationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int size) {
        super(type, pos, state);
        this.items = new ItemStackHandler(size) {
            @Override
            protected void onContentsChanged(int slot) {
                StationBlockEntity.this.onItemsChanged(slot);
            }

            @Override
            public int getSlotLimit(int slot) {
                return StationBlockEntity.this.slotLimit(slot);
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return StationBlockEntity.this.acceptsFromPlayer(slot, stack);
            }
        };
    }

    public abstract StationKind kind();

    public ItemStackHandler items() {
        return items;
    }

    public ContainerData data() {
        return data;
    }

    public int revision() {
        return revision;
    }

    protected int slotLimit(int slot) {
        return 64;
    }

    /** What a player may place in a slot through the station screen. Output slots return false. */
    public abstract boolean acceptsFromPlayer(int slot, ItemStack stack);

    /** True while a slot is owned by an active reservation and must not change. */
    public boolean slotLocked(int slot) {
        return false;
    }

    /** Synced menu values; see the screen classes for the meaning of each index. */
    protected abstract int dataValue(int index);

    /** Every job this station holds, for packaging into recovery items. */
    protected abstract List<TextileJob> allJobs();

    /** Forget every job after packaging. */
    protected abstract void clearJobs();

    protected abstract void tickServer();

    protected abstract IItemHandler automationHandler(@Nullable Direction side);

    /** Output slots used for the default comparator reading. */
    protected abstract int[] outputSlots();

    /** 0 idle, 1 waiting, 7 processing or sealed, 15 output ready (comparator state mode). */
    protected abstract int stateSignal();

    protected void onItemsChanged(int slot) {
        revision++;
        if (level != null) lastInputChange = level.getGameTime();
        setChanged();
        markVisualDirty();
    }

    public static <T extends StationBlockEntity> void serverTick(Level level, BlockPos pos, BlockState state, T station) {
        station.tickServer();
        station.flushVisual(false);
    }

    // ------------------------------------------------------------------------------------------------ interaction

    /** Right-click. Default: install a held recovery batch, otherwise open the screen. */
    public void use(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof UnfinishedTextileBatchItem) {
            tryInstall(player, held, hit);
            return;
        }
        if (!held.isEmpty() && !player.isShiftKeyDown() && quickInsert(player, held)) return;
        openMenu(player);
    }

    public final long instanceId() {
        return instanceId;
    }

    public void legacyUse(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        use(player, hand, hit);
    }

    public String defaultShotHint() {
        return "default";
    }

    public boolean tryDirectWorldUse(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        return false;
    }

    public boolean tryInstallFromWorld(ServerPlayer player, ItemStack held, BlockHitResult hit) {
        int before = held.getCount();
        tryInstall(player, held, hit);
        return held.getCount() < before;
    }

    public boolean quickInsertFromWorld(ServerPlayer player, ItemStack held, BlockHitResult hit) {
        return quickInsert(player, held);
    }

    public void onOperatorFocused(ServerPlayer player) {}

    public void onOperatorReleased(@org.jetbrains.annotations.Nullable ServerPlayer player, String reason) {}

    public com.otectus.immersivewool.work.WorkCommandHandler.CommandResult handleWorkCommand(
            ServerPlayer player, com.otectus.immersivewool.network.packet.StationCommandPacket cmd) {
        return com.otectus.immersivewool.work.WorkCommandHandler.CommandResult.reject("unsupported");
    }

    /** Slots a right-click with an item stages into, in order (tools first). */
    protected int[] quickInsertSlots() {
        return new int[0];
    }

    /** What a right-click may stage: by default what the screen accepts; stations narrow it to the current mode. */
    protected boolean quickInsertAccepts(int slot, ItemStack stack) {
        return acceptsFromPlayer(slot, stack);
    }

    /** Stages the held stack into the first slot that accepts it; true if anything moved. */
    private boolean quickInsert(ServerPlayer player, ItemStack held) {
        for (int slot : quickInsertSlots()) {
            if (slotLocked(slot) || !quickInsertAccepts(slot, held)) continue;
            ItemStack remainder = items.insertItem(slot, held.copy(), false);
            if (remainder.getCount() == held.getCount()) continue;
            held.setCount(remainder.getCount());
            if (level != null) {
                level.playSound(null, worldPosition, com.otectus.immersivewool.registry.ModSounds.FIBER_RUSTLE.get(),
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, 1.0F);
            }
            return true;
        }
        return false;
    }

    public void openMenu(ServerPlayer player) {
        NetworkHooks.openScreen(player, this, worldPosition);
    }

    /** Installs a recovery batch into an idle compatible station; the item is consumed in the same tick. */
    protected void tryInstall(ServerPlayer player, ItemStack held, BlockHitResult hit) {
        TextileJob job = UnfinishedTextileBatchItem.job(held);
        if (job == null) {
            notify(player, Notice.of("batch.empty"));
            return;
        }
        if (job.operation.station() != kind()) {
            notify(player, Notice.of("batch.wrong_station", Component.translatable(job.operation.station().translationKey())));
            return;
        }
        Notice refusal = install(job, hit);
        if (refusal != null) {
            notify(player, refusal);
            return;
        }
        held.shrink(1);
        revision++;
        setChanged();
        markVisualDirty();
        notify(player, Notice.of("batch.installed"));
    }

    /** Takes ownership of a ledger if the station (or targeted lane) is idle; null on success. */
    @Nullable
    protected abstract Notice install(TextileJob job, BlockHitResult hit);

    public static void notify(ServerPlayer player, Notice notice) {
        player.displayClientMessage(notice.component().withStyle(ChatFormatting.YELLOW), true);
    }

    // ---------------------------------------------------------------------------------------------------- removal

    /**
     * The one removal path (player break, explosion, command, replacement). Seals any active session, drops the public
     * inventory, and turns every job into exactly one Unfinished Textile Batch. Repeated callbacks do nothing.
     */
    public final void onStationRemoved() {
        if (removalHandled || level == null || level.isClientSide()) return;
        removalHandled = true;
        com.otectus.immersivewool.work.StationLeases.releaseStation(level, worldPosition, instanceId, "station_removed");
        SessionManager.sealStation(this, "station_removed");
        BlockPos pos = worldPosition;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (!stack.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack.copy());
            items.setStackInSlot(slot, ItemStack.EMPTY);
        }
        for (TextileJob job : allJobs()) {
            if (job.state == JobState.COUNT_IN) job.state = JobState.SEALED;
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, UnfinishedTextileBatchItem.of(job));
        }
        clearJobs();
        dropExtra(pos);
        setChanged();
    }

    /** Station-specific contents outside the item handler (rack lanes). */
    protected void dropExtra(BlockPos pos) {
    }

    public boolean removalHandled() {
        return removalHandled;
    }

    // ------------------------------------------------------------------------------------------------- comparator

    public int comparatorSignal() {
        if (comparatorShowsState) return stateSignal();
        int[] outputs = outputSlots();
        if (outputs.length == 0) return 0;
        float fullness = 0;
        boolean any = false;
        for (int slot : outputs) {
            ItemStack stack = items.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                fullness += stack.getCount() / (float) Math.min(items.getSlotLimit(slot), stack.getMaxStackSize());
                any = true;
            }
        }
        return (int) Math.floor(fullness / outputs.length * 14.0F) + (any ? 1 : 0);
    }

    public void toggleComparatorMode() {
        comparatorShowsState = !comparatorShowsState;
        changedState();
    }

    public void toggleAutoStart() {
        autoStart = !autoStart;
        changedState();
    }

    protected void changedState() {
        revision++;
        setChanged();
        markVisualDirty();
        if (level != null) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    protected int flags() {
        int flags = 0;
        if (autoStart) flags |= FLAG_AUTO;
        if (comparatorShowsState) flags |= FLAG_COMPARATOR_STATE;
        return flags;
    }

    // -------------------------------------------------------------------------------------------- give / helpers

    protected static void give(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty()) ItemHandlerHelper.giveItemToPlayer(player, stack);
    }

    // ---------------------------------------------------------------------------------------------- capabilities

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER && !remove) {
            if (side == Direction.UP) return upCap.cast();
            if (side == Direction.DOWN) return downCap.cast();
            if (side != null) return sideCap.cast();
            return LazyOptional.empty();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        createCaps();
    }

    private void createCaps() {
        upCap = LazyOptional.of(() -> automationHandler(Direction.UP));
        sideCap = LazyOptional.of(() -> automationHandler(Direction.NORTH));
        downCap = LazyOptional.of(() -> automationHandler(Direction.DOWN));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        upCap.invalidate();
        sideCap.invalidate();
        downCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        createCaps();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null && !level.isClientSide()) {
            com.otectus.immersivewool.work.StationLeases.releaseStation(level, worldPosition, instanceId, "chunk_unloaded");
            SessionManager.sealStation(this, "chunk_unloaded");
        }
    }

    // ------------------------------------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
        tag.putBoolean("Auto", autoStart);
        tag.putBoolean("ComparatorState", comparatorShowsState);
        tag.putLong("Instance", instanceId);
        saveJobs(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) {
            CompoundTag itemsTag = tag.getCompound("Items");
            // The layout is fixed; a mismatched size is clamped rather than resized.
            itemsTag.putInt("Size", items.getSlots());
            items.deserializeNBT(itemsTag);
        }
        autoStart = tag.getBoolean("Auto");
        comparatorShowsState = tag.getBoolean("ComparatorState");
        loadJobs(tag);
        if (tag.contains("Instance") && tag.getLong("Instance") != 0L) {
            instanceId = tag.getLong("Instance");
        }
        if (tag.contains("Visual")) readVisual(tag.getCompound("Visual"));
    }

    protected abstract void saveJobs(CompoundTag tag);

    protected abstract void loadJobs(CompoundTag tag);

    // ------------------------------------------------------------------------------------------------ visual sync

    /** Compact render/screen state: what is visible, never the full ledger. */
    protected abstract void writeVisual(CompoundTag tag);

    protected abstract void readVisual(CompoundTag tag);

    public void markVisualDirty() {
        visualDirty = true;
    }

    /** Sends the visual state now if it changed (forced) or at most every {@link #VISUAL_SYNC_INTERVAL} ticks. */
    public void flushVisual(boolean force) {
        if (!visualDirty || level == null || level.isClientSide()) return;
        long now = level.getGameTime();
        if (!force && now - lastVisualSync < VISUAL_SYNC_INTERVAL) return;
        visualDirty = false;
        lastVisualSync = now;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Instance", instanceId);
        CompoundTag visual = new CompoundTag();
        writeVisual(visual);
        tag.put("Visual", visual);
        return tag;
    }

    public void syncClientInstanceId(long id) {
        if (id != 0L) {
            this.instanceId = id;
        }
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        if (tag.contains("Instance") && tag.getLong("Instance") != 0L) {
            instanceId = tag.getLong("Instance");
        }
        if (tag.contains("Visual")) readVisual(tag.getCompound("Visual"));
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) handleUpdateTag(tag);
    }
}
