package com.otectus.immersivewool.menu;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.session.SessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Inventory authority for a station screen. The server menu wraps the station's live inventory; the client menu wraps
 * a mirror filled by vanilla slot sync. Synced values come through {@link ContainerData} (full state at open, then
 * only changed values). Station slots are hidden while a skill session runs, and locked slots refuse moves, so no
 * shift-click or drag can touch a reservation.
 */
public abstract class StationMenu extends AbstractContainerMenu {
    public static final int PLAYER_INV_X = 69;
    public static final int PLAYER_INV_Y = 154;

    protected final StationBlockEntity station;
    protected final ContainerData data;
    protected final BlockPos pos;
    protected final int stationSlots;

    protected StationMenu(MenuType<?> type, int id, Inventory inventory, StationBlockEntity station, IItemHandler handler, ContainerData data) {
        super(type, id);
        this.station = station;
        this.data = data;
        this.pos = station.getBlockPos();
        addStationSlots(handler);
        this.stationSlots = slots.size();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, PLAYER_INV_X + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, PLAYER_INV_X + col * 18, PLAYER_INV_Y + 58));
        checkContainerDataCount(data, StationBlockEntity.DATA_COUNT);
        addDataSlots(data);
    }

    /** Client-side lookup of the station named by the open-screen buffer. */
    protected static <T extends StationBlockEntity> T clientStation(Inventory inventory, FriendlyByteBuf buf, Class<T> type) {
        BlockPos pos = buf.readBlockPos();
        BlockEntity be = inventory.player.level().getBlockEntity(pos);
        if (!type.isInstance(be)) throw new IllegalStateException("No " + type.getSimpleName() + " at " + pos);
        return type.cast(be);
    }

    protected static ContainerData clientData() {
        return new SimpleContainerData(StationBlockEntity.DATA_COUNT);
    }

    protected static IItemHandler clientMirror(int size) {
        return new ItemStackHandler(size);
    }

    protected abstract void addStationSlots(IItemHandler handler);

    /** True if a station slot is owned by a reservation right now (uses synced data, valid on both sides). */
    public abstract boolean slotLocked(int stationSlot);

    /** True while a skill session runs here: station slots are hidden so the session panel can use the space. */
    public boolean sessionView() {
        return (data.get(4) & StationBlockEntity.FLAG_SESSION) != 0;
    }

    public StationBlockEntity station() {
        return station;
    }

    public BlockPos pos() {
        return pos;
    }

    public int value(int index) {
        return data.get(index);
    }

    public int stationSlotCount() {
        return stationSlots;
    }

    @Override
    public boolean stillValid(Player player) {
        return !station.isRemoved() && player.level() == station.getLevel()
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || !stillValid(player)) return false;
        StationAction action = StationAction.byId(id);
        if (action == null) return false;
        handleAction(serverPlayer, action);
        return true;
    }

    protected abstract void handleAction(ServerPlayer player, StationAction action);

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer serverPlayer && SessionManager.controls(serverPlayer, station)) {
            SessionManager.sealPlayer(serverPlayer, "menu_closed");
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < stationSlots) {
            if (!moveItemStackTo(stack, stationSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            boolean moved = false;
            for (int i = 0; i < stationSlots && !stack.isEmpty(); i++) {
                Slot target = slots.get(i);
                if (target.isActive() && target.mayPlace(stack)) {
                    moved |= moveItemStackTo(stack, i, i + 1, false);
                }
            }
            if (!moved) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }

    /** A station slot: role-aware placement, locked while reserved, hidden during a session. */
    public class StationSlot extends SlotItemHandler {
        private final int stationIndex;
        private final boolean output;

        public StationSlot(IItemHandler handler, int stationIndex, int x, int y, boolean output) {
            super(handler, stationIndex, x, y);
            this.stationIndex = stationIndex;
            this.output = output;
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return !output && !slotLocked(stationIndex) && station.acceptsFromPlayer(stationIndex, stack);
        }

        @Override
        public boolean mayPickup(Player player) {
            return !slotLocked(stationIndex) && super.mayPickup(player);
        }

        @Override
        public boolean isActive() {
            return !sessionView();
        }

        public int stationIndex() {
            return stationIndex;
        }

        public boolean output() {
            return output;
        }
    }

    @Nullable
    public StationSlot stationSlot(int index) {
        return index < stationSlots && slots.get(index) instanceof StationSlot s ? s : null;
    }
}
