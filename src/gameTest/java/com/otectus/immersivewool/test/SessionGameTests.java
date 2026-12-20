package com.otectus.immersivewool.test;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.api.TextileWovenEvent;
import com.otectus.immersivewool.api.WoolSpunEvent;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.minigame.InputBits;
import com.otectus.immersivewool.minigame.SpinningSimulation;
import com.otectus.immersivewool.minigame.WeavingSimulation;
import com.otectus.immersivewool.network.packet.SessionControlPacket;
import com.otectus.immersivewool.network.packet.SessionInputPacket;
import com.otectus.immersivewool.registry.ModBlocks;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.session.ActiveSession;
import com.otectus.immersivewool.session.SessionManager;
import com.otectus.immersivewool.session.SessionResult;
import com.otectus.immersivewool.station.Slots;
import com.otectus.immersivewool.testshared.ReferencePlayers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** End-to-end skill sessions through the real session manager: scoring, sealing, cancellation, races and events. */
@GameTestHolder(ImmersiveWool.MOD_ID)
@PrefixGameTestTemplate(false)
public class SessionGameTests {
    /** Completion events per job id: a job must post exactly one. */
    @Mod.EventBusSubscriber(modid = ImmersiveWool.MOD_ID)
    public static final class Events {
        static final Map<UUID, Integer> SPUN = new ConcurrentHashMap<>();
        static final Map<UUID, Integer> WOVEN = new ConcurrentHashMap<>();

        @SubscribeEvent
        public static void spun(WoolSpunEvent event) {
            SPUN.merge(event.jobId(), 1, Integer::sum);
        }

        @SubscribeEvent
        public static void woven(TextileWovenEvent event) {
            WOVEN.merge(event.jobId(), 1, Integer::sum);
        }
    }


    private static SpinningWheelBlockEntity wheel(GameTestHelper h, ItemStack input, ItemStack tool) {
        SpinningWheelBlockEntity wheel = TestSupport.place(h, ModBlocks.SPINNING_WHEEL.get(), SpinningWheelBlockEntity.class);
        wheel.items().setStackInSlot(Slots.WHEEL_INPUT, input);
        wheel.items().setStackInSlot(Slots.WHEEL_TOOL, tool);
        return wheel;
    }

