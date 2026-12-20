package com.otectus.immersivewool.test;

import com.mojang.authlib.GameProfile;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.harvest.HarvestOwnership;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.minigame.Simulations;
import com.otectus.immersivewool.minigame.TextileSimulation;
import com.otectus.immersivewool.network.packet.SessionInputPacket;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.session.ActiveSession;
import com.otectus.immersivewool.session.SessionManager;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.ToIntFunction;

final class TestSupport {
    static final BlockPos STATION = new BlockPos(3, 1, 3);

    static <T extends StationBlockEntity> T place(GameTestHelper h, Block block, Class<T> type) {
        h.setBlock(STATION, block);
        return type.cast(h.getBlockEntity(STATION));
    }

    static FakePlayer fakePlayer(GameTestHelper h) {
        FakePlayer player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "WoolTester")) {
            @Override
            public boolean hasDisconnected() {
                return false;
            }
        };
        BlockPos pos = h.absolutePos(STATION);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.8);
        return player;
    }

    /** A real ServerPlayer with a buffered connection (never logged in), standing next to the station. */
    static ServerPlayer connectedPlayer(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        new ServerGamePacketListenerImpl(level.getServer(), connection, player);
        BlockPos pos = h.absolutePos(STATION);
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.8, 0, 0);
        SessionManager.attachDetachedPlayer(player);
        return player;
    }

    static void open(ServerPlayer player, StationBlockEntity station) {
        player.openMenu(station);
    }

    static void click(ServerPlayer player, StationAction action) {
        player.containerMenu.clickMenuButton(player, action.id());
    }

    static ItemStack material(Stage stage, DyeColor color, int count) {
        return new ItemStack(ModItems.material(stage, color), count);
    }

    static ItemStack yarn(DyeColor color, YarnGrade grade, int count) {
        return YarnData.withGrade(material(Stage.YARN, color, count), grade);
    }

    static List<ItemEntity> itemsAround(GameTestHelper h, BlockPos rel, double radius) {
        BlockPos pos = h.absolutePos(rel);
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(radius));
    }

    static int count(List<ItemEntity> entities, Item item) {
        int total = 0;
        for (ItemEntity entity : entities) if (entity.getItem().is(item)) total += entity.getItem().getCount();
        return total;
    }

    static int count(List<ItemStack> stacks, Item item, boolean ignored) {
        int total = 0;
        for (ItemStack stack : stacks) if (stack.is(item)) total += stack.getCount();
        return total;
    }

    /**
     * Plays a session the way the client does: a mirror of the simulation (same params, seed and assist) chooses
     * each frame with a reference player and sends held-state frames ahead of the server, at most 8 per packet.
     */
    static final class Driver {
        final ServerPlayer player;
        final TextileSimulation mirror;
        final ToIntFunction<TextileSimulation> bot;
        int sequence;

        Driver(ServerPlayer player, TextileJob job, ToIntFunction<TextileSimulation> bot) {
            this.player = player;
            this.mirror = Simulations.create(job.operation, job.params, job.seed, job.assist);
            if (job.simState.length > 0) mirror.loadState(job.simState);
            this.bot = bot;
        }

        void tick() {
            ActiveSession session = SessionManager.sessionOf(player);
            if (session == null) return;
            int horizon = session.sim().step() + 24;
            for (int packet = 0; packet < 3 && mirror.step() < horizon && !mirror.finished(); packet++) {
                int first = mirror.step();
                byte[] frames = new byte[Math.min(SessionInputPacket.MAX_FRAMES, horizon - first)];
                int n = 0;
                while (n < frames.length && !mirror.finished()) {
                    int bits = bot.applyAsInt(mirror);
                    frames[n++] = (byte) bits;
                    mirror.advance(bits);
                }
                byte[] sent = java.util.Arrays.copyOf(frames, n);
                SessionManager.handleInput(player, new SessionInputPacket(session.id(), ++sequence, first, sent));
            }
        }
    }

    /** Runs a body with a server-config change, then restores and re-resolves (batch-isolated tests only). */
    static void refreshSettings() {
        HarvestOwnership.invalidate();
        EffectiveSettings.invalidateServer();
    }

    static List<ItemStack> outputs(StationBlockEntity station, int[] slots) {
        List<ItemStack> list = new ArrayList<>();
        for (int slot : slots) list.add(station.items().getStackInSlot(slot));
        return list;
    }

    private TestSupport() {}
}
