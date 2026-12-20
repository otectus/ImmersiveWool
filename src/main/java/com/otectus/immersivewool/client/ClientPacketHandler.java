package com.otectus.immersivewool.client;

import com.otectus.immersivewool.client.screen.StationScreen;
import com.otectus.immersivewool.client.session.ClientSession;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.network.packet.OpenScreenPacket;
import com.otectus.immersivewool.network.packet.SessionEndPacket;
import com.otectus.immersivewool.network.packet.SessionSnapshotPacket;
import com.otectus.immersivewool.network.packet.SessionStartPacket;
import com.otectus.immersivewool.network.packet.SyncDataPacket;
import com.otectus.immersivewool.network.packet.SyncSettingsPacket;
import com.otectus.immersivewool.recipe.RecipeIndex;
import net.minecraft.client.Minecraft;

/** Client handlers for server packets. Only ever loaded on the physical client. */
public final class ClientPacketHandler {
    public static void sessionStart(SessionStartPacket packet) {
        ClientSession session = ClientSession.start(packet);
        if (Minecraft.getInstance().screen instanceof StationScreen<?> screen && screen.getMenu().pos().equals(packet.pos())) {
            screen.attachSession(session);
        }
    }

    public static void sessionSnapshot(SessionSnapshotPacket packet) {
        ClientSession session = ClientSession.current();
        if (session != null) session.snapshot(packet);
    }

    public static void sessionEnd(SessionEndPacket packet) {
        ClientSession session = ClientSession.current();
        if (session != null && session.id() == packet.sessionId()) {
            session.end(packet);
        }
        if (Minecraft.getInstance().screen instanceof StationScreen<?> screen) screen.sessionEnded(packet);
    }

    public static void settings(SyncSettingsPacket packet) {
        EffectiveSettings.setClient(packet.settings());
    }

    public static void data(SyncDataPacket packet) {
        WoolData.publishClient(packet.data());
        RecipeIndex.clear(true);
    }

    public static void openScreen(OpenScreenPacket packet) {
        switch (packet.screen()) {
            case OpenScreenPacket.PRACTICE_SPINNING -> ClientHooks.openPractice(Operation.SPINNING);
            case OpenScreenPacket.PRACTICE_WEAVING -> ClientHooks.openPractice(Operation.WEAVING);
            default -> ClientHooks.openGuide(null);
        }
    }

    public static void stationFocus(com.otectus.immersivewool.network.packet.StationFocusPacket packet) {
        if (packet.enter()) {
            com.otectus.immersivewool.client.station.StationFocus.enter(packet.pos(), packet.instanceId(), packet.detail());
        } else {
            if (com.otectus.immersivewool.client.station.StationFocus.isActive()
                    && com.otectus.immersivewool.client.station.StationFocus.focusedPos().equals(packet.pos())) {
                com.otectus.immersivewool.client.station.StationFocus.exit(packet.detail(), false);
                if (!packet.detail().isEmpty()
                        && !"player_exit".equals(packet.detail())
                        && !"classic_menu".equals(packet.detail())
                        && !"switch".equals(packet.detail())) {
                    StationNotices.push("immersive_wool.notice.focus_ended." + packet.detail(), "", false);
                }
            }
        }
    }

    public static void stationAck(com.otectus.immersivewool.network.packet.StationAckPacket packet) {
        com.otectus.immersivewool.client.station.ClientWork.onAck(packet);
    }

    public static void stationEffect(com.otectus.immersivewool.network.packet.StationEffectPacket packet) {
        com.otectus.immersivewool.client.station.ClientEffects.handle(packet);
    }

    public static void stationNotice(com.otectus.immersivewool.network.packet.StationNoticePacket packet) {
        StationNotices.push(packet.key(), packet.arg(), packet.warning());
    }

    public static void operatorPose(com.otectus.immersivewool.network.packet.OperatorPoseSyncPacket packet) {
        com.otectus.immersivewool.client.station.ClientWork.onObserverPose(packet);
    }

    public static void loomOffers(com.otectus.immersivewool.network.packet.LoomOffersPacket packet) {
        com.otectus.immersivewool.client.station.ClientWork.onLoomOffers(packet);
    }

    private ClientPacketHandler() {}
}
