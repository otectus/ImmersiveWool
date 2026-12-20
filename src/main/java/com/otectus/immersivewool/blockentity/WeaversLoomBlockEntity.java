package com.otectus.immersivewool.blockentity;

import com.otectus.immersivewool.api.TextileWovenEvent;
import com.otectus.immersivewool.item.YarnItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.job.StationKind;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.menu.WeaversLoomMenu;
import com.otectus.immersivewool.minigame.Craftsmanship;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.registry.ModBlockEntities;
import com.otectus.immersivewool.registry.ModTags;
import com.otectus.immersivewool.session.SessionResult;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.Planners;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Weaver's Loom (spec 8): the scored weave-and-pack session for graded yarn, with the bounded craftsmanship bonus
 * calculated once at completion, and unscored fixed-yield weaving for string. It never replaces or touches the vanilla
 * loom or its banner menu.
 */
public class WeaversLoomBlockEntity extends ActiveStationBlockEntity {
    private boolean mixGrades;
    private String lastRecipeId = "";
    private com.otectus.immersivewool.minigame.HandsOnWeaving.WeaveStyle lastStyle =
            com.otectus.immersivewool.minigame.HandsOnWeaving.WeaveStyle.TABBY;

    @Nullable
    private com.otectus.immersivewool.minigame.HandsOnWeaving liveSim;

    // Client-synced hands-on visual state
    private boolean hlActive;
    private int hlStage;
    private int hlStyle;
    private int hlWarp;
    private int hlRowsTotal = 4;
    private int hlRowsPacked;
    private int hlShuttle;
    private int hlBeater;
    private int hlFlags;
    private int hlRowMin;
    private int hlRowMax;
    private int hlRowMask;
    private int hlMainColor = 0xECE5D8;
    private int hlAccentColor = 0xF5EFE4;
    private ItemStack clientOutStack = ItemStack.EMPTY;
    private ItemStack clientToolStack = ItemStack.EMPTY;
    private ItemStack clientYarn = ItemStack.EMPTY;

