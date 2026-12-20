package com.otectus.immersivewool.blockentity;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;

import java.util.function.BiPredicate;
import java.util.function.IntPredicate;

/**
 * One automation face of a station: a fixed list of exposed slots with insert and extract rules. Simulated operations
 * are side-effect-free (they delegate to the backing handler's simulate path). Reserved ledger stacks are never
 * slots, so no face can reach them.
 */
public final class FacadeHandler implements IItemHandler {
    private final IItemHandler backing;
    private final int[] slots;
    private final BiPredicate<Integer, ItemStack> canInsert;
    private final IntPredicate canExtract;

    public FacadeHandler(IItemHandler backing, int[] slots, BiPredicate<Integer, ItemStack> canInsert, IntPredicate canExtract) {
        this.backing = backing;
        this.slots = slots;
        this.canInsert = canInsert;
        this.canExtract = canExtract;
    }

    public static FacadeHandler insertOnly(IItemHandler backing, int[] slots, BiPredicate<Integer, ItemStack> canInsert) {
        return new FacadeHandler(backing, slots, canInsert, slot -> false);
    }

    public static FacadeHandler extractOnly(IItemHandler backing, int[] slots, IntPredicate canExtract) {
        return new FacadeHandler(backing, slots, (slot, stack) -> false, canExtract);
    }

    @Override
    public int getSlots() {
        return slots.length;
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        return slot < 0 || slot >= slots.length ? ItemStack.EMPTY : backing.getStackInSlot(slots[slot]);
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        if (slot < 0 || slot >= slots.length || stack.isEmpty() || !canInsert.test(slots[slot], stack)) return stack;
        return backing.insertItem(slots[slot], stack, simulate);
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot < 0 || slot >= slots.length || amount <= 0 || !canExtract.test(slots[slot])) return ItemStack.EMPTY;
        return backing.extractItem(slots[slot], amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return slot < 0 || slot >= slots.length ? 0 : backing.getSlotLimit(slots[slot]);
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return slot >= 0 && slot < slots.length && canInsert.test(slots[slot], stack) && backing.isItemValid(slots[slot], stack);
    }
}
