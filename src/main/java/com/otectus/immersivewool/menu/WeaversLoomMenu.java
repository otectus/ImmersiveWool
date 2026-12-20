package com.otectus.immersivewool.menu;

import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.registry.ModMenus;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraftforge.items.IItemHandler;

/**
 * Weaver's Loom screen authority. Data: 0 job state+1, 1 operation+1, 2 progress per-mille, 3 unused, 4 flags
 * (mix grades included), 5 scored work started, 6 ticks remaining, 7 output owed.
 */
public class WeaversLoomMenu extends StationMenu {
    public static final int INPUT_X = 10, INPUT_Y = 40, TOOL_X = 19, TOOL_Y = 94, OUT_X = 78, OUT_Y = 40;

    private final WeaversLoomBlockEntity loom;

    public WeaversLoomMenu(int id, Inventory inventory, WeaversLoomBlockEntity loom) {
        this(id, inventory, loom, loom.items(), loom.data());
    }

    private WeaversLoomMenu(int id, Inventory inventory, WeaversLoomBlockEntity loom, IItemHandler handler, ContainerData data) {
        super(ModMenus.WEAVERS_LOOM.get(), id, inventory, loom, handler, data);
        this.loom = loom;
    }

    public static WeaversLoomMenu client(int id, Inventory inventory, FriendlyByteBuf buf) {
        WeaversLoomBlockEntity loom = clientStation(inventory, buf, WeaversLoomBlockEntity.class);
        return new WeaversLoomMenu(id, inventory, loom, clientMirror(Slots.LOOM_SIZE), clientData());
    }

    @Override
    protected void addStationSlots(IItemHandler handler) {
        for (int i = 0; i < Slots.LOOM_INPUTS; i++) {
            addSlot(new StationSlot(handler, Slots.LOOM_INPUT_FIRST + i, INPUT_X + (i % 2) * 18, INPUT_Y + (i / 2) * 18, false));
        }
        addSlot(new StationSlot(handler, Slots.LOOM_TOOL, TOOL_X, TOOL_Y, false));
        addSlot(new StationSlot(handler, Slots.LOOM_OUT_A, OUT_X, OUT_Y, true));
        addSlot(new StationSlot(handler, Slots.LOOM_OUT_B, OUT_X, OUT_Y + 26, true));
    }

    @Override
    public boolean slotLocked(int stationSlot) {
        return stationSlot == Slots.LOOM_TOOL && value(0) != 0;
    }

    @Override
    protected void handleAction(ServerPlayer player, StationAction action) {
        loom.handleAction(player, action);
    }

    public WeaversLoomBlockEntity loom() {
        return loom;
    }

    public boolean mixGrades() {
        return (value(4) & com.otectus.immersivewool.blockentity.StationBlockEntity.FLAG_MIX_GRADES) != 0;
    }
}
