package com.otectus.immersivewool.menu;

import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.registry.ModMenus;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraftforge.items.IItemHandler;

/**
 * Drying Rack screen authority. Data: 0-3 lane state, 4 flags, 5 drying rate per-mille, 6 environment reason,
 * 7-10 lane progress per-mille, 11-14 lane settle ticks remaining.
 */
public class DryingRackMenu extends StationMenu {
    public static final int LANE_X = 18, LANE_Y = 41, LANE_STEP = 20;

    private final DryingRackBlockEntity rack;

    public DryingRackMenu(int id, Inventory inventory, DryingRackBlockEntity rack) {
        this(id, inventory, rack, rack.items(), rack.data());
    }

    private DryingRackMenu(int id, Inventory inventory, DryingRackBlockEntity rack, IItemHandler handler, ContainerData data) {
        super(ModMenus.DRYING_RACK.get(), id, inventory, rack, handler, data);
        this.rack = rack;
    }

    public static DryingRackMenu client(int id, Inventory inventory, FriendlyByteBuf buf) {
        DryingRackBlockEntity rack = clientStation(inventory, buf, DryingRackBlockEntity.class);
        return new DryingRackMenu(id, inventory, rack, clientMirror(Slots.RACK_LANES), clientData());
    }

    @Override
    protected void addStationSlots(IItemHandler handler) {
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            addSlot(new StationSlot(handler, lane, LANE_X, LANE_Y + lane * LANE_STEP, false));
        }
    }

    public int laneState(int lane) {
        return value(lane);
    }

    @Override
    public boolean slotLocked(int lane) {
        int state = laneState(lane);
        return state == DryingRackBlockEntity.LANE_DRYING || state == DryingRackBlockEntity.LANE_HELD || state == DryingRackBlockEntity.LANE_READY;
    }

    @Override
    protected void handleAction(ServerPlayer player, StationAction action) {
        rack.handleAction(player, action);
    }

    public DryingRackBlockEntity rack() {
        return rack;
    }
}