    public WeaversLoomBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WEAVERS_LOOM.get(), pos, state, Slots.LOOM_SIZE);
    }

    @Override
    public StationKind kind() {
        return StationKind.WEAVERS_LOOM;
    }

    @Override
    protected int toolSlot() {
        return Slots.LOOM_TOOL;
    }

    @Override
    protected int[] outputSlots() {
        return Slots.LOOM_OUTPUTS;
    }

    public boolean mixGrades() {
        return mixGrades;
    }

    public String lastRecipeId() {
        return lastRecipeId;
    }

    public void setLastRecipeId(String id) {
        this.lastRecipeId = id == null ? "" : id;
        changedState();
    }

    public com.otectus.immersivewool.minigame.HandsOnWeaving.WeaveStyle lastStyle() {
        return lastStyle;
    }

    public void setLastStyle(com.otectus.immersivewool.minigame.HandsOnWeaving.WeaveStyle style) {
        this.lastStyle = style == null ? com.otectus.immersivewool.minigame.HandsOnWeaving.WeaveStyle.TABBY : style;
        changedState();
    }

    public net.minecraftforge.items.IItemHandlerModifiable inventory() {
        return items;
    }

    public boolean hasSecondaryColorInInputs() {
        net.minecraft.world.item.DyeColor first = null;
        for (int i = 0; i < Slots.LOOM_INPUTS; i++) {
            ItemStack s = items.getStackInSlot(Slots.LOOM_INPUT_FIRST + i);
            if (s.getItem() instanceof com.otectus.immersivewool.item.MaterialItem m) {
                if (first == null) first = m.color();
                else if (m.color() != first) return true;
            }
        }
        return false;
    }

    public boolean hasReadyOutputs() {
        if (level != null && level.isClientSide) {
            JobView v = view();
            return hlHasOutput() || !clientOutStack.isEmpty() || (v != null && v.state() == JobState.READY);
        }
        if (job != null && job.state == JobState.READY && !job.pendingOutput.isEmpty()) return true;
        for (int s : outputSlots()) {
            if (!items.getStackInSlot(s).isEmpty()) return true;
        }
        return false;
    }

    @Nullable
    public com.otectus.immersivewool.minigame.HandsOnWeaving liveSim() {
        return liveSim;
    }

    @Nullable
    public com.otectus.immersivewool.minigame.HandsOnWeaving ensureLiveSim() {
        if (job == null || !job.operation.active()) {
            liveSim = null;
            return null;
        }
        if (job.state == JobState.SEALED || job.state == JobState.COUNT_IN) {
            job.state = JobState.RUNNING;
        }
        if (liveSim == null) {
            int yScore = Craftsmanship.representativeYarnScore(job.yarnWeightedSum, job.yarnTotal);
            liveSim = com.otectus.immersivewool.minigame.HandsOnWeaving.loadState(job.simState, lastStyle, job.units, yScore);
        }
        return liveSim;
    }

    public void setLiveSim(@Nullable com.otectus.immersivewool.minigame.HandsOnWeaving sim) {
        this.liveSim = sim;
    }

    public void clearLiveSim() {
        this.liveSim = null;
    }

    public void syncLiveSimToJob(boolean immediate) {
        if (job != null && liveSim != null) {
            job.simState = liveSim.saveState();
            job.workStarted = true;
            if (immediate) {
                changedState();
                flushVisual(true);
            } else {
                markVisualDirty();
                setChanged();
            }
        } else if (immediate) {
            changedState();
            flushVisual(true);
        } else {
            markVisualDirty();
        }
    }

    @Override
    protected void tickServer() {
        super.tickServer();
        if (liveSim != null && liveSim.repeatActive() && job != null && level != null
                && !com.otectus.immersivewool.session.SessionManager.isControlled(this)
                && com.otectus.immersivewool.work.StationLeases.getForStation(level, worldPosition) != null) {
            int beforeRows = liveSim.packedRows();
            boolean beforeLoose = liveSim.rowHasLooseWeft();
            liveSim.stepRepeat(1);
            job.simState = liveSim.saveState();
            job.workStarted = true;
            boolean packed = liveSim.packedRows() > beforeRows;
            if (packed && level instanceof net.minecraft.server.level.ServerLevel srv) {
                srv.playSound(null, worldPosition, com.otectus.immersivewool.registry.ModSounds.BEATER_PACK.get(),
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.55f, 0.96f);
            } else if (!beforeLoose && liveSim.rowHasLooseWeft() && level instanceof net.minecraft.server.level.ServerLevel srv) {
                srv.playSound(null, worldPosition, com.otectus.immersivewool.registry.ModSounds.SHUTTLE_PASS.get(),
                        net.minecraft.sounds.SoundSource.BLOCKS, 0.45f, 1.0f);
            }
            if (packed || !liveSim.repeatActive() || level.getGameTime() % 2 == 0) {
                setChanged();
                flushVisual(packed || !liveSim.repeatActive());
            }
        }
    }

    @Override
    public String defaultShotHint() {
        return "loom";
    }

    @Override
    public void onOperatorFocused(ServerPlayer player) {
        if (job != null && job.operation.active() && !com.otectus.immersivewool.session.SessionManager.isControlled(this)) {
            if (job.state == JobState.SEALED || job.state == JobState.COUNT_IN) {
                job.state = JobState.RUNNING;
            }
            ensureLiveSim();
            changedState();
            flushVisual(true);
        }
        com.otectus.immersivewool.station.LoomStationLogic.sendOffers(this, player);
    }

    @Override
    public void onOperatorReleased(@Nullable ServerPlayer player, String reason) {
        if (job != null && job.operation.active() && !com.otectus.immersivewool.session.SessionManager.isControlled(this)) {
            if (liveSim != null) {
                liveSim.setRepeat(false);
                job.simState = liveSim.saveState();
                job.workStarted = true;
            }
            if (job.state == JobState.RUNNING) {
                job.state = JobState.SEALED;
            }
            changedState();
            flushVisual(true);
        }
    }

    @Override
    public com.otectus.immersivewool.work.WorkCommandHandler.CommandResult handleWorkCommand(
            ServerPlayer player, com.otectus.immersivewool.network.packet.StationCommandPacket cmd) {
        return com.otectus.immersivewool.station.LoomStationLogic.handle(this, player, cmd);
    }

    @Override
    protected int flags() {
        return super.flags() | (mixGrades ? FLAG_MIX_GRADES : 0);
    }

    private List<ItemStack> inputs() {
        List<ItemStack> inputs = new ArrayList<>(Slots.LOOM_INPUTS);
        for (int i = 0; i < Slots.LOOM_INPUTS; i++) inputs.add(items.getStackInSlot(Slots.LOOM_INPUT_FIRST + i));
        return inputs;
    }

    @Override
    public JobPlan plan() {
        List<ItemStack> outputs = List.of(items.getStackInSlot(Slots.LOOM_OUT_A), items.getStackInSlot(Slots.LOOM_OUT_B));
        return Planners.weave(level, inputs(), items.getStackInSlot(Slots.LOOM_TOOL), outputs, mixGrades);
    }

    @Override
    public boolean acceptsFromPlayer(int slot, ItemStack stack) {
        if (level == null || slotLocked(slot)) return false;
        if (slot == Slots.LOOM_TOOL) return stack.is(ModTags.WEAVING_TOOLS);
        if (slot >= Slots.LOOM_INPUT_FIRST && slot < Slots.LOOM_INPUT_FIRST + Slots.LOOM_INPUTS) {
            return stack.getItem() instanceof YarnItem || RecipeIndex.get(level).weaving(stack.getItem()) != null;
        }
        return false;
    }

    private boolean automationAccepts(int slot, ItemStack stack) {
        if (level == null || job != null) return false;
        if (slot == Slots.LOOM_TOOL) return stack.is(ModTags.WEAVING_TOOLS);
        return RecipeIndex.get(level).weaving(stack.getItem()) != null;
    }

    @Override
    protected IItemHandler automationHandler(@Nullable Direction side) {
        if (side == Direction.UP) return FacadeHandler.insertOnly(items, new int[]{0, 1, 2, 3}, this::automationAccepts);
        if (side == Direction.DOWN) return FacadeHandler.extractOnly(items, Slots.LOOM_OUTPUTS, slot -> true);
        return FacadeHandler.insertOnly(items, new int[]{Slots.LOOM_TOOL}, this::automationAccepts);
    }

    @Override
    protected boolean autoStartAllowed() {
        return false;
    }

    @Override
    protected void stationAction(ServerPlayer player, StationAction action) {
        if (action == StationAction.TOGGLE_MIX_GRADES && job == null) {
            mixGrades = !mixGrades;
            changedState();
        }
    }

    @Override
    protected ActiveOutcome activeOutcome(TextileJob job, int score) {
        int quality = Craftsmanship.quality(job.yarnWeightedSum, job.yarnTotal, score);
        int bonus = Math.min(job.maxBonus, Craftsmanship.bonusWool(job.resultCount, quality, job.bonusPercent));
        job.score = score;
        job.quality = quality;
        job.bonus = bonus;
        List<ItemStack> output = job.guaranteedStacks(bonus);
        int yarnScore = Craftsmanship.representativeYarnScore(job.yarnWeightedSum, job.yarnTotal);
        SessionResult result = new SessionResult(SessionResult.WEAVING, score, -1, yarnScore, score, quality,
                job.resultCount, bonus, job.maxBonus);
        return new ActiveOutcome(output, result, "weave", bonus > 0 ? "bonus_wool" : null);
    }

    @Override
    protected void postEvent(TextileJob job, ActiveOutcome outcome) {
        ItemStack total = job.resultTemplate.copy();
        total.setCount(job.resultCount + job.bonus);
        MinecraftForge.EVENT_BUS.post(new TextileWovenEvent(job.id, job.recipeId, total, job.resultCount, job.bonus, true,
                Craftsmanship.representativeYarnScore(job.yarnWeightedSum, job.yarnTotal), job.score, job.quality,
                job.starter, job.finisher));
    }

    @Override
    protected void postPassiveEvent(TextileJob finished) {
        if (finished.operation != Operation.FIXED_WEAVING) return;
        ItemStack total = finished.resultTemplate.copy();
        total.setCount(finished.resultCount);
        MinecraftForge.EVENT_BUS.post(new TextileWovenEvent(finished.id, finished.recipeId, total, finished.resultCount, 0,
                false, -1, -1, -1, finished.starter, finished.starter));
    }

    @Override
    protected void saveJobs(CompoundTag tag) {
        super.saveJobs(tag);
        tag.putBoolean("MixGrades", mixGrades);
        if (!lastRecipeId.isEmpty()) tag.putString("LastRecipe", lastRecipeId);
        tag.putByte("LastStyle", (byte) lastStyle.ordinal());
    }

    @Override
    protected void loadJobs(CompoundTag tag) {
        super.loadJobs(tag);
        mixGrades = tag.getBoolean("MixGrades");
        lastRecipeId = tag.getString("LastRecipe");
        lastStyle = com.otectus.immersivewool.minigame.HandsOnWeaving.WeaveStyle.byOrdinal(tag.getByte("LastStyle"));
    }

    @Override
    protected void writeStationVisual(CompoundTag tag) {
        ItemStack first = ItemStack.EMPTY;
        for (ItemStack stack : inputs()) {
            if (!stack.isEmpty()) {
                first = stack;
                break;
            }
        }
        if (job != null && !job.reserved.isEmpty()) first = job.reserved.get(0);
        if (!first.isEmpty()) tag.put("Yarn", first.copyWithCount(1).save(new CompoundTag()));

        ItemStack tool = items.getStackInSlot(Slots.LOOM_TOOL);
        if (!tool.isEmpty()) tag.put("Tool", tool.copyWithCount(1).save(new CompoundTag()));

        ItemStack outVis = ItemStack.EMPTY;
        if (job != null && !job.pendingOutput.isEmpty()) outVis = job.pendingOutput.get(0);
        else if (!items.getStackInSlot(Slots.LOOM_OUT_A).isEmpty()) outVis = items.getStackInSlot(Slots.LOOM_OUT_A);
        else if (!items.getStackInSlot(Slots.LOOM_OUT_B).isEmpty()) outVis = items.getStackInSlot(Slots.LOOM_OUT_B);
        if (!outVis.isEmpty()) tag.put("Out", outVis.copyWithCount(1).save(new CompoundTag()));

        boolean hasJob = job != null && job.operation.active();
        tag.putBoolean("HlActive", hasJob);
        int flags = (!tool.isEmpty() ? 64 : 0) | (hasReadyOutputs() ? 128 : 0);

        if (hasJob) {
            var sim = ensureLiveSim();
            if (sim != null) {
                if (sim.shedOpen()) flags |= 1;
                if (sim.rowHasLooseWeft()) flags |= 2;
                if (sim.hasShortPassGap()) flags |= 4;
                if (sim.usingAccentShuttle()) flags |= 8;
                if (sim.needsAccentSwap()) flags |= 16;
                if (sim.repeatActive()) flags |= 32;
                tag.putByte("HlStage", (byte) sim.stage());
                tag.putByte("HlStyle", (byte) sim.style().ordinal());
                tag.putShort("HlWarp", (short) sim.warpTension());
                tag.putByte("HlRowsTotal", (byte) sim.totalRows());
                tag.putByte("HlRowsPacked", (byte) sim.packedRows());
                tag.putShort("HlShuttle", (short) Math.round(sim.shuttleNorm() * 1000f));
                tag.putShort("HlBeater", (short) Math.round(sim.beaterPullNorm() * 1000f));
                tag.putShort("HlRowMin", (short) Math.round(sim.rowMinNorm() * 1000f));
                tag.putShort("HlRowMax", (short) Math.round(sim.rowMaxNorm() * 1000f));
                int mask = 0;
                for (int r = 0; r < com.otectus.immersivewool.minigame.HandsOnWeaving.MAX_TRACKED_ROWS; r++) {
                    if (sim.rowColor(r) != 0) mask |= (1 << r);
                }
                tag.putInt("HlRowMask", mask);
            }
        } else {
            tag.putByte("HlStyle", (byte) lastStyle.ordinal());
        }
        tag.putInt("HlFlags", flags);
        tag.putInt("HlMainColor", com.otectus.immersivewool.station.LoomStationLogic.mainColorRgb(this));
        tag.putInt("HlAccentColor", com.otectus.immersivewool.station.LoomStationLogic.accentColorRgb(this));
    }

    @Override
    protected void readStationVisual(CompoundTag tag) {
        clientYarn = tag.contains("Yarn") ? ItemStack.of(tag.getCompound("Yarn")) : ItemStack.EMPTY;
        clientToolStack = tag.contains("Tool") ? ItemStack.of(tag.getCompound("Tool")) : ItemStack.EMPTY;
        clientOutStack = tag.contains("Out") ? ItemStack.of(tag.getCompound("Out")) : ItemStack.EMPTY;
        hlActive = tag.getBoolean("HlActive");
        hlStage = tag.getByte("HlStage");
        hlStyle = tag.getByte("HlStyle");
        hlFlags = tag.getInt("HlFlags");
        hlMainColor = tag.contains("HlMainColor") ? tag.getInt("HlMainColor") : 0xECE5D8;
        hlAccentColor = tag.contains("HlAccentColor") ? tag.getInt("HlAccentColor") : 0xF5EFE4;
        if (hlActive) {
            hlWarp = tag.getShort("HlWarp");
            hlRowsTotal = Math.max(1, tag.getByte("HlRowsTotal"));
            hlRowsPacked = tag.getByte("HlRowsPacked");
            hlShuttle = tag.getShort("HlShuttle");
            hlBeater = tag.getShort("HlBeater");
            hlRowMin = tag.getShort("HlRowMin");
            hlRowMax = tag.getShort("HlRowMax");
            hlRowMask = tag.getInt("HlRowMask");
        } else {
            hlWarp = 0;
            hlRowsPacked = 0;
            hlShuttle = 0;
            hlBeater = 0;
            hlRowMin = 0;
            hlRowMax = 0;
            hlRowMask = 0;
        }
    }

    public ItemStack clientYarn() {
        return clientYarn;
    }

    public ItemStack clientToolStack() {
        return clientToolStack;
    }

    public ItemStack clientOutStack() {
        return clientOutStack;
    }

    public boolean hlActive() {
        return hlActive;
    }

    public int hlStage() {
        return hlStage;
    }

    public int hlStyle() {
        return hlStyle;
    }

    public int hlWarp() {
        return hlWarp;
    }

    public int hlRowsTotal() {
        return hlRowsTotal;
    }

    public int hlRowsPacked() {
        return hlRowsPacked;
    }

    public float hlShuttleNorm() {
        return hlShuttle / 1000f;
    }

    public float hlBeaterNorm() {
        return hlBeater / 1000f;
    }

    public boolean hlShedOpen() {
        return (hlFlags & 1) != 0;
    }

    public boolean hlHasLooseWeft() {
        return (hlFlags & 2) != 0;
    }

    public boolean hlShortGap() {
        return (hlFlags & 4) != 0;
    }

    public boolean hlUsingAccent() {
        return (hlFlags & 8) != 0;
    }

    public boolean hlNeedsSwap() {
        return (hlFlags & 16) != 0;
    }

    public boolean hlRepeatActive() {
        return (hlFlags & 32) != 0;
    }

    public boolean hlHasShuttleTool() {
        return (hlFlags & 64) != 0;
    }

    public boolean hlHasOutput() {
        return (hlFlags & 128) != 0;
    }

    public float hlRowMinNorm() {
        return hlRowMin / 1000f;
    }

    public float hlRowMaxNorm() {
        return hlRowMax / 1000f;
    }

    public boolean hlRowIsAccent(int row) {
        return row >= 0 && row < 31 && (hlRowMask & (1 << row)) != 0;
    }

    public int hlMainColor() {
        return hlMainColor;
    }

    public int hlAccentColor() {
        return hlAccentColor;
    }

    public boolean weavingVisual() {
        return (view != null && (view.state() == JobState.RUNNING || view.state() == JobState.COUNT_IN)) || hlActive;
    }

    @Override
    protected boolean quickInsertAccepts(int slot, ItemStack stack) {
        if (level == null || slotLocked(slot)) return false;
        if (slot == Slots.LOOM_TOOL) return stack.is(ModTags.WEAVING_TOOLS);
        return RecipeIndex.get(level).weaving(stack.getItem()) != null;
    }

    @Override
    protected int[] quickInsertSlots() {
        return new int[]{Slots.LOOM_TOOL, 0, 1, 2, 3};
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.immersive_wool.weavers_loom");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new WeaversLoomMenu(id, inventory, this);
    }
}
