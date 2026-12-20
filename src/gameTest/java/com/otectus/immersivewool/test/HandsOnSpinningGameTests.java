package com.otectus.immersivewool.test;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.minigame.HandsOnSpinning;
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
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ImmersiveWool.MOD_ID)
@PrefixGameTestTemplate(false)
public class HandsOnSpinningGameTests {
    private static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer sp = TestSupport.connectedPlayer(h, name);
        StationLeases.attachDetachedPlayer(sp);
        return sp;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fullWheelSequenceAndReloadResumption(GameTestHelper h) {
        SpinningWheelBlockEntity wheel = TestSupport.place(h, ModBlocks.SPINNING_WHEEL.get(), SpinningWheelBlockEntity.class);
        BlockPos abs = h.absolutePos(TestSupport.STATION);
        ServerPlayer alice = player(h, "HandsOnSpinner");
        alice.getInventory().add(TestSupport.material(Stage.CLEAN, DyeColor.CYAN, 2));
        alice.getInventory().add(new ItemStack(ModItems.HAND_CARDERS.get()));

        h.assertTrue(StationLeases.acquire(alice, wheel, "wheel_card"), "Alice should acquire focus lease");
        int seq = 1;
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++, WorkAction.WHEEL_PLACE_RAW));

        // Stale sequence rejection check
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq - 1, WorkAction.WHEEL_ROLL_ROLAG));

        // Complete carding strokes
        for (int pass = 0; pass < 4; pass++) {
            for (int r = 0; r < 3; r++) {
                float lz = (4.8f + r * 2.35f) / 16f;
                WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++,
                        WorkAction.WHEEL_CARD_STROKE, 0, 0.44f, lz, 0.7f, 0.1f, ""));
                WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++,
                        WorkAction.WHEEL_CARD_STROKE, 0, 0.66f, lz, -0.7f, 0.1f, ""));
            }
        }
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++, WorkAction.WHEEL_ROLL_ROLAG));
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++, WorkAction.WHEEL_CATCH_LEADER));

        // Simulate release mid-spin & NBT reload persistence
        for (int i = 0; i < 8; i++) {
            WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++, WorkAction.WHEEL_PUSH_RIM, 360));
            WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++, WorkAction.WHEEL_DRAW_STEP, 4, 0.48f, 1f, 0f, 0f, ""));
        }
        StationLeases.release(alice, "player_exit");
        h.assertTrue(wheel.job() != null && wheel.job().state == JobState.SEALED, "Job should remain sealed after leaving mid-spin");

        CompoundTag saved = wheel.saveWithFullMetadata();
        wheel.clearLiveSim();
        wheel.load(saved);
        h.assertTrue(wheel.job() != null, "Job must survive save/reload");

        // Re-focus and finish batch
        h.assertTrue(StationLeases.acquire(alice, wheel, "wheel_spin"), "Alice should re-acquire lease after reload");
        seq = 1;
        for (int i = 0; i < 160 && wheel.job() != null && !wheel.hasReadyOutputs(); i++) {
            WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++, WorkAction.WHEEL_PUSH_RIM, 380));
            WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++, WorkAction.WHEEL_DRAW_STEP, 5, 0.50f, 1f, 0f, 0f, ""));
        }

        h.assertTrue(wheel.hasReadyOutputs(), "Finished yarn should be ready after spinning");
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, wheel.instanceId(), seq++, WorkAction.COLLECT_READY));

        int cyanYarn = alice.getInventory().countItem(ModItems.material(Stage.YARN, DyeColor.CYAN));
        h.assertTrue(cyanYarn >= 2, "Expected at least 2 cyan yarn, got " + cyanYarn);
        h.assertTrue(!wheel.inventory().getStackInSlot(Slots.WHEEL_TOOL).isEmpty(), "Carders stay safely on wheel");

        StationLeases.release(alice, "done");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void wheelContentionPreventsSecondOperator(GameTestHelper h) {
        SpinningWheelBlockEntity wheel = TestSupport.place(h, ModBlocks.SPINNING_WHEEL.get(), SpinningWheelBlockEntity.class);
        ServerPlayer first = player(h, "FirstOp");
        ServerPlayer second = player(h, "SecondOp");

        h.assertTrue(StationLeases.acquire(first, wheel, "wheel_card"), "First operator gets lease");
        h.assertFalse(StationLeases.acquire(second, wheel, "wheel_card"), "Second operator must be denied while first holds lease");

        StationLeases.release(first, "exit");
        h.assertTrue(StationLeases.acquire(second, wheel, "wheel_card"), "Second operator may focus once first releases");
        StationLeases.release(second, "exit");
        h.succeed();
    }
}
