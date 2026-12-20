package com.otectus.immersivewool.station;

import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.List;

/** Output-slot capacity checks and the one insertion path completions use (validity rules do not apply to it). */
public final class OutputSpace {
    /** How many of {@code template} fit into the given output slot contents. */
    public static int capacity(List<ItemStack> slots, ItemStack template, int slotLimit) {
        int total = 0;
        int max = Math.min(slotLimit, template.getMaxStackSize());
        for (ItemStack slot : slots) {
            if (slot.isEmpty()) total += max;
            else if (ItemStack.isSameItemSameTags(slot, template)) total += Math.max(0, max - slot.getCount());
        }
        return total;
    }

    /** Capacity for yarn whose grade is decided later: the smallest capacity over every grade. */
    public static int capacityAnyGrade(List<ItemStack> slots, ItemStack yarnTemplate, int slotLimit) {
        int min = Integer.MAX_VALUE;
        for (YarnGrade grade : YarnGrade.values()) {
            ItemStack graded = YarnData.withGrade(yarnTemplate.copy(), grade);
            min = Math.min(min, capacity(slots, graded, slotLimit));
        }
        return min;
    }

    /**
     * Inserts the stacks into the given slots (merging first, then empty slots). Returns what did not fit; the
     * caller keeps it owned by the job, so nothing is ejected or deleted.
     */
    public static List<ItemStack> insert(IItemHandlerModifiable handler, int[] slots, List<ItemStack> stacks) {
        List<ItemStack> remainder = new ArrayList<>();
        for (ItemStack original : stacks) {
            ItemStack stack = original.copy();
            for (int pass = 0; pass < 2 && !stack.isEmpty(); pass++) {
                for (int slot : slots) {
                    if (stack.isEmpty()) break;
                    ItemStack existing = handler.getStackInSlot(slot);
                    int max = Math.min(handler.getSlotLimit(slot), stack.getMaxStackSize());
                    if (pass == 0 && !existing.isEmpty() && ItemStack.isSameItemSameTags(existing, stack)) {
                        int move = Math.min(stack.getCount(), max - existing.getCount());
                        if (move > 0) {
                            ItemStack merged = existing.copy();
                            merged.grow(move);
                            handler.setStackInSlot(slot, merged);
                            stack.shrink(move);
                        }
                    } else if (pass == 1 && existing.isEmpty()) {
                        int move = Math.min(stack.getCount(), max);
                        ItemStack placed = stack.copy();
                        placed.setCount(move);
                        handler.setStackInSlot(slot, placed);
                        stack.shrink(move);
                    }
                }
            }
            if (!stack.isEmpty()) remainder.add(stack);
        }
        return remainder;
    }

    private OutputSpace() {}
}
