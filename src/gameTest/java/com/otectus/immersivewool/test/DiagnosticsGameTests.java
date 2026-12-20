package com.otectus.immersivewool.test;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.registry.ModBlocks;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Operator commands, more automation faces, and the 256-station workshop benchmark (spec 14). */
@GameTestHolder(ImmersiveWool.MOD_ID)
@PrefixGameTestTemplate(false)
public class DiagnosticsGameTests {
    @GameTest(template = "empty")
    public static void operatorCommandsRun(GameTestHelper h) throws Exception {
        var server = h.getLevel().getServer();
        var source = server.createCommandSourceStack().withSuppressedOutput().withPermission(4).withLevel(h.getLevel());
        var dispatcher = server.getCommands().getDispatcher();
        h.assertTrue(dispatcher.execute("immersivewool report", source) == 1, "report");
        h.assertTrue(dispatcher.execute("immersivewool sources", source) == 1, "sources");
        h.assertTrue(dispatcher.execute("immersivewool sessions", source) >= 0, "sessions");
        var player = server.createCommandSourceStack().withSuppressedOutput().withPermission(0);
        h.assertFalse(dispatcher.getRoot().getChild("immersivewool").getChild("report").canUse(player), "report is operator-only");
        h.assertTrue(dispatcher.getRoot().getChild("immersivewool").getChild("practice").canUse(player), "practice is for everyone");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void rackAndLoomFacesFollowThePolicy(GameTestHelper h) {
        DryingRackBlockEntity rack = TestSupport.place(h, ModBlocks.DRYING_RACK.get(), DryingRackBlockEntity.class);
        IItemHandler top = rack.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(IllegalStateException::new);
        IItemHandler bottom = rack.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElseThrow(IllegalStateException::new);
        h.assertTrue(top.insertItem(0, TestSupport.material(Stage.WET, DyeColor.RED, 20), false).getCount() == 4, "a lane takes 16");
        h.assertTrue(top.insertItem(0, TestSupport.material(Stage.WET, DyeColor.BLUE, 1), true).getCount() == 1, "no mixing colours in a lane");
        h.assertTrue(top.insertItem(1, TestSupport.material(Stage.RAW, DyeColor.RED, 1), true).getCount() == 1, "raw fleece refused");
        h.assertTrue(bottom.extractItem(0, 64, true).isEmpty(), "loading lanes are not output");
        rack.items().setStackInSlot(3, TestSupport.material(Stage.CLEAN, DyeColor.RED, 7));
        h.assertTrue(bottom.extractItem(3, 64, false).getCount() == 7, "finished fleece extracts");
        BlockPos loomPos = new BlockPos(1, 1, 1);
        h.setBlock(loomPos, ModBlocks.WEAVERS_LOOM.get());
        WeaversLoomBlockEntity loom = (WeaversLoomBlockEntity) h.getBlockEntity(loomPos);
        IItemHandler loomTop = loom.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(IllegalStateException::new);
        h.assertTrue(loomTop.insertItem(0, TestSupport.yarn(DyeColor.RED, YarnGrade.FINE, 8), false).isEmpty(), "yarn on top");
        h.assertTrue(loomTop.insertItem(1, new ItemStack(Items.STRING, 4), false).isEmpty(), "string on top");
        h.assertTrue(loomTop.insertItem(2, new ItemStack(Items.WHITE_WOOL, 1), true).getCount() == 1, "wool is not a loom input");
        h.succeed();
    }

    /**
     * 256 loaded stations: 64 of each kind, a quarter of tubs and racks working. Measures the cost of one server tick
     * of all their tickers and the size of their client update payloads, and records both. No pass threshold: the
     * spec asks for a recorded baseline, not an invented target.
     */
    @GameTest(template = "bench", timeoutTicks = 200, batch = "benchmark")
    public static void workshopOf256Stations(GameTestHelper h) throws Exception {
        List<StationBlockEntity> stations = new ArrayList<>();
        Block[] kinds = {ModBlocks.WASH_TUB.get(), ModBlocks.DRYING_RACK.get(), ModBlocks.SPINNING_WHEEL.get(), ModBlocks.WEAVERS_LOOM.get()};
        int working = 0;
        for (int i = 0; i < 256; i++) {
            BlockPos pos = new BlockPos(i % 16, 1, i / 16);
            h.setBlock(pos, kinds[i % 4]);
            StationBlockEntity station = (StationBlockEntity) h.getBlockEntity(pos);
            stations.add(station);
            if (i % 16 == 0 && station instanceof WashTubBlockEntity tub) {
                tub.tank().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
                tub.items().setStackInSlot(Slots.TUB_INPUT, TestSupport.material(Stage.RAW, DyeColor.WHITE, 16));
                if (tub.start(null, false) == null) working++;
            } else if (i % 16 == 1 && station instanceof DryingRackBlockEntity rack) {
                for (int lane = 0; lane < Slots.RACK_LANES; lane++) rack.items().insertItem(lane, TestSupport.material(Stage.WET, DyeColor.GRAY, 16), false);
                working++;
            }
        }
        // Warm up, then time 100 ticks of every station's ticker.
        for (int i = 0; i < 20; i++) for (StationBlockEntity s : stations) StationBlockEntity.serverTick(h.getLevel(), s.getBlockPos(), s.getBlockState(), s);
        long start = System.nanoTime();
        int ticks = 100;
        for (int i = 0; i < ticks; i++) for (StationBlockEntity s : stations) StationBlockEntity.serverTick(h.getLevel(), s.getBlockPos(), s.getBlockState(), s);
        double perTickMicros = (System.nanoTime() - start) / 1000.0 / ticks;
        long bytes = 0;
        int max = 0;
        for (StationBlockEntity s : stations) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            NbtIo.write(s.getUpdateTag(), new DataOutputStream(buffer));
            bytes += buffer.size();
            max = Math.max(max, buffer.size());
        }
        String report = String.format("256 stations (%d working): %.1f us per server tick for all tickers (%.2f us per station); "
                + "update payload avg %d bytes, max %d bytes; visual updates are rate-limited to one per station per 10 ticks",
                working, perTickMicros, perTickMicros / 256, bytes / 256, max);
        ImmersiveWool.LOGGER.info("Immersive Wool benchmark: {}", report);
        Files.writeString(Path.of("benchmark-results.txt"), report + System.lineSeparator());
        h.assertTrue(working == 32, "32 stations working: " + working);
        h.succeed();
    }
}
