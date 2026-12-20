package com.otectus.immersivewool.test;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.harvest.HarvestContext;
import com.otectus.immersivewool.harvest.HarvestConversion;
import com.otectus.immersivewool.harvest.HarvestPath;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.minigame.DryingMath;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ImmersiveWool.MOD_ID)
@PrefixGameTestTemplate(false)
public class HandsOnPrepGameTests {
    private static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer sp = TestSupport.connectedPlayer(h, name);
        StationLeases.attachDetachedPlayer(sp);
        return sp;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void washTubDyePreviewCancelsCleanlyAndDunkFinishes(GameTestHelper h) {
        WashTubBlockEntity tub = TestSupport.place(h, ModBlocks.WASH_TUB.get(), WashTubBlockEntity.class);
        BlockPos abs = h.absolutePos(TestSupport.STATION);
        ServerPlayer alice = player(h, "TubTester");
        alice.getInventory().add(new ItemStack(Items.WATER_BUCKET, 2));
        alice.getInventory().add(TestSupport.material(Stage.CLEAN, DyeColor.WHITE, 2));
        alice.getInventory().add(new ItemStack(Items.CYAN_DYE, 3));

        h.assertTrue(StationLeases.acquire(alice, tub, "tub"), "Acquire tub lease");
        int seq = 1;
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, tub.instanceId(), seq++, WorkAction.TUB_FILL_WATER));
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, tub.instanceId(), seq++, WorkAction.TUB_FILL_WATER));
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, tub.instanceId(), seq++, WorkAction.TUB_INSERT_WOOL));

        // Stage dye in rim cup WITHOUT committing; verify cost/color preview and exact cancel return
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, tub.instanceId(), seq++, WorkAction.TUB_STAGE_DYE));
        h.assertTrue(tub.mode() == WashTubBlockEntity.MODE_DYE, "Tub mode should switch to DYE for preview");
        h.assertTrue(tub.job() == null, "Staging dye must not consume or commit batch before dunking");
        h.assertTrue(!tub.inventory().getStackInSlot(Slots.TUB_DYE).isEmpty(), "Dye rests in rim cup");

        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, tub.instanceId(), seq++, WorkAction.TUB_CLEAR_DYE));
        h.assertTrue(tub.inventory().getStackInSlot(Slots.TUB_DYE).isEmpty(), "Clear dye empties rim cup");
        int dyeReturned = alice.getInventory().countItem(Items.CYAN_DYE);
        h.assertTrue(dyeReturned == 3, "Cancel must return exact 3 cyan dye untouched, got " + dyeReturned);

        // Re-stage cyan dye and dunk to dye clean white fleece -> cyan wet fleece
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, tub.instanceId(), seq++, WorkAction.TUB_STAGE_DYE));
        for (int i = 0; i < 6 && !tub.hasReadyOutputs(); i++) {
            WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, tub.instanceId(), seq++,
                    WorkAction.TUB_SUBMERGE_STEP, 0, 0.85f, 0f, 0f, 0f, ""));
        }
        h.assertTrue(tub.hasReadyOutputs(), "Submerging presses should complete dyed batch");
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, tub.instanceId(), seq++, WorkAction.TUB_LIFT_DRAIN));
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, tub.instanceId(), seq++, WorkAction.TUB_TAKE_OUTPUT));

        int cyanClean = alice.getInventory().countItem(ModItems.material(Stage.CLEAN, DyeColor.CYAN));
        h.assertTrue(cyanClean == 2, "Expected 2 cyan_clean_fleece output, got " + cyanClean);

        StationLeases.release(alice, "done");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void dryingRackDriesPassivelyWhileUnfocusedAndCollectsCleanly(GameTestHelper h) {
        DryingRackBlockEntity rack = TestSupport.place(h, ModBlocks.DRYING_RACK.get(), DryingRackBlockEntity.class);
        BlockPos abs = h.absolutePos(TestSupport.STATION);
        ServerPlayer alice = player(h, "RackTester");
        alice.getInventory().add(TestSupport.material(Stage.WET, DyeColor.RED, 2));

        h.assertTrue(StationLeases.acquire(alice, rack, "rack"), "Acquire rack lease");
        WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, rack.instanceId(), 1, WorkAction.RACK_HANG_LANE, 1));
        h.assertFalse(rack.inventory().getStackInSlot(1).isEmpty(), "Wet fleece hangs in lane 1");

        // Release focus completely while rack dries passively in the background
        StationLeases.release(alice, "away");
        h.assertTrue(StationLeases.getForStation(h.getLevel(), abs) == null, "No focus lease held while player is away");

        // Wait past SETTLE_TICKS (40) + one sample interval (20) using real game ticks
        h.runAfterDelay(65, () -> {
            h.assertTrue(rack.job(1) != null, "Rack should begin passive drying automatically while unfocused");
            rack.job(1).milliWork = rack.job(1).requiredMilliWork;
            rack.requestSample();
            h.runAfterDelay(25, () -> {
                h.assertTrue(rack.laneState(1) == DryingRackBlockEntity.LANE_DONE, "Rack should finish passive drying unfocused");
                h.assertTrue(StationLeases.acquire(alice, rack, "rack"), "Re-focus rack to lift dry fleece");
                WorkCommandHandler.handle(alice, StationCommandPacket.of(abs, rack.instanceId(), 1, WorkAction.RACK_TAKE_LANE, 1));
                int redClean = alice.getInventory().countItem(ModItems.material(Stage.CLEAN, DyeColor.RED));
                h.assertTrue(redClean == 2, "Expected 2 red_clean_fleece after drying, got " + redClean);

                StationLeases.release(alice, "done");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void gatheringPreservesSheepColorAndNonWoolDrops(GameTestHelper h) {
        Sheep sheep = EntityType.SHEEP.create(h.getLevel());
        h.assertTrue(sheep != null, "Sheep spawns");
        sheep.setColor(DyeColor.MAGENTA);
        BlockPos abs = h.absolutePos(TestSupport.STATION);
        sheep.setPos(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5);

        ItemStack bonusDrop = new ItemStack(Items.MUTTON, 2);
        HarvestConversion.Result res = HarvestConversion.convert(
                new HarvestContext(sheep, HarvestPath.FORGE_SHEAR, null),
                List.of(new ItemStack(Items.MAGENTA_WOOL, 2), bonusDrop.copy())
        );
        h.assertTrue(res.changed(), "Shearing magenta sheep converts vanilla magenta wool drop");
        h.assertTrue(res.drops().get(0).is(ModItems.material(Stage.RAW, DyeColor.MAGENTA)), "Must become magenta raw fleece");
        h.assertTrue(res.drops().get(0).getCount() == 2, "Exact wool drop count preserved");
        h.assertTrue(ItemStack.matches(res.drops().get(1), bonusDrop), "Other drops untouched");
        h.succeed();
    }
}
