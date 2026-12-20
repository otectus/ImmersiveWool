package com.otectus.immersivewool.test;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.registry.ModBlocks;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.station.Notice;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;

import java.util.List;

/** Wash Tub, Fleece Drying Rack, automation faces and the recovery path. */
@GameTestHolder(ImmersiveWool.MOD_ID)
@PrefixGameTestTemplate(false)
public class StationGameTests {
    private static WashTubBlockEntity tub(GameTestHelper h) {
        return TestSupport.place(h, ModBlocks.WASH_TUB.get(), WashTubBlockEntity.class);
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void washWaitsForWaterThenCompletesExactly(GameTestHelper h) {
        WashTubBlockEntity tub = tub(h);
        tub.items().setStackInSlot(Slots.TUB_INPUT, TestSupport.material(Stage.RAW, DyeColor.CYAN, 3));
        // Fleece first, no water: refused, nothing moves.
        Notice refusal = tub.start(null, false);
        h.assertTrue(refusal != null && refusal.key().equals("tub.needs_water"), "needs water: " + refusal);
        h.assertTrue(tub.items().getStackInSlot(Slots.TUB_INPUT).getCount() == 3 && tub.job() == null, "nothing reserved");
        // 500 mB is still short for 3 fleece (750).
        tub.tank().fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE);
        refusal = tub.start(null, false);
        h.assertTrue(refusal != null && refusal.args()[0].equals(250), "needs 250 mB more: " + (refusal == null ? null : refusal.args()[0]));
        tub.tank().fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(tub.start(null, false) == null, "starts");
        h.assertTrue(tub.tank().getFluidAmount() == 750, "exactly 750 mB consumed");
        h.assertTrue(tub.items().getStackInSlot(Slots.TUB_INPUT).isEmpty(), "fleece moved into the ledger");
        h.assertTrue(tub.job().reserved.get(0).getCount() == 3, "ledger owns 3 fleece");
        h.runAfterDelay(165, () -> {
            h.assertTrue(tub.job() == null, "ledger closed");
            ItemStack out = tub.items().getStackInSlot(Slots.TUB_OUT_A);
            h.assertTrue(out.is(ModItems.material(Stage.WET, DyeColor.CYAN)) && out.getCount() == 3, "3 cyan wet fleece: " + out);
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void bucketsTransferWholeAmountsOnly(GameTestHelper h) {
        WashTubBlockEntity tub = tub(h);
        FakePlayer player = TestSupport.fakePlayer(h);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(h.absolutePos(TestSupport.STATION)), Direction.UP, h.absolutePos(TestSupport.STATION), false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        tub.use(serverPlayer(player), InteractionHand.MAIN_HAND, hit);
        h.assertTrue(tub.tank().getFluidAmount() == 1000, "one bucket = 1000 mB");
        h.assertTrue(player.getMainHandItem().is(Items.BUCKET), "empty bucket returned once");
        tub.tank().fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 2500), IFluidHandler.FluidAction.EXECUTE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        tub.use(serverPlayer(player), InteractionHand.MAIN_HAND, hit);
        h.assertTrue(tub.tank().getFluidAmount() == 3500, "partial space refuses the bucket");
        h.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "bucket kept full");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        tub.use(serverPlayer(player), InteractionHand.MAIN_HAND, hit);
        h.assertTrue(tub.tank().getFluidAmount() == 2500 && player.getMainHandItem().is(Items.WATER_BUCKET), "refill takes exactly 1000 mB");
        h.succeed();
    }

    private static ServerPlayer serverPlayer(FakePlayer player) {
        return player;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dyeingYarnKeepsGradeAndQuantity(GameTestHelper h) {
        WashTubBlockEntity tub = tub(h);
        FakePlayer player = TestSupport.fakePlayer(h);
        tub.tank().fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        tub.handleAction(player, StationAction.TOGGLE_MODE);
        // Recolouring to the current colour is a no-op that spends nothing.
        tub.items().setStackInSlot(Slots.TUB_INPUT, TestSupport.yarn(DyeColor.RED, YarnGrade.FINE, 32));
        tub.items().setStackInSlot(Slots.TUB_DYE, new ItemStack(Items.RED_DYE, 3));
        Notice same = tub.start(player, false);
        h.assertTrue(same != null && same.key().equals("tub.same_color"), "same colour refused: " + same);
        h.assertTrue(tub.items().getStackInSlot(Slots.TUB_DYE).getCount() == 3 && tub.tank().getFluidAmount() == 4000, "nothing spent");
        // 32 yarn (8 units) + 1 dye + 1000 mB -> 32 blue yarn, same grade.
        tub.items().setStackInSlot(Slots.TUB_DYE, new ItemStack(Items.BLUE_DYE, 3));
        h.assertTrue(tub.start(player, false) == null, "dye job starts");
        h.assertTrue(tub.items().getStackInSlot(Slots.TUB_DYE).getCount() == 2, "one dye per 8 units");
        h.assertTrue(tub.tank().getFluidAmount() == 3000, "125 mB per unit");
        h.runAfterDelay(125, () -> {
            ItemStack out = tub.items().getStackInSlot(Slots.TUB_OUT_A);
            h.assertTrue(out.is(ModItems.material(Stage.YARN, DyeColor.BLUE)) && out.getCount() == 32, "32 blue yarn: " + out);
            h.assertTrue(YarnData.read(out).gradeOrStandard() == YarnGrade.FINE, "grade preserved");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void directWashingAtASourceBlock(GameTestHelper h) {
        BlockPos water = new BlockPos(3, 1, 3);
        h.setBlock(water, Blocks.WATER);
        FakePlayer player = TestSupport.fakePlayer(h);
        BlockPos abs = h.absolutePos(water);
        player.moveTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5, 0, 90);
        player.setItemInHand(InteractionHand.MAIN_HAND, TestSupport.material(Stage.RAW, DyeColor.PINK, 5));
        player.getMainHandItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.getMainHandItem().getCount() == 4, "one fleece washed per use");
        h.assertTrue(player.getInventory().countItem(ModItems.material(Stage.WET, DyeColor.PINK)) == 1, "one wet fleece returned");
        h.assertTrue(h.getLevel().getFluidState(abs).isSource(), "source water untouched");
        FakePlayer sneaker = TestSupport.fakePlayer(h);
        sneaker.moveTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5, 0, 90);
        sneaker.setShiftKeyDown(true);
        sneaker.setItemInHand(InteractionHand.MAIN_HAND, TestSupport.material(Stage.RAW, DyeColor.PINK, 6));
        sneaker.getMainHandItem().use(h.getLevel(), sneaker, InteractionHand.MAIN_HAND);
        h.assertTrue(sneaker.getInventory().countItem(ModItems.material(Stage.WET, DyeColor.PINK)) == 4, "sneaking washes up to four");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void rackDriesShelteredLanesIndependently(GameTestHelper h) {
        DryingRackBlockEntity rack = TestSupport.place(h, ModBlocks.DRYING_RACK.get(), DryingRackBlockEntity.class);
        h.setBlock(TestSupport.STATION.above(2), Blocks.OAK_PLANKS);
        rack.items().insertItem(0, TestSupport.material(Stage.WET, DyeColor.WHITE, 16), false);
        rack.items().insertItem(2, TestSupport.material(Stage.WET, DyeColor.BLACK, 5), false);
        h.runAfterDelay(80, () -> {
            h.assertTrue(rack.laneState(0) == DryingRackBlockEntity.LANE_DRYING, "full lane started");
            h.assertTrue(rack.laneState(2) == DryingRackBlockEntity.LANE_DRYING, "settled lane started");
            // A started lane refuses more fleece: nothing inherits almost-finished drying.
            ItemStack late = TestSupport.material(Stage.WET, DyeColor.BLACK, 3);
            h.assertTrue(rack.items().insertItem(2, late, true).getCount() == 3, "late insertion into a drying lane refused");
            h.assertTrue(rack.rate() >= 500, "sheltered racks always progress: " + rack.rate());
        });
        h.succeedWhen(() -> {
            h.assertTrue(rack.laneState(0) == DryingRackBlockEntity.LANE_DONE && rack.laneState(2) == DryingRackBlockEntity.LANE_DONE, "both lanes dry");
            h.assertTrue(rack.items().getStackInSlot(0).is(ModItems.material(Stage.CLEAN, DyeColor.WHITE)) && rack.items().getStackInSlot(0).getCount() == 16, "16 clean white");
            h.assertTrue(rack.items().getStackInSlot(2).is(ModItems.material(Stage.CLEAN, DyeColor.BLACK)) && rack.items().getStackInSlot(2).getCount() == 5, "5 clean black");
        });
    }

    /**
     * Test areas sit underground (correctly sheltered), so this test builds its rack high in open sky above the test
     * column, with the biome there pinned to plains, and removes it afterwards.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "rain")
    public static void rainPausesAnExposedRackWithoutLosingProgress(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        BlockPos rackPos = h.absolutePos(TestSupport.STATION).atY(level.getMaxBuildHeight() - 24);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withPermission(4).withLevel(level),
                String.format("fillbiome %d %d %d %d %d %d minecraft:plains", rackPos.getX() - 2, rackPos.getY() - 4, rackPos.getZ() - 2,
                        rackPos.getX() + 2, rackPos.getY() + 4, rackPos.getZ() + 2));
        level.setBlockAndUpdate(rackPos, ModBlocks.DRYING_RACK.get().defaultBlockState());
        DryingRackBlockEntity rack = (DryingRackBlockEntity) level.getBlockEntity(rackPos);
        rack.items().insertItem(1, TestSupport.material(Stage.WET, DyeColor.YELLOW, 16), false);
        BlockPos above = rackPos.above();
        h.assertTrue(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, above).getY() <= above.getY(),
                "rack open to the sky");
        h.runAfterDelay(60, () -> {
            TextileJob job = rack.job(1);
            h.assertTrue(job != null && job.milliWork > 0, "drying before rain");
            level.setWeatherParameters(0, 12000, true, false);
        });
        long[] atRain = new long[1];
        // The rain level ramps up over about 20 ticks; sample once it counts as raining.
        h.runAfterDelay(120, () -> {
            h.assertTrue(level.isRaining(), "raining");
            h.assertTrue(rack.reason() == DryingRackBlockEntity.REASON_RAIN && rack.rate() == 0, "rain reaches the open rack: reason " + rack.reason()
                    + " biome " + level.getBiome(above).unwrapKey().map(k -> k.location().toString()).orElse("?")
                    + " precipitation " + level.getBiome(above).value().getPrecipitationAt(above));
            atRain[0] = rack.job(1).milliWork;
        });
        h.runAfterDelay(200, () -> {
            TextileJob job = rack.job(1);
            h.assertTrue(job.milliWork == atRain[0], "paused: no progress, none lost (" + job.milliWork + " vs " + atRain[0] + ")");
            h.assertTrue(job.milliWork > 0 && job.state == JobState.RUNNING, "progress kept, lane still drying");
            level.setWeatherParameters(12000, 0, false, false);
            level.removeBlockEntity(rackPos);
            level.setBlockAndUpdate(rackPos, Blocks.AIR.defaultBlockState());
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void partialLaneBundlesAndReinstallsOnce(GameTestHelper h) {
        DryingRackBlockEntity rack = TestSupport.place(h, ModBlocks.DRYING_RACK.get(), DryingRackBlockEntity.class);
        h.setBlock(TestSupport.STATION.above(2), Blocks.OAK_PLANKS);
        FakePlayer player = TestSupport.fakePlayer(h);
        rack.items().insertItem(3, TestSupport.material(Stage.WET, DyeColor.BROWN, 8), false);
        h.runAfterDelay(100, () -> {
            long work = rack.job(3).milliWork;
            rack.handleAction(player, StationAction.PACKAGE_LANE_3);
            h.assertTrue(rack.job(3) == null && rack.items().getStackInSlot(3).isEmpty(), "lane emptied");
            ItemStack batch = player.getInventory().items.stream().filter(s -> s.getItem() instanceof UnfinishedTextileBatchItem).findFirst().orElse(ItemStack.EMPTY);
            h.assertFalse(batch.isEmpty(), "one recovery item");
            TextileJob packaged = UnfinishedTextileBatchItem.job(batch);
            h.assertTrue(packaged != null && packaged.milliWork == work && packaged.reserved.get(0).getCount() == 8, "progress and fleece travel together");
            // Reinstall into lane 0 of the same rack (a lane hit at the top).
            BlockHitResult top = new BlockHitResult(Vec3.atCenterOf(h.absolutePos(TestSupport.STATION)).add(0, 0.4, 0), Direction.NORTH, h.absolutePos(TestSupport.STATION), false);
            player.setItemInHand(InteractionHand.MAIN_HAND, batch);
            rack.use(player, InteractionHand.MAIN_HAND, top);
            h.assertTrue(player.getMainHandItem().isEmpty(), "batch consumed by installation");
            h.assertTrue(rack.job(0) != null && rack.job(0).milliWork == work, "installed with its progress");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void automationFacesFollowThePolicy(GameTestHelper h) {
        WashTubBlockEntity tub = tub(h);
        IItemHandler top = tub.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(IllegalStateException::new);
        IItemHandler bottom = tub.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElseThrow(IllegalStateException::new);
        h.assertTrue(top.insertItem(0, TestSupport.material(Stage.RAW, DyeColor.WHITE, 4), true).isEmpty(), "top accepts raw fleece in wash mode (simulated)");
        h.assertTrue(tub.items().getStackInSlot(Slots.TUB_INPUT).isEmpty(), "simulation is side-effect-free");
        h.assertTrue(top.insertItem(0, TestSupport.material(Stage.CLEAN, DyeColor.WHITE, 4), true).getCount() == 4, "wash mode refuses clean fleece");
        h.assertTrue(top.insertItem(0, new ItemStack(ModItems.UNFINISHED_TEXTILE_BATCH.get()), true).getCount() == 1, "recovery items are never inputs");
        tub.items().setStackInSlot(Slots.TUB_OUT_A, TestSupport.material(Stage.WET, DyeColor.WHITE, 5));
        h.assertTrue(bottom.extractItem(0, 64, false).getCount() == 5, "bottom extracts output");
        h.assertTrue(tub.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).isPresent(), "water on the sides");
        h.assertFalse(tub.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.DOWN).isPresent(), "no water from below");
        // The wheel's tool face accepts carders only while idle, and a reserved tool is unreachable.
        BlockPos wheelPos = new BlockPos(1, 1, 1);
        h.setBlock(wheelPos, ModBlocks.SPINNING_WHEEL.get());
        SpinningWheelBlockEntity wheel = (SpinningWheelBlockEntity) h.getBlockEntity(wheelPos);
        IItemHandler side = wheel.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.EAST).orElseThrow(IllegalStateException::new);
        h.assertTrue(side.insertItem(0, new ItemStack(Items.SHEARS), true).getCount() == 1, "side refuses non-carders");
        h.assertTrue(side.insertItem(0, new ItemStack(ModItems.HAND_CARDERS.get()), false).isEmpty(), "side accepts carders");
        h.assertTrue(side.extractItem(0, 1, true).isEmpty(), "tools are never pulled by automation");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void breakingATubDropsOneBatchAndItsInventory(GameTestHelper h) {
        WashTubBlockEntity tub = tub(h);
        tub.tank().fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        tub.items().setStackInSlot(Slots.TUB_INPUT, TestSupport.material(Stage.RAW, DyeColor.GRAY, 20));
        h.assertTrue(tub.start(null, false) == null, "started");
        h.assertTrue(tub.items().getStackInSlot(Slots.TUB_INPUT).getCount() == 4, "16 reserved, 4 staged");
        tub.onStationRemoved();
        tub.onStationRemoved(); // a duplicate callback does nothing
        h.destroyBlock(TestSupport.STATION);
        h.runAfterDelay(2, () -> {
            List<ItemEntity> drops = TestSupport.itemsAround(h, TestSupport.STATION, 2);
            long batches = drops.stream().filter(e -> e.getItem().getItem() instanceof UnfinishedTextileBatchItem).count();
            h.assertTrue(batches == 1, "exactly one recovery item: " + batches);
            h.assertTrue(TestSupport.count(drops, ModItems.material(Stage.RAW, DyeColor.GRAY)) == 4, "staged fleece dropped");
            TextileJob job = drops.stream().filter(e -> e.getItem().getItem() instanceof UnfinishedTextileBatchItem)
                    .map(e -> UnfinishedTextileBatchItem.job(e.getItem())).findFirst().orElseThrow();
            h.assertTrue(job.reserved.get(0).getCount() == 16 && job.state == JobState.RUNNING, "ledger intact in the bundle");
            h.succeed();
        });
    }
}
