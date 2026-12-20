package com.otectus.immersivewool.station;

import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.WeavingParams;
import com.otectus.immersivewool.recipe.TextileRecipe;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything a Start would reserve and promise, computed without mutating anything. Screens build it from the menu's
 * synced slots to preview exact costs; the server rebuilds it from the station itself at Start and reserves exactly
 * what it says. A plan with a {@link #blocker} reserves nothing.
 */
public final class JobPlan {
    public final Operation operation;
    @Nullable public Notice blocker;
    @Nullable public Notice hint;
    @Nullable public Component headline;
    public final List<Component> costs = new ArrayList<>();
    public final List<Component> notes = new ArrayList<>();

    @Nullable public TextileRecipe recipe;
    /** Items to move from each station slot into the ledger (indexed by slot). */
    public int[] takes = new int[0];
    public int toolSlot = -1;
    public int wear;
    public int water;
    public int dye;
    public int units;
    public int duration;
    public long requiredWork;
    public ItemStack resultTemplate = ItemStack.EMPTY;
    public int resultCount;
    public int maxBonus;
    public int bonusPercent;
    public long yarnWeighted;
    public int yarnTotal;
    public boolean approximate;
    @Nullable public DyeColor color;
    @Nullable public SpinningParams spinning;
    @Nullable public WeavingParams weaving;

    public JobPlan(Operation operation) {
        this.operation = operation;
    }

    public boolean ready() {
        return blocker == null;
    }

    JobPlan block(String key, Object... args) {
        if (blocker == null) blocker = Notice.of(key, args);
        return this;
    }
}
