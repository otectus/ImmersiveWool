package com.otectus.immersivewool.blockentity;

import com.otectus.immersivewool.api.WoolSpunEvent;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.StationKind;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.menu.SpinningWheelMenu;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.recipe.ImportResolver;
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

import java.util.List;

/**
 * Spinning Wheel (spec 7 and 9): the scored carding-and-spinning session, the unscored lossy Unravel operation and,
 * for verified imports, sorting crumbled external wool into Raw Fleece.
 */
public class SpinningWheelBlockEntity extends ActiveStationBlockEntity {
    public static final int MODE_SPIN = 0;
    public static final int MODE_UNRAVEL = 1;
    public static final int MODE_SORT = 2;

    private int mode = MODE_SPIN;
    @Nullable
    private com.otectus.immersivewool.minigame.HandsOnSpinning liveSim;
    private long lastStepTick = Long.MIN_VALUE;

    // Client-synced hands-on visual state
    private boolean hsActive;
    private int hsStage;
    private final int[] hsClumps = new int[com.otectus.immersivewool.minigame.HandsOnSpinning.CLUMP_COUNT];
    private int hsSpeed;
    private int hsAngle;
    private int hsBobbin;
    private int hsDistaff;
    private int hsDraw = 420;
    private int hsSlack;
    private int hsStrain;
    private int hsTwist;
    private int hsFlags;
    private int hsColor = 0xEAE4D6;
    private ItemStack clientInput = ItemStack.EMPTY;
    private ItemStack clientTool = ItemStack.EMPTY;
    private ItemStack clientOutput = ItemStack.EMPTY;

