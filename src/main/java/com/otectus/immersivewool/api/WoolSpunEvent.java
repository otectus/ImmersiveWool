package com.otectus.immersivewool.api;

import com.otectus.immersivewool.material.YarnGrade;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.Event;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Posted on the Forge event bus once, on the server thread, after a productive spinning job has committed its output.
 * Never posted for practice, recovery installation, retries or duplicate finish requests. The stack is a copy:
 * listeners gain no ownership of inventory. Not cancelable.
 *
 * @param jobId       the job's ledger id (stable across seal, recovery and resume)
 * @param recipeId    the spinning recipe the job resolved at start
 * @param fleeceUnits fleece units spun
 * @param output      a copy of the yarn produced (count = total yarn, grade compound included)
 * @param score       exact spinning score 0..100
 * @param grade       the persisted grade, or null if the recipe's result is ungraded
 * @param starter     who started the job (may differ from the finisher on a shared batch)
 * @param finisher    who completed the session
 */
public class WoolSpunEvent extends Event {
    private final UUID jobId;
    private final ResourceLocation recipeId;
    private final int fleeceUnits;
    private final ItemStack output;
    private final int score;
    @Nullable private final YarnGrade grade;
    @Nullable private final UUID starter;
    @Nullable private final UUID finisher;

    public WoolSpunEvent(UUID jobId, ResourceLocation recipeId, int fleeceUnits, ItemStack output, int score,
                         @Nullable YarnGrade grade, @Nullable UUID starter, @Nullable UUID finisher) {
        this.jobId = jobId;
        this.recipeId = recipeId;
        this.fleeceUnits = fleeceUnits;
        this.output = output.copy();
        this.score = score;
        this.grade = grade;
        this.starter = starter;
        this.finisher = finisher;
    }

    public UUID jobId() {
        return jobId;
    }

    public ResourceLocation recipeId() {
        return recipeId;
    }

    public int fleeceUnits() {
        return fleeceUnits;
    }

    /** A fresh copy on every call. */
    public ItemStack output() {
        return output.copy();
    }

    public int score() {
        return score;
    }

    @Nullable
    public YarnGrade grade() {
        return grade;
    }

    @Nullable
    public UUID starter() {
        return starter;
    }

    @Nullable
    public UUID finisher() {
        return finisher;
    }

    /** Always false: practice emits no productive event. Present for listeners written against the documented shape. */
    public boolean practice() {
        return false;
    }
}
