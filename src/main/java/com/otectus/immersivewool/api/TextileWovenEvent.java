package com.otectus.immersivewool.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.Event;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Posted on the Forge event bus once, on the server thread, after a weaving job has committed its output. Scored
 * (artisan) and fixed-yield weaving both post it; {@link #scored()} tells them apart and fixed jobs report no scores.
 * Never posted for practice, dyeing, unravelling, recovery or retries. Stack copies only. Not cancelable.
 */
public class TextileWovenEvent extends Event {
    private final UUID jobId;
    private final ResourceLocation recipeId;
    private final ItemStack output;
    private final int baseOutput;
    private final int bonusOutput;
    private final boolean scored;
    private final int yarnScore;
    private final int weavingScore;
    private final int craftsmanship;
    @Nullable private final UUID starter;
    @Nullable private final UUID finisher;

    public TextileWovenEvent(UUID jobId, ResourceLocation recipeId, ItemStack output, int baseOutput, int bonusOutput,
                             boolean scored, int yarnScore, int weavingScore, int craftsmanship,
                             @Nullable UUID starter, @Nullable UUID finisher) {
        this.jobId = jobId;
        this.recipeId = recipeId;
        this.output = output.copy();
        this.baseOutput = baseOutput;
        this.bonusOutput = bonusOutput;
        this.scored = scored;
        this.yarnScore = yarnScore;
        this.weavingScore = weavingScore;
        this.craftsmanship = craftsmanship;
        this.starter = starter;
        this.finisher = finisher;
    }

    public UUID jobId() {
        return jobId;
    }

    public ResourceLocation recipeId() {
        return recipeId;
    }

    /** A fresh copy of the finished wool (count = base + bonus). */
    public ItemStack output() {
        return output.copy();
    }

    public int baseOutput() {
        return baseOutput;
    }

    public int bonusOutput() {
        return bonusOutput;
    }

    /** True for the artisan weave-and-pack session; false for fixed-yield (string) weaving. */
    public boolean scored() {
        return scored;
    }

    /** Count-weighted representative yarn score S (scored jobs), else -1. */
    public int yarnScore() {
        return yarnScore;
    }

    /** Weaving score W (scored jobs), else -1. */
    public int weavingScore() {
        return weavingScore;
    }

    /** Final craftsmanship Q (scored jobs), else -1. */
    public int craftsmanship() {
        return craftsmanship;
    }

    @Nullable
    public UUID starter() {
        return starter;
    }

    @Nullable
    public UUID finisher() {
        return finisher;
    }

    public boolean practice() {
        return false;
    }
}