    public SpinningWheelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPINNING_WHEEL.get(), pos, state, Slots.WHEEL_SIZE);
    }

    @Override
    public StationKind kind() {
        return StationKind.SPINNING_WHEEL;
    }

    @Override
    protected int mode() {
        return mode;
    }

    @Override
    protected int toolSlot() {
        return Slots.WHEEL_TOOL;
    }

    @Override
    protected int[] outputSlots() {
        return Slots.WHEEL_OUTPUTS;
    }

    @Override
    public JobPlan plan() {
        List<ItemStack> outputs = List.of(items.getStackInSlot(Slots.WHEEL_OUT_A), items.getStackInSlot(Slots.WHEEL_OUT_B));
        ItemStack input = items.getStackInSlot(Slots.WHEEL_INPUT);
        ItemStack tool = items.getStackInSlot(Slots.WHEEL_TOOL);
        return switch (mode) {
            case MODE_UNRAVEL -> Planners.unravel(level, input, tool, outputs);
            case MODE_SORT -> Planners.sort(level, input, tool, outputs);
            default -> Planners.spin(level, input, tool, outputs);
        };
    }

    @Override
    public boolean acceptsFromPlayer(int slot, ItemStack stack) {
        if (level == null || slotLocked(slot)) return false;
        if (slot == Slots.WHEEL_TOOL) return stack.is(ModTags.CARDING_TOOLS);
        if (slot == Slots.WHEEL_INPUT) {
            return stack.getItem() instanceof MaterialItem || ImportResolver.resolve(stack, level.isClientSide()) != null
                    || RecipeIndex.get(level).unraveling(stack.getItem()) != null;
        }
        return false;
    }

    /** Hoppers: idle valid fleece or explicit unravel inputs on top, carders on the sides while idle. */
    private boolean automationAccepts(int slot, ItemStack stack) {
        if (level == null || job != null) return false;
        if (slot == Slots.WHEEL_TOOL) return stack.is(ModTags.CARDING_TOOLS);
        if (mode == MODE_UNRAVEL) return RecipeIndex.get(level).unraveling(stack.getItem()) != null;
        if (mode == MODE_SORT) return ImportResolver.resolve(stack, false) != null;
        return ImportResolver.stageOf(stack, false) == Stage.CLEAN;
    }

    @Override
    protected IItemHandler automationHandler(@Nullable Direction side) {
        if (side == Direction.UP) return FacadeHandler.insertOnly(items, new int[]{Slots.WHEEL_INPUT}, this::automationAccepts);
        if (side == Direction.DOWN) return FacadeHandler.extractOnly(items, Slots.WHEEL_OUTPUTS, slot -> true);
        return FacadeHandler.insertOnly(items, new int[]{Slots.WHEEL_TOOL}, this::automationAccepts);
    }

    @Override
    protected boolean autoStartAllowed() {
        return mode == MODE_UNRAVEL && EffectiveSettings.server().unraveling();
    }

    @Override
    protected void stationAction(ServerPlayer player, StationAction action) {
        if (job != null) return;
        int next = switch (action) {
            case MODE_SPIN -> MODE_SPIN;
            case MODE_UNRAVEL -> MODE_UNRAVEL;
            case MODE_SORT -> MODE_SORT;
            default -> -1;
        };
        if (next >= 0 && next != mode) {
            mode = next;
            changedState();
        }
    }

    @Override
    protected ActiveOutcome activeOutcome(TextileJob job, int score) {
        YarnGrade grade = job.gradeResult ? YarnGrade.fromScore(score) : null;
        ItemStack template = job.resultTemplate.copy();
        if (grade != null) YarnData.withGrade(template, grade);
        job.resultTemplate = template;
        job.score = score;
        List<ItemStack> output = job.guaranteedStacks(0);
        SessionResult result = new SessionResult(SessionResult.SPINNING, score, grade == null ? -1 : grade.ordinal(),
                -1, -1, -1, job.resultCount, 0, 0);
        return new ActiveOutcome(output, result, "spin", grade == YarnGrade.MASTERWORK ? "masterwork_yarn" : null);
    }

    @Override
    protected void postEvent(TextileJob job, ActiveOutcome outcome) {
        ItemStack total = job.resultTemplate.copy();
        total.setCount(job.resultCount);
        YarnGrade grade = job.gradeResult ? YarnGrade.fromScore(job.score) : null;
        MinecraftForge.EVENT_BUS.post(new WoolSpunEvent(job.id, job.recipeId, job.units, total, job.score, grade, job.starter, job.finisher));
    }

    @Override
    protected void saveJobs(CompoundTag tag) {
        super.saveJobs(tag);
        tag.putInt("Mode", mode);
    }

    @Override
    protected void loadJobs(CompoundTag tag) {
        super.loadJobs(tag);
        int saved = tag.getInt("Mode");
        mode = saved == MODE_UNRAVEL || saved == MODE_SORT ? saved : MODE_SPIN;
    }

    public int modeValue() {
        return mode;
    }

    public net.minecraftforge.items.IItemHandlerModifiable inventory() {
        return items;
    }

    public boolean hasReadyOutputs() {
        if (level != null && level.isClientSide) {
            JobView v = view();
            return hsHasOutput() || !clientOutput.isEmpty() || (v != null && v.state() == JobState.READY);
        }
        if (job != null && job.state == JobState.READY && !job.pendingOutput.isEmpty()) return true;
        for (int s : outputSlots()) {
            if (!items.getStackInSlot(s).isEmpty()) return true;
        }
        return false;
    }

    @Nullable
    public com.otectus.immersivewool.minigame.HandsOnSpinning ensureLiveSim() {
        if (job == null || !job.operation.active()) {
            liveSim = null;
            return null;
        }
        if (job.state == JobState.SEALED || job.state == JobState.COUNT_IN) {
            job.state = JobState.RUNNING;
        }
        if (liveSim == null) {
            liveSim = com.otectus.immersivewool.minigame.HandsOnSpinning.loadState(job.simState, job.units);
        }
        return liveSim;
    }

    public void setLiveSim(@Nullable com.otectus.immersivewool.minigame.HandsOnSpinning sim) {
        this.liveSim = sim;
    }

    public void clearLiveSim() {
        this.liveSim = null;
    }

    public void noteStepTick() {
        if (level != null) lastStepTick = level.getGameTime();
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
        if (liveSim != null && liveSim.wheelSpeed() > 0 && job != null && level != null
                && !com.otectus.immersivewool.session.SessionManager.isControlled(this)) {
            if (level.getGameTime() - lastStepTick >= 3) {
                liveSim.step(1, liveSim.drawNorm(), false, 1f);
                job.simState = liveSim.saveState();
                if (liveSim.wheelSpeed() == 0 || level.getGameTime() % 2 == 0) {
                    setChanged();
                    flushVisual(liveSim.wheelSpeed() == 0);
                }
            }
        }
    }

    @Override
    public String defaultShotHint() {
        if (job != null && job.operation.active()) {
            var sim = com.otectus.immersivewool.minigame.HandsOnSpinning.loadState(job.simState, job.units);
            if (sim.stage() >= com.otectus.immersivewool.minigame.HandsOnSpinning.STAGE_CATCH_LEADER) {
                return "wheel_spin";
            }
        }
        return "wheel_card";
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
    }

    @Override
    public void onOperatorReleased(@Nullable ServerPlayer player, String reason) {
        if (job != null && job.operation.active() && !com.otectus.immersivewool.session.SessionManager.isControlled(this)) {
            if (liveSim != null) {
                liveSim.step(1, liveSim.drawNorm(), false, 1f);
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
        return com.otectus.immersivewool.station.WheelStationLogic.handle(this, player, cmd);
    }

    @Override
    protected void writeStationVisual(CompoundTag tag) {
        tag.putByte("Mode", (byte) mode);
        ItemStack input = items.getStackInSlot(Slots.WHEEL_INPUT);
        if (!input.isEmpty()) tag.put("Input", input.copyWithCount(1).save(new CompoundTag()));
        ItemStack tool = items.getStackInSlot(Slots.WHEEL_TOOL);
        if (!tool.isEmpty()) tag.put("Tool", tool.copyWithCount(1).save(new CompoundTag()));

        ItemStack outVis = ItemStack.EMPTY;
        if (job != null && !job.pendingOutput.isEmpty()) outVis = job.pendingOutput.get(0);
        else if (!items.getStackInSlot(Slots.WHEEL_OUT_A).isEmpty()) outVis = items.getStackInSlot(Slots.WHEEL_OUT_A);
        else if (!items.getStackInSlot(Slots.WHEEL_OUT_B).isEmpty()) outVis = items.getStackInSlot(Slots.WHEEL_OUT_B);
        if (!outVis.isEmpty()) tag.put("Out", outVis.copyWithCount(1).save(new CompoundTag()));

        boolean hasJob = job != null && job.operation.active();
        tag.putBoolean("HsActive", hasJob);
        int flags = (!tool.isEmpty() ? 4 : 0) | (hasReadyOutputs() ? 8 : 0);

        if (hasJob) {
            var sim = liveSim != null ? liveSim
                    : com.otectus.immersivewool.minigame.HandsOnSpinning.loadState(job.simState, job.units);
            if (sim.slippedEnd()) flags |= 1;
            if (sim.cardersHeld()) flags |= 2;
            if (job.state == JobState.SEALED) flags |= 16;
            tag.putByte("HsStage", (byte) sim.stage());
            byte[] clumps = new byte[com.otectus.immersivewool.minigame.HandsOnSpinning.CLUMP_COUNT];
            for (int i = 0; i < clumps.length; i++) {
                clumps[i] = (byte) Math.max(0, Math.min(100, sim.clump(i) / 10));
            }
            tag.putByteArray("HsClumps", clumps);
            tag.putShort("HsSpeed", (short) sim.wheelSpeed());
            tag.putShort("HsAngle", (short) sim.wheelAngleTenthDeg());
            tag.putShort("HsBobbin", (short) Math.round(sim.bobbinFillRatio() * 1000f));
            tag.putShort("HsDistaff", (short) Math.round(sim.distaffFillRatio() * 1000f));
            tag.putShort("HsDraw", (short) Math.round(sim.drawNorm() * 1000f));
            tag.putShort("HsSlack", (short) sim.slackBow());
            tag.putShort("HsStrain", (short) sim.strain());
            tag.putShort("HsTwist", (short) sim.twistPoint());
            tag.putInt("HsColor", com.otectus.immersivewool.station.WheelStationLogic.colorRgb(job));
        } else {
            tag.putByte("HsStage", (byte) 0);
            int preColor = 0xEAE4D6;
            if (!input.isEmpty() && level != null) {
                if (input.getItem() instanceof MaterialItem mat) {
                    preColor = com.otectus.immersivewool.station.WheelStationLogic.colorRgb(mat.color());
                } else {
                    var resolved = ImportResolver.resolve(input, false);
                    if (resolved != null && resolved.usable()) preColor = resolved.rgb();
                }
            }
            tag.putInt("HsColor", preColor);
        }
        tag.putByte("HsFlags", (byte) flags);
    }

    @Override
    protected void readStationVisual(CompoundTag tag) {
        mode = tag.getByte("Mode");
        clientInput = tag.contains("Input") ? ItemStack.of(tag.getCompound("Input")) : ItemStack.EMPTY;
        clientTool = tag.contains("Tool") ? ItemStack.of(tag.getCompound("Tool")) : ItemStack.EMPTY;
        clientOutput = tag.contains("Out") ? ItemStack.of(tag.getCompound("Out")) : ItemStack.EMPTY;
        hsActive = tag.getBoolean("HsActive");
        hsStage = tag.getByte("HsStage");
        hsFlags = tag.getByte("HsFlags") & 0xFF;
        hsColor = tag.contains("HsColor") ? tag.getInt("HsColor") : 0xEAE4D6;
        if (hsActive) {
            byte[] clumps = tag.getByteArray("HsClumps");
            for (int i = 0; i < hsClumps.length; i++) {
                hsClumps[i] = i < clumps.length ? (clumps[i] & 0xFF) * 10 : 0;
            }
            hsSpeed = tag.getShort("HsSpeed");
            hsAngle = tag.getShort("HsAngle");
            hsBobbin = tag.getShort("HsBobbin");
            hsDistaff = tag.getShort("HsDistaff");
            hsDraw = tag.getShort("HsDraw");
            hsSlack = tag.getShort("HsSlack");
            hsStrain = tag.getShort("HsStrain");
            hsTwist = tag.getShort("HsTwist");
        } else {
            java.util.Arrays.fill(hsClumps, 0);
            hsSpeed = 0;
            hsBobbin = 0;
            hsDistaff = 0;
            hsSlack = 0;
            hsStrain = 0;
        }
    }

    public ItemStack clientInput() {
        return clientInput;
    }

    public ItemStack clientTool() {
        return clientTool;
    }

    public ItemStack clientOutput() {
        return clientOutput;
    }

    public boolean hsActive() {
        return hsActive;
    }

    public int hsStage() {
        return hsStage;
    }

    public int hsClump(int idx) {
        return hsClumps[Math.max(0, Math.min(hsClumps.length - 1, idx))];
    }

    public int hsSpeed() {
        return hsSpeed;
    }

    public int hsAngleTenthDeg() {
        return hsAngle;
    }

    public float hsBobbinFill() {
        return hsBobbin / 1000f;
    }

    public float hsDistaffFill() {
        return hsDistaff / 1000f;
    }

    public float hsDrawNorm() {
        return hsDraw / 1000f;
    }

    public int hsSlack() {
        return hsSlack;
    }

    public int hsStrain() {
        return hsStrain;
    }

    public int hsTwist() {
        return hsTwist;
    }

    public boolean hsSlipped() {
        return (hsFlags & 1) != 0;
    }

    public boolean hsCardersHeld() {
        return (hsFlags & 2) != 0;
    }

    public boolean hsHasCarders() {
        return (hsFlags & 4) != 0;
    }

    public boolean hsHasOutput() {
        return (hsFlags & 8) != 0;
    }

    public int hsColor() {
        return hsColor;
    }

    public boolean spinningVisual() {
        return (view != null && (view.state() == JobState.RUNNING || view.state() == JobState.COUNT_IN)) || hsSpeed > 15;
    }

    @Override
    protected boolean quickInsertAccepts(int slot, ItemStack stack) {
        if (level == null || slotLocked(slot)) return false;
        if (slot == Slots.WHEEL_TOOL) return stack.is(ModTags.CARDING_TOOLS);
        if (mode == MODE_UNRAVEL) return RecipeIndex.get(level).unraveling(stack.getItem()) != null;
        if (mode == MODE_SORT) return ImportResolver.resolve(stack, false) != null;
        return ImportResolver.stageOf(stack, false) == Stage.CLEAN;
    }

    @Override
    protected int[] quickInsertSlots() {
        return new int[]{Slots.WHEEL_TOOL, Slots.WHEEL_INPUT};
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.immersive_wool.spinning_wheel");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SpinningWheelMenu(id, inventory, this);
    }
}
