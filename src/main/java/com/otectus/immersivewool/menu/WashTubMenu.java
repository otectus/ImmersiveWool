package com.otectus.immersivewool.menu;

import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.registry.ModMenus;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraftforge.items.IItemHandler;

/**
 * Wash Tub screen authority. Data: 0 job state+1, 1 operation+1, 2 progress per-mille, 3 mode (0 wash, 1 dye),
 * 4 flags, 5 water mB, 6 ticks remaining, 7 output owed by a held result.
 */
public class WashTubMenu extends StationMenu {
    public static final int INPUT_X = 14, INPUT_Y = 40, DYE_X = 14, DYE_Y = 72, OUT_X = 78, OUT_Y = 40;

    private final WashTubBlockEntity tub;

    public WashTubMenu(int id, Inventory inventory, WashTubBlockEntity tub) {
        this(id, inventory, tub, tub.items(), tub.data());
    }

    private WashTubMenu(int id, Inventory inventory, WashTubBlockEntity tub, IItemHandler handler, ContainerData data) {
        super(ModMenus.WASH_TUB.get(), id, inventory, tub, handler, data);
        this.tub = tub;
    }

    public static WashTubMenu client(int id, Inventory inventory, FriendlyByteBuf buf) {
        WashTubBlockEntity tub = clientStation(inventory, buf, WashTubBlockEntity.class);
        return new WashTubMenu(id, inventory, tub, clientMirror(Slots.TUB_SIZE), clientData());
    }

    @Override
    protected void addStationSlots(IItemHandler handler) {
        addSlot(new StationSlot(handler, Slots.TUB_INPUT, INPUT_X, INPUT_Y, false));
        addSlot(new StationSlot(handler, Slots.TUB_DYE, DYE_X, DYE_Y, false));
        addSlot(new StationSlot(handler, Slots.TUB_OUT_A, OUT_X, OUT_Y, true));
        addSlot(new StationSlot(handler, Slots.TUB_OUT_B, OUT_X, OUT_Y + 26, true));
    }

    @Override
    public boolean slotLocked(int stationSlot) {
        return false;
    }

    @Override
    protected void handleAction(ServerPlayer player, StationAction action) {
        tub.handleAction(player, action);
    }

    public WashTubBlockEntity tub() {
        return tub;
    }

    public int water() {
        return value(5);
    }

    public int mode() {
        return value(3);
    }
}
