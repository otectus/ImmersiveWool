package com.otectus.immersivewool.blockentity;

import com.otectus.immersivewool.advancement.ModTriggers;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.OutputSpace;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Reservation, delivery and tool-wear steps shared by the stations. All server-thread, all exact. */
public final class JobRunner {
    /**
     * Moves exactly what the plan names out of the public slots into a new ledger. The caller has just rebuilt the
     * plan from the live station, so every count is present.
     */
    public static TextileJob reserve(JobPlan plan, IItemHandlerModifiable items, @Nullable Player starter, int dataGeneration) {
        TextileJob job = new TextileJob();
        job.operation = plan.operation;
        job.state = plan.operation.active() ? JobState.COUNT_IN : JobState.RUNNING;
        job.recipeId = plan.recipe == null ? null : plan.recipe.getId();
        job.dataGeneration = dataGeneration;
        for (int slot = 0; slot < plan.takes.length; slot++) {
            int count = plan.takes[slot];
            if (count <= 0) continue;
            ItemStack stack = items.getStackInSlot(slot).copy();
            ItemStack part = stack.split(count);
            items.setStackInSlot(slot, stack);
            addMerged(job.reserved, part);
        }
        if (plan.toolSlot >= 0) {
            job.tool = items.getStackInSlot(plan.toolSlot).copy();
            items.setStackInSlot(plan.toolSlot, ItemStack.EMPTY);
            job.nominalWear = plan.wear;
        }
        job.water = plan.water;
        job.dyeCount = plan.dye;
        job.units = plan.units;
        job.color = plan.color;
        job.resultTemplate = plan.resultTemplate.copy();
        job.resultCount = plan.resultCount;
        job.maxBonus = plan.maxBonus;
        job.bonusPercent = plan.bonusPercent;
        job.durationTicks = plan.duration;
        job.requiredMilliWork = plan.requiredWork;
        job.yarnWeightedSum = plan.yarnWeighted;
        job.yarnTotal = plan.yarnTotal;
        job.approximateImport = plan.approximate;
        if (plan.spinning != null) job.params = plan.spinning.toArray();
        if (plan.weaving != null) job.params = plan.weaving.toArray();
        if (starter != null) {
            job.starter = starter.getUUID();
            job.starterName = starter.getGameProfile().getName();
        }
        return job;
    }

    private static void addMerged(List<ItemStack> stacks, ItemStack part) {
        for (ItemStack existing : stacks) {
            if (ItemStack.isSameItemSameTags(existing, part) && existing.getCount() + part.getCount() <= existing.getMaxStackSize()) {
                existing.grow(part.getCount());
                return;
            }
        }
        stacks.add(part);
    }

    /**
     * Delivers output into the output slots. What does not fit stays owned by the job as pending output (state READY);
     * it is never ejected or deleted, and delivery never charges anything again. Returns true if fully delivered.
     */
    public static boolean deliver(TextileJob job, IItemHandlerModifiable items, int[] outputSlots, List<ItemStack> output) {
        List<ItemStack> remainder = OutputSpace.insert(items, outputSlots, output);
        job.pendingOutput.clear();
        job.pendingOutput.addAll(remainder);
        if (!remainder.isEmpty()) job.state = JobState.READY;
        return remainder.isEmpty();
    }

    /** Retries pending delivery; true when nothing is owed any more. */
    public static boolean retryDelivery(TextileJob job, IItemHandlerModifiable items, int[] outputSlots) {
        if (job.pendingOutput.isEmpty()) return true;
        List<ItemStack> pending = new ArrayList<>(job.pendingOutput);
        return deliver(job, items, outputSlots, pending);
    }

    /**
     * Applies the job's nominal wear to its reserved tool through {@link ItemStack#hurt} (Unbreaking applies) after the
     * output is committed, and returns the tool (empty if it broke). The final point never costs the batch.
     */
    public static ItemStack wearTool(TextileJob job, ServerLevel level, @Nullable ServerPlayer player, net.minecraft.core.BlockPos pos) {
        ItemStack tool = job.tool;
        job.tool = ItemStack.EMPTY;
        if (tool.isEmpty() || job.nominalWear <= 0 || !tool.isDamageableItem()) return tool;
        if (tool.hurt(job.nominalWear, level.getRandom(), player)) {
            level.playSound(null, pos, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.8F, 0.9F);
            return ItemStack.EMPTY;
        }
        return tool;
    }

    /** Returns a tool to its slot, or keeps it owed by the job if the slot is somehow occupied. */
    public static void returnTool(TextileJob job, ItemStack tool, IItemHandlerModifiable items, int toolSlot) {
        if (tool.isEmpty()) return;
        if (items.getStackInSlot(toolSlot).isEmpty()) {
            items.setStackInSlot(toolSlot, tool);
        } else {
            job.pendingOutput.add(tool);
            job.state = JobState.READY;
        }
    }

    public static void finishedCue(Level level, net.minecraft.core.BlockPos pos) {
        level.playSound(null, pos, ModSounds.FINISHED.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
    }

    /** The starter, if online, for milestone feedback. */
    @Nullable
    public static ServerPlayer onlinePlayer(ServerLevel level, @Nullable UUID id) {
        return id == null ? null : level.getServer().getPlayerList().getPlayer(id);
    }

    public static void milestone(@Nullable ServerPlayer player, String name) {
        if (player != null) ModTriggers.MILESTONE.trigger(player, name);
    }

    public static int dataGeneration() {
        return WoolData.server().generation();
    }

    private JobRunner() {}
}
