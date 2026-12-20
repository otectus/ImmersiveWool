package com.otectus.immersivewool.test;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.minigame.HandsOnWeaving;
import com.otectus.immersivewool.network.packet.StationCommandPacket;
import com.otectus.immersivewool.registry.ModBlocks;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.station.Slots;
import com.otectus.immersivewool.work.StationLeases;
import com.otectus.immersivewool.work.WorkAction;
import com.otectus.immersivewool.work.WorkCommandHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ImmersiveWool.MOD_ID)
@PrefixGameTestTemplate(false)
public class HandsOnWeavingGameTests {
    private static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer sp = TestSupport.connectedPlayer(h, name);
        StationLeases.attachDetachedPlayer(sp);
        return sp;
    }

    @GameTest(template = "empty", timeoutTicks = 220)
    public static void fullLoomSequenceMidWeaveReloadAndVanillaOutput(GameTestHelper h) {
        WeaversLoomBlockEntity loom = TestSupport.place(h, ModBlocks.WEAVERS_LOOM.get(), WeaversLoomBlockEntity.class);
        BlockPos abs = h.absolutePos(TestSupport.STATION);
        ServerPlayer alice = player(h, "HandsOnWeaver");
        alice.getInventory().add(TestSupport.yarn(DyeColor.LIGHT_BLUE, YarnGrade.FINE, 8));
        alice.getInventory().add(new ItemStack(ModItems.WEAVERS_SHUTTLE.get()));

        h.assertTrue(StationLeases.acquire(alice, loom, "loom"), "Alice acquires loom lease");
        int seq = 1;
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++,
                WorkAction.LOOM_SELECT_STYLE, HandsOnWeaving.WeaveStyle.TWILL.ordinal()));
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++, WorkAction.LOOM_PLACE_SPOOL));
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++,
                WorkAction.LOOM_DRESS_WARP, 0, 1.0f, 0f, 0f, 0f, ""));

        // Weave two rows (shed starts open after dressing Row 0; Twill requires deliberate shed on Row 1)
        for (int r = 0; r < 2; r++) {
            if (!loom.ensureLiveSim().shedOpen()) {
                WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++, WorkAction.LOOM_TOGGLE_SHED));
            }
            WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++, WorkAction.LOOM_SHUTTLE_MOVE, 1));
            WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++,
                    WorkAction.LOOM_BEATER_PULL, 0, 1.0f, 0f, 0f, 0f, ""));
        }

        // Release mid-weave & reload NBT
        StationLeases.release(alice, "player_exit");
        h.assertTrue(loom.job() != null && loom.job().state == JobState.SEALED, "Loom job should seal cleanly mid-weave");

        CompoundTag saved = loom.saveWithFullMetadata();
        loom.clearLiveSim();
        loom.load(saved);
        h.assertTrue(loom.job() != null, "Loom job must persist across save/reload");

        // Re-focus and finish remaining rows
        h.assertTrue(StationLeases.acquire(alice, loom, "loom"), "Alice re-acquires loom after reload");
        seq = 1;
        var sim = loom.ensureLiveSim();
        h.assertTrue(sim != null && sim.packedRows() == 2, "Expected 2 packed rows after reload");

        while (loom.job() != null && loom.ensureLiveSim() != null
                && loom.ensureLiveSim().stage() == HandsOnWeaving.STAGE_WEAVING) {
            if (!loom.ensureLiveSim().shedOpen()) {
                WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++, WorkAction.LOOM_TOGGLE_SHED));
            }
            WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++, WorkAction.LOOM_SHUTTLE_MOVE, 1));
            WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++,
                    WorkAction.LOOM_BEATER_PULL, 0, 1.0f, 0f, 0f, 0f, ""));
        }

        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++, WorkAction.LOOM_ROLL_CLOTH));
        h.assertTrue(loom.hasReadyOutputs(), "Woven cloth should wait for collection");
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), seq++, WorkAction.COLLECT_READY));

        int woolCount = alice.getInventory().countItem(Items.LIGHT_BLUE_WOOL);
        h.assertTrue(woolCount >= 2, "Expected >= 2 vanilla light_blue_wool, got " + woolCount);
        for (int i = 0; i < alice.getInventory().getContainerSize(); i++) {
            ItemStack st = alice.getInventory().getItem(i);
            if (st.is(Items.LIGHT_BLUE_WOOL)) {
                h.assertFalse(st.hasTag(), "Vanilla wool output must remain clean & stackable with zero custom NBT");
            }
        }
        h.assertTrue(!loom.inventory().getStackInSlot(Slots.LOOM_TOOL).isEmpty(), "Shuttle remains safely in tool slot");

        StationLeases.release(alice, "done");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void loomSimultaneousCollectionOnlyAwardsOnce(GameTestHelper h) {
        WeaversLoomBlockEntity loom = TestSupport.place(h, ModBlocks.WEAVERS_LOOM.get(), WeaversLoomBlockEntity.class);
        BlockPos abs = h.absolutePos(TestSupport.STATION);
        ServerPlayer first = player(h, "CollectorA");
        ServerPlayer second = player(h, "CollectorB");
        loom.inventory().setStackInSlot(Slots.LOOM_OUT_A, new ItemStack(Items.WHITE_WOOL, 3));

        h.assertTrue(StationLeases.acquire(first, loom, "loom"), "First collects under lease");
        WorkCommandHandler.handle(first, StationCommandPacket.of(abs, loom.instanceId(), 1, WorkAction.COLLECT_READY));
        int aCount = first.getInventory().countItem(Items.WHITE_WOOL);
        h.assertTrue(aCount == 3, "First should collect exact 3 wool");

        StationLeases.release(first, "exit");
        h.assertTrue(StationLeases.acquire(second, loom, "loom"), "Second collects after exit");
        WorkCommandHandler.handle(second, StationCommandPacket.of(abs, loom.instanceId(), 1, WorkAction.COLLECT_READY));
        int bCount = second.getInventory().countItem(Items.WHITE_WOOL);
        h.assertTrue(bCount == 0, "Second must not duplicate already-collected output");

        StationLeases.release(second, "exit");
        h.succeed();
    }
}
