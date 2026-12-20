package com.otectus.immersivewool.blockentity;

import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.minigame.SimMath;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The part of a job that clients may see (renderers, screens, Jade): operation, state, colour, quantity, coarse
 * progress, controller name and blocked/recovery reason. Never the ledger itself.
 */
public record JobView(Operation operation, JobState state, ItemStack result, int resultCount, int units,
                      int progressPermille, @Nullable DyeColor color, String controller, boolean shared,
                      String heldReason, String starter) {
    public static JobView of(TextileJob job, String controller) {
        int progress = job.operation.active() ? 0 : job.passiveProgress() * 1000 / SimMath.ONE;
        boolean shared = job.finisher != null && job.starter != null && !job.finisher.equals(job.starter);
        return new JobView(job.operation, job.state, job.resultTemplate, job.resultCount, job.units, progress, job.color,
                controller, shared, job.heldReason == null ? "" : job.heldReason, job.starterName);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putByte("Op", (byte) operation.ordinal());
        tag.putByte("State", (byte) state.ordinal());
        if (!result.isEmpty()) tag.put("Result", result.save(new CompoundTag()));
        tag.putShort("Count", (short) resultCount);
        tag.putByte("Units", (byte) units);
        tag.putShort("Progress", (short) progressPermille);
        if (color != null) tag.putByte("Color", (byte) color.getId());
        if (!controller.isEmpty()) tag.putString("Controller", controller);
        if (shared) tag.putBoolean("Shared", true);
        if (!heldReason.isEmpty()) tag.putString("Held", heldReason.length() > 120 ? heldReason.substring(0, 120) : heldReason);
        if (!starter.isEmpty()) tag.putString("Starter", starter);
        return tag;
    }

    @Nullable
    public static JobView load(CompoundTag tag) {
        int op = tag.getByte("Op");
        int state = tag.getByte("State");
        if (op < 0 || op >= Operation.values().length || state < 0 || state >= JobState.values().length) return null;
        return new JobView(Operation.values()[op], JobState.values()[state],
                tag.contains("Result") ? ItemStack.of(tag.getCompound("Result")) : ItemStack.EMPTY,
                tag.getShort("Count"), tag.getByte("Units"), tag.getShort("Progress"),
                tag.contains("Color") ? DyeColor.byId(tag.getByte("Color")) : null,
                tag.getString("Controller"), tag.getBoolean("Shared"), tag.getString("Held"), tag.getString("Starter"));
    }
}
