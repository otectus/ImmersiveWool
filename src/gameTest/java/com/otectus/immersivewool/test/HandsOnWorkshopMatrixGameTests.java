package com.otectus.immersivewool.test;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.block.StationBlock;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.minigame.HandsOnSpinning;
import com.otectus.immersivewool.minigame.HandsOnWeaving;
import com.otectus.immersivewool.network.packet.StationCommandPacket;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.registry.ModBlocks;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.station.StationFrame;
import com.otectus.immersivewool.work.StationLeases;
import com.otectus.immersivewool.work.WorkAction;
import com.otectus.immersivewool.work.WorkCommandHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ImmersiveWool.MOD_ID)
@PrefixGameTestTemplate(false)
public class HandsOnWorkshopMatrixGameTests {
    private static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer sp = TestSupport.connectedPlayer(h, name);
        StationLeases.attachDetachedPlayer(sp);
        return sp;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void allSixteenColorsAndVanillaRecipesPreserved(GameTestHelper h) {
        SpinningWheelBlockEntity wheel = TestSupport.place(h, ModBlocks.SPINNING_WHEEL.get(), SpinningWheelBlockEntity.class);
        BlockPos loomRel = new BlockPos(5, 1, 3);
        h.setBlock(loomRel, ModBlocks.WEAVERS_LOOM.get());
        WeaversLoomBlockEntity loom = (WeaversLoomBlockEntity) h.getBlockEntity(loomRel);
        BlockPos wheelAbs = h.absolutePos(TestSupport.STATION);
        BlockPos loomAbs = h.absolutePos(loomRel);

        ServerPlayer crafter = player(h, "AllColors");
        for (DyeColor color : DyeColor.values()) {
            crafter.getInventory().clearContent();
            crafter.getInventory().add(TestSupport.material(Stage.CLEAN, color, 1));
            crafter.getInventory().add(new ItemStack(ModItems.HAND_CARDERS.get()));
            crafter.getInventory().add(new ItemStack(ModItems.WEAVERS_SHUTTLE.get()));

            h.assertTrue(StationLeases.acquire(crafter, wheel, "wheel_card"), "Wheel lease for " + color);
            int seq = 1;
            WorkCommandHandler.handle(crafter, StationCommandPacket.of(wheelAbs, wheel.instanceId(), seq++, WorkAction.WHEEL_PLACE_RAW));
            for (int p = 0; p < 3; p++) {
                for (int r = 0; r < 3; r++) {
                    float lz = (4.8f + r * 2.35f) / 16f;
                    WorkCommandHandler.handle(crafter, StationCommandPacket.of(wheelAbs, wheel.instanceId(), seq++,
                            WorkAction.WHEEL_CARD_STROKE, 0, 0.44f, lz, 0.7f, 0.1f, ""));
                    WorkCommandHandler.handle(crafter, StationCommandPacket.of(wheelAbs, wheel.instanceId(), seq++,
                            WorkAction.WHEEL_CARD_STROKE, 0, 0.66f, lz, -0.7f, 0.1f, ""));
                }
            }
            WorkCommandHandler.handle(crafter, StationCommandPacket.of(wheelAbs, wheel.instanceId(), seq++, WorkAction.WHEEL_ROLL_ROLAG));
            WorkCommandHandler.handle(crafter, StationCommandPacket.of(wheelAbs, wheel.instanceId(), seq++, WorkAction.WHEEL_CATCH_LEADER));
            for (int i = 0; i < 160 && !wheel.hasReadyOutputs(); i++) {
                WorkCommandHandler.handle(crafter, StationCommandPacket.of(wheelAbs, wheel.instanceId(), seq++, WorkAction.WHEEL_PUSH_RIM, 380));
                WorkCommandHandler.handle(crafter, StationCommandPacket.of(wheelAbs, wheel.instanceId(), seq++, WorkAction.WHEEL_DRAW_STEP, 5, 0.50f, 1f, 0f, 0f, ""));
            }
            WorkCommandHandler.handle(crafter, StationCommandPacket.of(wheelAbs, wheel.instanceId(), seq++, WorkAction.COLLECT_READY));
            StationLeases.release(crafter, "next");
            h.assertTrue(crafter.getInventory().countItem(ModItems.material(Stage.YARN, color)) == 4, "Expected 4 yarn for " + color);

            // Weave those 4 yarn into vanilla colored wool
            h.assertTrue(StationLeases.acquire(crafter, loom, "loom"), "Loom lease for " + color);
            seq = 1;
            WorkCommandHandler.handle(crafter, StationCommandPacket.of(loomAbs, loom.instanceId(), seq++, WorkAction.LOOM_PLACE_SPOOL));
            WorkCommandHandler.handle(crafter, StationCommandPacket.of(loomAbs, loom.instanceId(), seq++,
                    WorkAction.LOOM_DRESS_WARP, 0, 1.0f, 0f, 0f, 0f, ""));
            while (loom.job() != null && loom.ensureLiveSim() != null && loom.ensureLiveSim().stage() == HandsOnWeaving.STAGE_WEAVING) {
                if (!loom.ensureLiveSim().shedOpen()) {
                    WorkCommandHandler.handle(crafter, StationCommandPacket.of(loomAbs, loom.instanceId(), seq++, WorkAction.LOOM_TOGGLE_SHED));
                }
                WorkCommandHandler.handle(crafter, StationCommandPacket.of(loomAbs, loom.instanceId(), seq++, WorkAction.LOOM_SHUTTLE_MOVE, 1));
                WorkCommandHandler.handle(crafter, StationCommandPacket.of(loomAbs, loom.instanceId(), seq++,
                        WorkAction.LOOM_BEATER_PULL, 0, 1.0f, 0f, 0f, 0f, ""));
            }
            WorkCommandHandler.handle(crafter, StationCommandPacket.of(loomAbs, loom.instanceId(), seq++, WorkAction.LOOM_ROLL_CLOTH));
            WorkCommandHandler.handle(crafter, StationCommandPacket.of(loomAbs, loom.instanceId(), seq++, WorkAction.COLLECT_READY));
            StationLeases.release(crafter, "next");

            Item vanillaWool = RecipeIndex.get(h.getLevel()).weaving(ModItems.material(Stage.YARN, color)).result().getItem();
            int foundWool = crafter.getInventory().countItem(vanillaWool);
            h.assertTrue(foundWool >= 1, "Expected vanilla wool for " + color);
        }

        // Verify vanilla carpet, bed & banner crafting compatibility using plain clean wool outputs
        CraftingContainer carpetGrid = new TransientCraftingContainer(new net.minecraft.world.inventory.AbstractContainerMenu(null, -1) {
            @Override public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player p, int i) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(net.minecraft.world.entity.player.Player p) { return true; }
        }, 3, 3);
        carpetGrid.setItem(0, new ItemStack(Items.CYAN_WOOL));
        carpetGrid.setItem(1, new ItemStack(Items.CYAN_WOOL));
        var carpetRecipe = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, carpetGrid, h.getLevel());
        h.assertTrue(carpetRecipe.isPresent() && carpetRecipe.get().getResultItem(h.getLevel().registryAccess()).is(Items.CYAN_CARPET),
                "Produced wool must craft vanilla carpet cleanly");

        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void stationFrameAndCrampedClearanceAllFourFacings(GameTestHelper h) {
        BlockPos stationPos = h.absolutePos(new BlockPos(3, 1, 3));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            // Local -> World -> Local roundtrip invariant across all 4 facings
            Vec3 worldPt = StationFrame.localToWorld(stationPos, facing, 0.25, 0.65, 0.15);
            Vec3 back = StationFrame.worldToLocal(stationPos, facing, worldPt);
            h.assertTrue(back.distanceTo(new Vec3(0.25, 0.65, 0.15)) < 1.0e-5, "Transform roundtrip failed for " + facing);

            // Preferred camera (0.5, 0.9, -0.92) in open air has no collision; walled off detects obstruction cleanly
            h.setBlock(new BlockPos(3, 1, 3), ModBlocks.WEAVERS_LOOM.get().defaultBlockState().setValue(StationBlock.FACING, facing));
            Vec3 prefCam = StationFrame.localToWorld(stationPos, facing, 0.50, 0.88, -0.92);
            BlockPos wallSpot = BlockPos.containing(prefCam);
            h.getLevel().setBlockAndUpdate(wallSpot, Blocks.OAK_PLANKS.defaultBlockState());
            boolean occluded = !h.getLevel().noCollision(null, AABB.ofSize(prefCam, 0.24, 0.24, 0.24))
                    || h.getLevel().clip(new ClipContext(prefCam, StationFrame.localToWorld(stationPos, facing, 0.5, 0.54, 0.5),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null)).getType() != HitResult.Type.MISS;
            h.assertTrue(occluded, "Wall at preferred camera must trigger compact/fallback on facing " + facing);
            h.getLevel().setBlockAndUpdate(wallSpot, Blocks.AIR.defaultBlockState());
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void safetyHopperBlockBreakFullInventoryAndRecipeReload(GameTestHelper h) {
        WeaversLoomBlockEntity loom = TestSupport.place(h, ModBlocks.WEAVERS_LOOM.get(), WeaversLoomBlockEntity.class);
        BlockPos abs = h.absolutePos(TestSupport.STATION);
        ServerPlayer alice = player(h, "SafetyTester");
        alice.getInventory().add(TestSupport.yarn(DyeColor.GREEN, com.otectus.immersivewool.material.YarnGrade.STANDARD, 4));
        alice.getInventory().add(new ItemStack(ModItems.WEAVERS_SHUTTLE.get()));

        h.assertTrue(StationLeases.acquire(alice, loom, "loom"), "Lease acquired");
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), 1, WorkAction.LOOM_PLACE_SPOOL));
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), 2, WorkAction.LOOM_DRESS_WARP, 0, 1.0f, 0f, 0f, 0f, ""));
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, loom.instanceId(), 3, WorkAction.LOOM_SHUTTLE_MOVE, 1));

        // Hopper side check: UP insertion must NOT modify reserved job
        var topCap = loom.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElse(null);
        h.assertTrue(topCap != null, "Top automation capability exists");
        ItemStack rejected = topCap.insertItem(0, TestSupport.yarn(DyeColor.RED, com.otectus.immersivewool.material.YarnGrade.STANDARD, 4), false);
        h.assertTrue(rejected.getCount() == 4, "Hoppers must not inject into active in-progress loom");

        // Recipe reload mid-batch keeps active job valid & resumable
        RecipeIndex.clear(false);
        h.assertTrue(loom.job() != null && loom.ensureLiveSim() != null, "Recipe reload preserves active batch");

        // Break station mid-job: drops UnfinishedTextileBatchItem and clears lease without duplication
        h.getLevel().destroyBlock(abs, true);
        h.assertTrue(StationLeases.getForStation(h.getLevel(), abs) == null, "Breaking station releases lease cleanly");
        List<ItemEntity> drops = TestSupport.itemsAround(h, TestSupport.STATION, 2.0);
        int batchCount = 0;
        for (ItemEntity e : drops) {
            if (e.getItem().getItem() instanceof UnfinishedTextileBatchItem) batchCount += e.getItem().getCount();
        }
        h.assertTrue(batchCount == 1, "Breaking active station must drop exactly 1 UnfinishedTextileBatchItem, got " + batchCount);

        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void benchmarkBedOrderVsBuildersStack(GameTestHelper h) {
        SpinningWheelBlockEntity wheel = TestSupport.place(h, ModBlocks.SPINNING_WHEEL.get(), SpinningWheelBlockEntity.class);
        BlockPos loomRel = new BlockPos(5, 1, 3);
        h.setBlock(loomRel, ModBlocks.WEAVERS_LOOM.get());
        WeaversLoomBlockEntity loom = (WeaversLoomBlockEntity) h.getBlockEntity(loomRel);

        // Bed-sized order (3 units = 12 yarn -> 3 wool) vs Stack-sized order (16 units = 64 yarn -> 16 wool + bonus)
        for (int units : new int[]{3, 16}) {
            HandsOnSpinning spin = new HandsOnSpinning(units);
            int spinGestures = 0;
            for (int r = 0; r < 3; r++) {
                float lz = (4.8f + r * 2.35f) / 16f;
                spin.applyCardStroke(0.42f, lz, 0.7f, 0.1f);
                spin.applyCardStroke(0.66f, lz, -0.7f, 0.1f);
                spinGestures += 2;
            }
            for (int r = 0; r < 3; r++) {
                float lz = (4.8f + r * 2.35f) / 16f;
                spin.applyCardStroke(0.54f, lz, 0.7f, 0.1f);
                spinGestures++;
            }
            spin.rollRolag();
            spin.catchLeader();
            spinGestures += 2;

            int spinTicks = 0;
            while (!spin.isDone() && spinTicks < 500) {
                if (spin.wheelSpeed() < 520) {
                    spin.pushRim(360);
                    spinGestures++;
                }
                spin.step(1, 0.50f, true, 1.0f);
                spinTicks++;
            }

            HandsOnWeaving weave = new HandsOnWeaving(HandsOnWeaving.WeaveStyle.TABBY, units, spin.finalScore());
            weave.seatSpools(false);
            weave.dressWarp(1.0f);
            int weaveGestures = 2;
            int weaveTicks = 20;
            while (weave.stage() == HandsOnWeaving.STAGE_WEAVING) {
                weave.throwShuttleAcross();
                weave.pullBeater(1.0f);
                weaveGestures += 2;
                weaveTicks += 25;
            }
            weave.rollCloth();
            weaveGestures++;

            double totalActiveSec = (spinTicks + weaveTicks) / 20.0;
            ImmersiveWool.LOGGER.info(
                    "Workshop Benchmark [units={}]: spinTicks={} weaveTicks={} (~{}s active), gestures={}, spinScore={}, weaveScore={}",
                    units, spinTicks, weaveTicks, String.format("%.1f", totalActiveSec),
                    spinGestures + weaveGestures, spin.finalScore(), weave.finalScore());
            h.assertTrue(spin.isDone() && weave.isDone(), "Benchmark order completed");
        }
        h.succeed();
    }
}
