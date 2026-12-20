package com.otectus.immersivewool.job;

import com.otectus.immersivewool.minigame.SimMath;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A persisted job ledger (spec 12, "One owner for each material"). Reserving a job moves exact stacks out of the
 * public slots into {@link #reserved} and the tool into {@link #tool}; nothing is copied. The ledger stores the
 * resolved recipe, costs, outputs, seed, simulation state and scores, so neither a data reload nor a config edit can
 * change work in progress.
 *
 * <p>Loading never guesses: a newer schema, an unreadable field or an item that is not registered turns the job into
 * a {@link JobState#HELD} job whose original compound is kept verbatim in {@link #heldPayload} and re-read whenever
 * the station is asked to recover it.
 */
public final class TextileJob {
    public static final int SCHEMA = 1;
    public static final int MAX_RESERVED = 8;
    public static final int MAX_OUTPUT_STACKS = 4;
    private static final int MAX_INT_ARRAY = 64;

    public UUID id = UUID.randomUUID();
    public Operation operation = Operation.WASHING;
    public JobState state = JobState.RUNNING;
    @Nullable public ResourceLocation recipeId;
    public int dataGeneration;
    public final List<ItemStack> reserved = new ArrayList<>();
    public ItemStack tool = ItemStack.EMPTY;
    public int nominalWear;
    public int water;
    public int dyeCount;
    public int units;
    @Nullable public DyeColor color;
    /** Guaranteed output: the item (with any grade compound) and its total count. */
    public ItemStack resultTemplate = ItemStack.EMPTY;
    public int resultCount;
    /** Largest bonus this job can earn (reserved as output capacity at start). */
    public int maxBonus;
    public int bonusPercent;
    public boolean approximateImport;
    /** Spinning: the output receives the session's yarn grade. */
    public boolean gradeResult;

    // Passive progress
    public int durationTicks;
    public int progressTicks;
    public long requiredMilliWork;
    public long milliWork;

    // Active session snapshot
    public long seed;
    public int[] params = new int[0];
    public int[] simState = new int[0];
    public int assist = SimMath.ASSIST_NONE;
    public long yarnWeightedSum;
    public int yarnTotal;
    public boolean workStarted;

    // Results (set once at completion)
    public int score = -1;
    public int quality = -1;
    public int bonus;

    // Ownership and attribution
    @Nullable public UUID starter;
    public String starterName = "";
    @Nullable public UUID finisher;
    public String finisherName = "";
    public final List<ItemStack> pendingOutput = new ArrayList<>();

    // HELD
    @Nullable public String heldReason;
    @Nullable public CompoundTag heldPayload;

    public boolean isHeld() {
        return state == JobState.HELD;
    }

    /** Total output units including a granted bonus (weaving), for display. */
    public int totalOutput() {
        return resultCount + Math.max(0, bonus);
    }

    /** Passive progress fraction 0..ONE. */
    public int passiveProgress() {
        if (operation == Operation.DRYING) {
            return requiredMilliWork <= 0 ? 0 : (int) Math.min(SimMath.ONE, milliWork * SimMath.ONE / requiredMilliWork);
        }
        return durationTicks <= 0 ? 0 : (int) Math.min(SimMath.ONE, (long) progressTicks * SimMath.ONE / durationTicks);
    }

    /** A copy of the guaranteed output split into stack-sized pieces (grade compound included). */
    public List<ItemStack> guaranteedStacks(int extra) {
        List<ItemStack> stacks = new ArrayList<>();
        int remaining = resultCount + Math.max(0, extra);
        int max = resultTemplate.getMaxStackSize();
        while (remaining > 0 && !resultTemplate.isEmpty()) {
            int n = Math.min(max, remaining);
            ItemStack stack = resultTemplate.copy();
            stack.setCount(n);
            stacks.add(stack);
            remaining -= n;
        }
        return stacks;
    }

    // ------------------------------------------------------------------------------------------------- persistence

    public CompoundTag save() {
        if (state == JobState.HELD && heldPayload != null) {
            CompoundTag held = new CompoundTag();
            held.putInt("Schema", SCHEMA);
            held.putString("State", JobState.HELD.name());
            held.putString("HeldReason", heldReason == null ? "unknown" : heldReason);
            held.put("HeldPayload", heldPayload.copy());
            held.putUUID("Id", id);
            return held;
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("Schema", SCHEMA);
        tag.putUUID("Id", id);
        tag.putString("Operation", operation.name());
        tag.putString("State", state.name());
        if (recipeId != null) tag.putString("Recipe", recipeId.toString());
        tag.putInt("DataGeneration", dataGeneration);
        tag.put("Reserved", saveStacks(reserved));
        if (!tool.isEmpty()) tag.put("Tool", tool.save(new CompoundTag()));
        tag.putInt("Wear", nominalWear);
        tag.putInt("Water", water);
        tag.putInt("Dye", dyeCount);
        tag.putInt("Units", units);
        if (color != null) tag.putString("Color", color.getName());
        if (!resultTemplate.isEmpty()) tag.put("Result", resultTemplate.save(new CompoundTag()));
        tag.putInt("ResultCount", resultCount);
        tag.putInt("MaxBonus", maxBonus);
        tag.putInt("BonusPercent", bonusPercent);
        tag.putBoolean("Approximate", approximateImport);
        tag.putBoolean("GradeResult", gradeResult);
        tag.putInt("Duration", durationTicks);
        tag.putInt("Progress", progressTicks);
        tag.putLong("RequiredWork", requiredMilliWork);
        tag.putLong("Work", milliWork);
        tag.putLong("Seed", seed);
        tag.putIntArray("Params", params);
        tag.putIntArray("Sim", simState);
        tag.putInt("Assist", assist);
        tag.putLong("YarnWeighted", yarnWeightedSum);
        tag.putInt("YarnTotal", yarnTotal);
        tag.putBoolean("WorkStarted", workStarted);
        tag.putInt("Score", score);
        tag.putInt("Quality", quality);
        tag.putInt("Bonus", bonus);
        if (starter != null) tag.putUUID("Starter", starter);
        tag.putString("StarterName", starterName);
        if (finisher != null) tag.putUUID("Finisher", finisher);
        tag.putString("FinisherName", finisherName);
        tag.put("Pending", saveStacks(pendingOutput));
        return tag;
    }

    /** Reads a ledger. Never returns null and never drops data: anything it can not interpret becomes HELD. */
    public static TextileJob load(CompoundTag tag) {
        if (JobState.HELD.name().equals(tag.getString("State")) && tag.contains("HeldPayload", Tag.TAG_COMPOUND)) {
            // Try the original payload again: the missing item or schema may be back.
            CompoundTag payload = tag.getCompound("HeldPayload");
            TextileJob retry = load(payload);
            if (!retry.isHeld()) return retry;
            return held(payload, tag.contains("HeldReason") ? tag.getString("HeldReason") : retry.heldReason, tag);
        }
        int schema = tag.getInt("Schema");
        if (schema != SCHEMA) return held(tag, "schema " + schema + " is not supported by this version", tag);
        try {
            TextileJob job = new TextileJob();
            if (tag.hasUUID("Id")) job.id = tag.getUUID("Id");
            Operation op = Operation.byName(tag.getString("Operation"));
            if (op == null) return held(tag, "unknown operation " + tag.getString("Operation"), tag);
            job.operation = op;
            JobState state = parseState(tag.getString("State"));
            if (state == null || state == JobState.HELD) return held(tag, "unknown state " + tag.getString("State"), tag);
            job.state = state;
            if (tag.contains("Recipe")) job.recipeId = ResourceLocation.tryParse(tag.getString("Recipe"));
            job.dataGeneration = tag.getInt("DataGeneration");
            String missing = loadStacks(tag.getList("Reserved", Tag.TAG_COMPOUND), job.reserved, MAX_RESERVED);
            if (missing != null) return held(tag, "missing item " + missing, tag);
            if (tag.contains("Tool", Tag.TAG_COMPOUND)) {
                CompoundTag toolTag = tag.getCompound("Tool");
                String id = toolTag.getString("id");
                if (!itemExists(id)) return held(tag, "missing item " + id, tag);
                job.tool = ItemStack.of(toolTag);
            }
            job.nominalWear = bounded(tag.getInt("Wear"), 0, 64);
            job.water = bounded(tag.getInt("Water"), 0, 64_000);
            job.dyeCount = bounded(tag.getInt("Dye"), 0, 64);
            job.units = bounded(tag.getInt("Units"), 0, 64);
            if (tag.contains("Color")) job.color = DyeColor.byName(tag.getString("Color"), null);
            if (tag.contains("Result", Tag.TAG_COMPOUND)) {
                CompoundTag result = tag.getCompound("Result");
                String id = result.getString("id");
                if (!itemExists(id)) return held(tag, "missing item " + id, tag);
                job.resultTemplate = ItemStack.of(result);
            }
            job.resultCount = bounded(tag.getInt("ResultCount"), 0, 256);
            job.maxBonus = bounded(tag.getInt("MaxBonus"), 0, 64);
            job.bonusPercent = bounded(tag.getInt("BonusPercent"), 0, 25);
            job.approximateImport = tag.getBoolean("Approximate");
            job.gradeResult = tag.getBoolean("GradeResult");
            job.durationTicks = bounded(tag.getInt("Duration"), 0, 72_000);
            job.progressTicks = bounded(tag.getInt("Progress"), 0, 72_000);
            job.requiredMilliWork = Math.max(0, tag.getLong("RequiredWork"));
            job.milliWork = Math.max(0, tag.getLong("Work"));
            job.seed = tag.getLong("Seed");
            job.params = boundedArray(tag.getIntArray("Params"));
            job.simState = boundedArray(tag.getIntArray("Sim"));
            job.assist = SimMath.clampAssist(tag.contains("Assist") ? tag.getInt("Assist") : SimMath.ASSIST_NONE);
            job.yarnWeightedSum = Math.max(0, tag.getLong("YarnWeighted"));
            job.yarnTotal = bounded(tag.getInt("YarnTotal"), 0, 256);
            job.workStarted = tag.getBoolean("WorkStarted");
            job.score = bounded(tag.getInt("Score"), -1, 100);
            job.quality = bounded(tag.getInt("Quality"), -1, 100);
            job.bonus = bounded(tag.getInt("Bonus"), 0, 64);
            if (tag.hasUUID("Starter")) job.starter = tag.getUUID("Starter");
            job.starterName = limit(tag.getString("StarterName"));
            if (tag.hasUUID("Finisher")) job.finisher = tag.getUUID("Finisher");
            job.finisherName = limit(tag.getString("FinisherName"));
            missing = loadStacks(tag.getList("Pending", Tag.TAG_COMPOUND), job.pendingOutput, MAX_OUTPUT_STACKS * 2);
            if (missing != null) return held(tag, "missing item " + missing, tag);
            return job;
        } catch (RuntimeException e) {
            return held(tag, "unreadable ledger: " + e.getClass().getSimpleName(), tag);
        }
    }

    private static TextileJob held(CompoundTag payload, @Nullable String reason, CompoundTag outer) {
        TextileJob job = new TextileJob();
        job.state = JobState.HELD;
        job.heldPayload = payload.copy();
        job.heldReason = reason == null ? "unknown" : reason;
        if (outer.hasUUID("Id")) job.id = outer.getUUID("Id");
        Operation op = Operation.byName(payload.getString("Operation"));
        if (op != null) job.operation = op;
        return job;
    }

    @Nullable
    private static JobState parseState(String name) {
        for (JobState state : JobState.values()) {
            if (state.name().equals(name)) return state;
        }
        return null;
    }

    private static ListTag saveStacks(List<ItemStack> stacks) {
        ListTag list = new ListTag();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) list.add(stack.save(new CompoundTag()));
        }
        return list;
    }

    /** Loads stacks; returns the id of the first unregistered item instead of loading it as air. */
    @Nullable
    private static String loadStacks(ListTag list, List<ItemStack> into, int max) {
        if (list.size() > max) throw new IllegalArgumentException("too many stacks");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag stackTag = list.getCompound(i);
            String id = stackTag.getString("id");
            if (!itemExists(id)) return id;
            ItemStack stack = ItemStack.of(stackTag);
            if (!stack.isEmpty()) into.add(stack);
        }
        return null;
    }

    private static boolean itemExists(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key != null && ForgeRegistries.ITEMS.containsKey(key);
    }

    private static int bounded(int value, int min, int max) {
        if (value < min || value > max) throw new IllegalArgumentException("value out of range: " + value);
        return value;
    }

    private static int[] boundedArray(int[] array) {
        if (array.length > MAX_INT_ARRAY) throw new IllegalArgumentException("array too long");
        return array;
    }

    private static String limit(String name) {
        return name.length() > 64 ? name.substring(0, 64) : name;
    }

    public TextileJob copy() {
        return load(save());
    }
}
