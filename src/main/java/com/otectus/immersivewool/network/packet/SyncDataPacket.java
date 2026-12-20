package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import com.otectus.immersivewool.data.ImportMapping;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.WeavingParams;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Server to client: the effective profiles and import mappings of the current data generation, after login and every
 * reload, so previews, JEI and the guide show what the server runs. Bounded; fiber sources stay on the server.
 */
public record SyncDataPacket(WoolData data) {
    private static final int MAX = 128;

    public static void encode(SyncDataPacket p, FriendlyByteBuf buf) {
        WoolData d = p.data;
        buf.writeVarInt(d.generation());
        List<Map.Entry<ResourceLocation, SpinningParams>> spinning = new ArrayList<>(d.spinningProfiles().entrySet());
        buf.writeVarInt(Math.min(MAX, spinning.size()));
        for (int i = 0; i < Math.min(MAX, spinning.size()); i++) {
            buf.writeResourceLocation(spinning.get(i).getKey());
            buf.writeVarIntArray(spinning.get(i).getValue().toArray());
        }
        List<Map.Entry<ResourceLocation, WeavingParams>> weaving = new ArrayList<>(d.weavingProfiles().entrySet());
        buf.writeVarInt(Math.min(MAX, weaving.size()));
        for (int i = 0; i < Math.min(MAX, weaving.size()); i++) {
            buf.writeResourceLocation(weaving.get(i).getKey());
            buf.writeVarIntArray(weaving.get(i).getValue().toArray());
        }
        int imports = Math.min(MAX, d.importMappings().size());
        buf.writeVarInt(imports);
        for (int i = 0; i < imports; i++) d.importMappings().get(i).write(buf);
    }

    public static SyncDataPacket decode(FriendlyByteBuf buf) {
        int generation = buf.readVarInt();
        Map<ResourceLocation, SpinningParams> spinning = new HashMap<>();
        int n = Math.min(MAX, buf.readVarInt());
        for (int i = 0; i < n; i++) {
            ResourceLocation id = buf.readResourceLocation();
            int[] values = buf.readVarIntArray(32);
            try {
                spinning.put(id, SpinningParams.fromArray(values));
            } catch (IllegalArgumentException ignored) {
            }
        }
        Map<ResourceLocation, WeavingParams> weaving = new HashMap<>();
        n = Math.min(MAX, buf.readVarInt());
        for (int i = 0; i < n; i++) {
            ResourceLocation id = buf.readResourceLocation();
            int[] values = buf.readVarIntArray(32);
            try {
                weaving.put(id, WeavingParams.fromArray(values));
            } catch (IllegalArgumentException ignored) {
            }
        }
        List<ImportMapping> imports = new ArrayList<>();
        n = Math.min(MAX, buf.readVarInt());
        for (int i = 0; i < n; i++) imports.add(ImportMapping.read(buf));
        return new SyncDataPacket(new WoolData(generation, Map.copyOf(spinning), Map.copyOf(weaving), List.of(), List.copyOf(imports), List.of()));
    }

    public static void handle(SyncDataPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.data(p)));
        ctx.get().setPacketHandled(true);
    }
}
