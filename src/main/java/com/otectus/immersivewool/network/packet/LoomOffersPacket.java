package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server to focused loom operator: available weaving pattern offers, yarn needs,
 * remembered weave style, and live ingredient readiness counts.
 */
public record LoomOffersPacket(
        BlockPos pos,
        long instanceId,
        int selectedIndex,
        int weaveStyleOrdinal,
        boolean mixGrades,
        List<Offer> offers
) {
    public static final int MAX_OFFERS = 96;

    public record Offer(
            String recipeId,
            ItemStack output,
            ItemStack mainInput,
            ItemStack accentInput,
            int mainNeed,
            int accentNeed,
            int availableMain,
            int availableAccent
    ) {
        public boolean canCraft() {
            return availableMain >= mainNeed && (accentNeed <= 0 || availableAccent >= accentNeed);
        }
    }

    public static void encode(LoomOffersPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeLong(p.instanceId);
        buf.writeVarInt(p.selectedIndex);
        buf.writeVarInt(p.weaveStyleOrdinal);
        buf.writeBoolean(p.mixGrades);
        int count = Math.min(MAX_OFFERS, p.offers.size());
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Offer o = p.offers.get(i);
            buf.writeUtf(o.recipeId == null ? "" : o.recipeId, 96);
            buf.writeItem(o.output);
            buf.writeItem(o.mainInput);
            buf.writeItem(o.accentInput);
            buf.writeVarInt(o.mainNeed);
            buf.writeVarInt(o.accentNeed);
            buf.writeVarInt(o.availableMain);
            buf.writeVarInt(o.availableAccent);
        }
    }

    public static LoomOffersPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        long instanceId = buf.readLong();
        int selectedIndex = buf.readVarInt();
        int weaveStyleOrdinal = buf.readVarInt();
        boolean mixGrades = buf.readBoolean();
        int count = Math.max(0, Math.min(MAX_OFFERS, buf.readVarInt()));
        List<Offer> offers = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            offers.add(new Offer(
                    buf.readUtf(96),
                    buf.readItem(),
                    buf.readItem(),
                    buf.readItem(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            ));
        }
        return new LoomOffersPacket(pos, instanceId, selectedIndex, weaveStyleOrdinal, mixGrades, offers);
    }

    public static void handle(LoomOffersPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.loomOffers(p)));
        ctx.get().setPacketHandled(true);
    }
}