    private static WeaversLoomBlockEntity loom(GameTestHelper h, ItemStack tool, ItemStack... inputs) {
        WeaversLoomBlockEntity loom = TestSupport.place(h, ModBlocks.WEAVERS_LOOM.get(), WeaversLoomBlockEntity.class);
        for (int i = 0; i < inputs.length; i++) loom.items().setStackInSlot(Slots.LOOM_INPUT_FIRST + i, inputs[i]);
        loom.items().setStackInSlot(Slots.LOOM_TOOL, tool);
        return loom;
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void carefulSpinningMakesMasterworkYarnOnce(GameTestHelper h) {
        SpinningWheelBlockEntity wheel = wheel(h, TestSupport.material(Stage.CLEAN, DyeColor.WHITE, 3), new ItemStack(ModItems.HAND_CARDERS.get()));
        ServerPlayer player = TestSupport.connectedPlayer(h, "Spinner");
        TestSupport.open(player, wheel);
        TestSupport.click(player, StationAction.START);
        TextileJob job = wheel.job();
        h.assertTrue(job != null && job.state == JobState.COUNT_IN, "reserved and counting in");
        h.assertTrue(wheel.items().getStackInSlot(Slots.WHEEL_INPUT).isEmpty() && wheel.items().getStackInSlot(Slots.WHEEL_TOOL).isEmpty(),
                "fleece and carders moved into the ledger: no usable duplicate");
        UUID jobId = job.id;
        TestSupport.Driver driver = new TestSupport.Driver(player, job, sim -> ReferencePlayers.carefulSpinner((SpinningSimulation) sim));
        h.onEachTick(driver::tick);
        h.succeedWhen(() -> {
            h.assertTrue(wheel.job() == null, "ledger closed");
            ItemStack out = wheel.items().getStackInSlot(Slots.WHEEL_OUT_A);
            h.assertTrue(out.is(ModItems.material(Stage.YARN, DyeColor.WHITE)) && out.getCount() == 12, "12 yarn: " + out);
            h.assertTrue(YarnData.read(out).gradeOrStandard() == YarnGrade.MASTERWORK, "masterwork: " + YarnData.read(out).grade());
            ItemStack carders = wheel.items().getStackInSlot(Slots.WHEEL_TOOL);
            h.assertTrue(carders.is(ModItems.HAND_CARDERS.get()) && carders.getDamageValue() == 1, "carders back, worn by ceil(3/4) = 1");
            h.assertTrue(Events.SPUN.getOrDefault(jobId, 0) == 1, "one spun event");
            SessionManager.detachPlayer(player.getUUID());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void perfectWeavingEarnsTheFullBonus(GameTestHelper h) {
        WeaversLoomBlockEntity loom = loom(h, new ItemStack(ModItems.WEAVERS_SHUTTLE.get()), TestSupport.yarn(DyeColor.LIME, YarnGrade.MASTERWORK, 64));
        ServerPlayer player = TestSupport.connectedPlayer(h, "Weaver");
        TestSupport.open(player, loom);
        TestSupport.click(player, StationAction.START);
        TextileJob job = loom.job();
        h.assertTrue(job != null && job.resultCount == 16 && job.maxBonus == 4, "16 guaranteed, 4 bonus reserved");
        UUID jobId = job.id;
        TestSupport.Driver driver = new TestSupport.Driver(player, job, sim -> ReferencePlayers.perfectWeaver((WeavingSimulation) sim));
        h.onEachTick(driver::tick);
        h.succeedWhen(() -> {
            h.assertTrue(loom.job() == null, "ledger closed");
            ItemStack out = loom.items().getStackInSlot(Slots.LOOM_OUT_A);
            h.assertTrue(out.is(Items.LIME_WOOL) && out.getCount() == 20, "16 + 4 lime wool: " + out);
            h.assertFalse(out.hasTag(), "finished wool carries no NBT");
            h.assertTrue(Events.WOVEN.getOrDefault(jobId, 0) == 1, "one woven event");
            SessionManager.detachPlayer(player.getUUID());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void idleWeavingStillPaysTheGuaranteedWool(GameTestHelper h) {
        WeaversLoomBlockEntity loom = loom(h, new ItemStack(ModItems.WEAVERS_SHUTTLE.get()), TestSupport.yarn(DyeColor.BLACK, YarnGrade.CRUDE, 12));
        ServerPlayer player = TestSupport.connectedPlayer(h, "Idle");
        TestSupport.open(player, loom);
        TestSupport.click(player, StationAction.START);
        TestSupport.Driver driver = new TestSupport.Driver(player, loom.job(), sim -> InputBits.NONE);
        h.onEachTick(driver::tick);
        h.succeedWhen(() -> {
            h.assertTrue(loom.job() == null, "done");
            ItemStack out = loom.items().getStackInSlot(Slots.LOOM_OUT_A);
            h.assertTrue(out.is(Items.BLACK_WOOL) && out.getCount() == 3, "3 black wool guaranteed with no input at all: " + out);
            SessionManager.detachPlayer(player.getUUID());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void closingTheScreenSealsAndResumeFinishesOnce(GameTestHelper h) {
        SpinningWheelBlockEntity wheel = wheel(h, TestSupport.material(Stage.CLEAN, DyeColor.ORANGE, 2), new ItemStack(ModItems.HAND_CARDERS.get()));
        ServerPlayer first = TestSupport.connectedPlayer(h, "First");
        TestSupport.open(first, wheel);
        TestSupport.click(first, StationAction.START);
        TextileJob job = wheel.job();
        UUID jobId = job.id;
        TestSupport.Driver driver = new TestSupport.Driver(first, job, sim -> ReferencePlayers.carefulSpinner((SpinningSimulation) sim));
        h.onEachTick(driver::tick);
        int[] sealedStep = new int[1];
        h.runAfterDelay(200, () -> {
            ActiveSession session = SessionManager.sessionOf(first);
            h.assertTrue(session != null && session.sim().scoredWorkStarted(), "spinning by now");
            first.closeContainer();
            h.assertTrue(SessionManager.sessionOf(first) == null, "session ended");
            h.assertTrue(wheel.job().state == JobState.SEALED && wheel.job().workStarted, "sealed with work started");
            sealedStep[0] = wheel.job().simState[0];
            // Cancel is refused after scored work started; the batch stays.
            wheel.cancel(first);
            h.assertTrue(wheel.job() != null, "no free retry after work started");
            // Another nearby player resumes the same work, same seed and state.
            ServerPlayer second = TestSupport.connectedPlayer(h, "Second");
            TestSupport.open(second, wheel);
            TestSupport.click(second, StationAction.RESUME);
            ActiveSession resumed = SessionManager.sessionOf(second);
            h.assertTrue(resumed != null && resumed.sim().step() == sealedStep[0], "resumed at the sealed step");
            TestSupport.Driver next = new TestSupport.Driver(second, wheel.job(), sim -> ReferencePlayers.carefulSpinner((SpinningSimulation) sim));
            h.onEachTick(next::tick);
        });
        h.succeedWhen(() -> {
            h.assertTrue(wheel.job() == null, "finished");
            ItemStack out = wheel.items().getStackInSlot(Slots.WHEEL_OUT_A);
            h.assertTrue(out.is(ModItems.material(Stage.YARN, DyeColor.ORANGE)) && out.getCount() == 8, "8 yarn exactly once: " + out);
            h.assertTrue(wheel.items().getStackInSlot(Slots.WHEEL_OUT_B).isEmpty(), "no second delivery");
            h.assertTrue(Events.SPUN.getOrDefault(jobId, 0) == 1, "one event across seal and resume");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cancelDuringCountInReturnsExactlyOnce(GameTestHelper h) {
        ItemStack carders = new ItemStack(ModItems.HAND_CARDERS.get());
        carders.setDamageValue(5);
        SpinningWheelBlockEntity wheel = wheel(h, TestSupport.material(Stage.CLEAN, DyeColor.MAGENTA, 5), carders);
        ServerPlayer player = TestSupport.connectedPlayer(h, "Canceller");
        TestSupport.open(player, wheel);
        TestSupport.click(player, StationAction.START);
        h.assertTrue(wheel.job() != null, "started");
        TestSupport.click(player, StationAction.CANCEL);
        TestSupport.click(player, StationAction.CANCEL);
        h.assertTrue(wheel.job() == null && SessionManager.sessionOf(player) == null, "cancelled");
        h.assertTrue(player.getInventory().countItem(ModItems.material(Stage.CLEAN, DyeColor.MAGENTA)) == 5, "fleece returned once");
        ItemStack back = player.getInventory().items.stream().filter(s -> s.is(ModItems.HAND_CARDERS.get())).findFirst().orElse(ItemStack.EMPTY);
        h.assertTrue(back.getDamageValue() == 5, "the same tool, unworn by the cancelled job");
        SessionManager.detachPlayer(player.getUUID());
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSecondPlayerCanNotTakeOverOrDuplicate(GameTestHelper h) {
        WeaversLoomBlockEntity loom = loom(h, new ItemStack(ModItems.WEAVERS_SHUTTLE.get()), TestSupport.yarn(DyeColor.CYAN, YarnGrade.STANDARD, 8),
                TestSupport.yarn(DyeColor.CYAN, YarnGrade.STANDARD, 8));
        ServerPlayer first = TestSupport.connectedPlayer(h, "Racer1");
        ServerPlayer second = TestSupport.connectedPlayer(h, "Racer2");
        TestSupport.open(first, loom);
        TestSupport.open(second, loom);
        TestSupport.click(first, StationAction.START);
        TestSupport.click(second, StationAction.START);
        TestSupport.click(second, StationAction.RESUME);
        TestSupport.click(second, StationAction.CANCEL);
        TestSupport.click(second, StationAction.PACKAGE);
        h.assertTrue(SessionManager.sessionOf(first) != null && SessionManager.sessionOf(second) == null, "one controller");
        TextileJob job = loom.job();
        h.assertTrue(job != null && job.reserved.stream().mapToInt(ItemStack::getCount).sum() == 16, "one reservation of 16 yarn");
        h.assertTrue(second.getInventory().items.stream().noneMatch(s -> !s.isEmpty()), "nothing leaked to the second player");
        SessionManager.detachPlayer(first.getUUID());
        SessionManager.detachPlayer(second.getUUID());
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void protocolRejectsDuplicatesFloodsAndImpossibleFrames(GameTestHelper h) {
        WeaversLoomBlockEntity loom = loom(h, new ItemStack(ModItems.WEAVERS_SHUTTLE.get()), TestSupport.yarn(DyeColor.RED, YarnGrade.FINE, 4));
        ServerPlayer player = TestSupport.connectedPlayer(h, "Prober");
        TestSupport.open(player, loom);
        TestSupport.click(player, StationAction.START);
        ActiveSession session = SessionManager.sessionOf(player);
        int id = session.id();
        // Wrong session id: ignored.
        SessionManager.handleInput(player, new SessionInputPacket(id + 1, 1, 0, new byte[]{(byte) InputBits.PACK}));
        // Impossible bits and far-future frames are violations; enough of them seal the session.
        for (int i = 0; i < 40 && SessionManager.sessionOf(player) != null; i++) {
            SessionManager.handleInput(player, new SessionInputPacket(id, 10 + i, 500, new byte[]{(byte) 0x70}));
        }
        h.assertTrue(SessionManager.sessionOf(player) == null, "sealed after repeated violations");
        h.assertTrue(loom.job() != null && loom.job().state == JobState.SEALED, "the job is kept, sealed");
        h.assertTrue(loom.job().reserved.get(0).getCount() == 4, "material intact");
        SessionManager.handleControl(player, new SessionControlPacket(id, SessionControlPacket.SEAL, 0));
        SessionManager.detachPlayer(player.getUUID());
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void lastDurabilityPointNeverCostsTheBatch(GameTestHelper h) {
        ItemStack shuttle = new ItemStack(ModItems.WEAVERS_SHUTTLE.get());
        shuttle.setDamageValue(shuttle.getMaxDamage() - 1);
        WeaversLoomBlockEntity loom = loom(h, shuttle, TestSupport.yarn(DyeColor.GRAY, YarnGrade.STANDARD, 16));
        ServerPlayer player = TestSupport.connectedPlayer(h, "Finisher");
        TestSupport.open(player, loom);
        TestSupport.click(player, StationAction.START);
        h.assertTrue(loom.job() != null && loom.job().nominalWear == 1, "4 base wool cost 1 point");
        // Resolve directly through the completion path (the session is the same code as above).
        loom.job().state = JobState.RUNNING;
        SessionResult result = loom.completeActive(player, 0, new int[0]);
        h.assertTrue(result != null && result.baseOutput() == 4, "4 gray wool committed first");
        h.assertTrue(loom.items().getStackInSlot(Slots.LOOM_OUT_A).getCount() == 4, "delivered");
        h.assertTrue(loom.items().getStackInSlot(Slots.LOOM_TOOL).isEmpty(), "then the worn-out shuttle broke");
        h.assertTrue(loom.completeActive(player, 100, new int[0]) == null, "a duplicate finish finds nothing");
        h.assertTrue(loom.items().getStackInSlot(Slots.LOOM_OUT_A).getCount() == 4, "no second payout");
        SessionManager.sessionOf(player);
        SessionManager.sealPlayer(player, "test");
        SessionManager.detachPlayer(player.getUUID());
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tooLittleDurabilityRefusesBeforeReserving(GameTestHelper h) {
        ItemStack carders = new ItemStack(ModItems.HAND_CARDERS.get());
        carders.setDamageValue(carders.getMaxDamage() - 2);
        SpinningWheelBlockEntity wheel = wheel(h, TestSupport.material(Stage.CLEAN, DyeColor.WHITE, 16), carders);
        var plan = wheel.plan();
        h.assertTrue(plan.blocker != null && plan.blocker.key().equals("tool_worn"), "16 fleece need 4 points; 2 left: " + plan.blocker);
        h.assertTrue(plan.blocker.args()[1].equals(8), "suggests at most 8 units");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void breakingAWheelMidSessionBundlesTheSealedJob(GameTestHelper h) {
        SpinningWheelBlockEntity wheel = wheel(h, TestSupport.material(Stage.CLEAN, DyeColor.BLUE, 4), new ItemStack(ModItems.HAND_CARDERS.get()));
        ServerPlayer player = TestSupport.connectedPlayer(h, "Breaker");
        TestSupport.open(player, wheel);
        TestSupport.click(player, StationAction.START);
        h.runAfterDelay(10, () -> {
            h.destroyBlock(TestSupport.STATION);
            h.assertTrue(SessionManager.sessionOf(player) == null, "session sealed by the removal path");
        });
        h.runAfterDelay(14, () -> {
            List<ItemEntity> drops = TestSupport.itemsAround(h, TestSupport.STATION, 2);
            List<ItemEntity> batches = drops.stream().filter(e -> e.getItem().getItem() instanceof UnfinishedTextileBatchItem).toList();
            h.assertTrue(batches.size() == 1, "one bundle");
            TextileJob job = UnfinishedTextileBatchItem.job(batches.get(0).getItem());
            h.assertTrue(job.state == JobState.SEALED && job.reserved.get(0).getCount() == 4 && job.tool.is(ModItems.HAND_CARDERS.get()),
                    "fleece and carders travel inside the bundle");
            h.assertTrue(TestSupport.count(drops, ModItems.material(Stage.CLEAN, DyeColor.BLUE)) == 0, "no loose duplicate fleece");
            SessionManager.detachPlayer(player.getUUID());
            h.succeed();
        });
    }
}
