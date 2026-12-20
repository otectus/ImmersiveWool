package com.otectus.immersivewool.network;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.network.packet.OpenScreenPacket;
import com.otectus.immersivewool.network.packet.SessionControlPacket;
import com.otectus.immersivewool.network.packet.SessionEndPacket;
import com.otectus.immersivewool.network.packet.SessionInputPacket;
import com.otectus.immersivewool.network.packet.SessionSnapshotPacket;
import com.otectus.immersivewool.network.packet.SessionStartPacket;
import com.otectus.immersivewool.network.packet.SyncDataPacket;
import com.otectus.immersivewool.network.packet.SyncSettingsPacket;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Forge SimpleImpl channel with an explicit protocol version. Clients send intent only (held controls, pause, resume,
 * seal, assistance request); station buttons use vanilla's container-button packet. The server sends state.
 */
public final class ModNetwork {
    public static final String VERSION = "3";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(ImmersiveWool.id("main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(SessionStartPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SessionStartPacket::encode).decoder(SessionStartPacket::decode).consumerMainThread(SessionStartPacket::handle).add();
        CHANNEL.messageBuilder(SessionSnapshotPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SessionSnapshotPacket::encode).decoder(SessionSnapshotPacket::decode).consumerMainThread(SessionSnapshotPacket::handle).add();
        CHANNEL.messageBuilder(SessionEndPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SessionEndPacket::encode).decoder(SessionEndPacket::decode).consumerMainThread(SessionEndPacket::handle).add();
        CHANNEL.messageBuilder(SyncSettingsPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncSettingsPacket::encode).decoder(SyncSettingsPacket::decode).consumerMainThread(SyncSettingsPacket::handle).add();
        CHANNEL.messageBuilder(SyncDataPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncDataPacket::encode).decoder(SyncDataPacket::decode).consumerMainThread(SyncDataPacket::handle).add();
        CHANNEL.messageBuilder(OpenScreenPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenScreenPacket::encode).decoder(OpenScreenPacket::decode).consumerMainThread(OpenScreenPacket::handle).add();
        CHANNEL.messageBuilder(SessionInputPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SessionInputPacket::encode).decoder(SessionInputPacket::decode).consumerNetworkThread(SessionInputPacket::handle).add();
        CHANNEL.messageBuilder(SessionControlPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SessionControlPacket::encode).decoder(SessionControlPacket::decode).consumerNetworkThread(SessionControlPacket::handle).add();
        CHANNEL.messageBuilder(com.otectus.immersivewool.network.packet.StationCommandPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.otectus.immersivewool.network.packet.StationCommandPacket::encode)
                .decoder(com.otectus.immersivewool.network.packet.StationCommandPacket::decode)
                .consumerNetworkThread(com.otectus.immersivewool.network.packet.StationCommandPacket::handle).add();
        CHANNEL.messageBuilder(com.otectus.immersivewool.network.packet.OperatorPosePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.otectus.immersivewool.network.packet.OperatorPosePacket::encode)
                .decoder(com.otectus.immersivewool.network.packet.OperatorPosePacket::decode)
                .consumerNetworkThread(com.otectus.immersivewool.network.packet.OperatorPosePacket::handle).add();
        CHANNEL.messageBuilder(com.otectus.immersivewool.network.packet.StationFocusPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.otectus.immersivewool.network.packet.StationFocusPacket::encode)
                .decoder(com.otectus.immersivewool.network.packet.StationFocusPacket::decode)
                .consumerMainThread(com.otectus.immersivewool.network.packet.StationFocusPacket::handle).add();
        CHANNEL.messageBuilder(com.otectus.immersivewool.network.packet.StationAckPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.otectus.immersivewool.network.packet.StationAckPacket::encode)
                .decoder(com.otectus.immersivewool.network.packet.StationAckPacket::decode)
                .consumerMainThread(com.otectus.immersivewool.network.packet.StationAckPacket::handle).add();
        CHANNEL.messageBuilder(com.otectus.immersivewool.network.packet.StationEffectPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.otectus.immersivewool.network.packet.StationEffectPacket::encode)
                .decoder(com.otectus.immersivewool.network.packet.StationEffectPacket::decode)
                .consumerMainThread(com.otectus.immersivewool.network.packet.StationEffectPacket::handle).add();
        CHANNEL.messageBuilder(com.otectus.immersivewool.network.packet.StationNoticePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.otectus.immersivewool.network.packet.StationNoticePacket::encode)
                .decoder(com.otectus.immersivewool.network.packet.StationNoticePacket::decode)
                .consumerMainThread(com.otectus.immersivewool.network.packet.StationNoticePacket::handle).add();
        CHANNEL.messageBuilder(com.otectus.immersivewool.network.packet.OperatorPoseSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.otectus.immersivewool.network.packet.OperatorPoseSyncPacket::encode)
                .decoder(com.otectus.immersivewool.network.packet.OperatorPoseSyncPacket::decode)
                .consumerMainThread(com.otectus.immersivewool.network.packet.OperatorPoseSyncPacket::handle).add();
        CHANNEL.messageBuilder(com.otectus.immersivewool.network.packet.LoomOffersPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.otectus.immersivewool.network.packet.LoomOffersPacket::encode)
                .decoder(com.otectus.immersivewool.network.packet.LoomOffersPacket::decode)
                .consumerMainThread(com.otectus.immersivewool.network.packet.LoomOffersPacket::handle).add();
    }

    private ModNetwork() {}
}
