package com.otectus.immersivewool.menu;

import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.registry.ModMenus;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraftforge.items.IItemHandler;

/**
 * Spinning Wheel screen authority. Data: 0 job state+1, 1 operation+1, 2 progress per-mille, 3 mode (0 spin,
 * 1 unravel, 2 sort), 4 flags, 5 scored work started, 6 ticks remaining, 7 output owed.
 */
public class SpinningWheelMenu extends StationMenu {
    public static final int INPUT_X = 14, INPUT_Y = 40, TOOL_X = 14, TOOL_Y = 72, OUT_X = 78, OUT_Y = 40;

    private final SpinningWheelBlockEntity wheel;

    public SpinningWheelMenu(int id, Inventory inventory, SpinningWheelBlockEntity wheel) {
        this(id, inventory, wheel, wheel.items(), wheel.data());
    }

    private SpinningWheelMenu(int id, Inventory inventory, SpinningWheelBlockEntity wheel, IItemHandler handler, ContainerData data) {
        super(ModMenus.SPINNING_WHEEL.get(), id, inventory, wheel, handler, data);
        this.wheel = wheel;
    }

    public static SpinningWheelMenu client(int id, Inventory inventory, FriendlyByteBuf buf) {
        SpinningWheelBlockEntity wheel = clientStation(inventory, buf, SpinningWheelBlockEntity.class);
        return new SpinningWheelMenu(id, inventory, wheel, clientMirror(Slots.WHEEL_SIZE), clientData());
    }

    @Override
    protected void addStationSlots(IItemHandler handler) {
        addSlot(new StationSlot(handler, Slots.WHEEL_INPUT, INPUT_X, INPUT_Y, false));
        addSlot(new StationSlot(handler, Slots.WHEEL_TOOL, TOOL_X, TOOL_Y, false));
        addSlot(new StationSlot(handler, Slots.WHEEL_OUT_A, OUT_X, OUT_Y, true));
        addSlot(new StationSlot(handler, Slots.WHEEL_OUT_B, OUT_X, OUT_Y + 26, true));
    }

    @Override
    public boolean slotLocked(int stationSlot) {
        return stationSlot == Slots.WHEEL_TOOL && value(0) != 0;
    }

    @Override
    protected void handleAction(ServerPlayer player, StationAction action) {
        wheel.handleAction(player, action);
    }

    public SpinningWheelBlockEntity wheel() {
        return wheel;
    }

    public int mode() {
        return value(3);
    }
}
