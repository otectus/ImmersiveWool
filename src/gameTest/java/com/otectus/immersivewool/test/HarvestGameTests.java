package com.otectus.immersivewool.test;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.config.ServerConfig;
import com.otectus.immersivewool.harvest.HarvestContext;
import com.otectus.immersivewool.harvest.HarvestConversion;
import com.otectus.immersivewool.harvest.HarvestPath;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.VanillaColors;
import com.otectus.immersivewool.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Harvest paths: Forge shears, the native/dispenser path, death loot, babies, sheared sheep and COEXIST. */
@GameTestHolder(ImmersiveWool.MOD_ID)
@PrefixGameTestTemplate(false)
public class HarvestGameTests {
    private static Sheep sheep(GameTestHelper h, BlockPos rel, DyeColor color) {
        Sheep sheep = h.spawn(EntityType.SHEEP, rel);
        sheep.setNoAi(true);
        sheep.setColor(color);
        return sheep;
    }

    @GameTest(template = "empty")
    public static void shearsGiveSameColourRawFleeceOnce(GameTestHelper h) {
        FakePlayer player = TestSupport.fakePlayer(h);
        for (DyeColor color : new DyeColor[]{DyeColor.WHITE, DyeColor.LIGHT_BLUE, DyeColor.BLACK, DyeColor.LIGHT_GRAY}) {
            BlockPos rel = new BlockPos(1 + color.getId() % 5, 1, 1 + (color.getId() / 5) % 5);
            Sheep sheep = sheep(h, rel, color);
            ItemStack shears = new ItemStack(Items.SHEARS);
            player.setItemInHand(InteractionHand.MAIN_HAND, shears);
            shears.getItem().interactLivingEntity(shears, player, sheep, InteractionHand.MAIN_HAND);
            h.assertTrue(sheep.isSheared(), "sheared");
            h.assertTrue(shears.getDamageValue() == 1, "one wear charge");
            List<ItemEntity> drops = TestSupport.itemsAround(h, rel, 1.5);
            int fleece = TestSupport.count(drops, ModItems.material(Stage.RAW, color));
            h.assertTrue(fleece >= 1 && fleece <= 3, color + " fleece " + fleece);
            h.assertTrue(TestSupport.count(drops, VanillaColors.wool(color)) == 0, "no wool alongside fleece");
            // A sheared sheep is not shearable again: nothing more drops.
            shears.getItem().interactLivingEntity(shears, player, sheep, InteractionHand.MAIN_HAND);
            h.assertTrue(TestSupport.count(TestSupport.itemsAround(h, rel, 1.5), ModItems.material(Stage.RAW, color)) == fleece, "no double shear");
            h.assertTrue(shears.getDamageValue() == 1, "no wear for a refused shear");
            drops.forEach(ItemEntity::discard);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void babySheepCanNotBeSheared(GameTestHelper h) {
        FakePlayer player = TestSupport.fakePlayer(h);
        Sheep baby = sheep(h, new BlockPos(2, 1, 2), DyeColor.WHITE);
        baby.setAge(-24000);
        ItemStack shears = new ItemStack(Items.SHEARS);
        shears.getItem().interactLivingEntity(shears, player, baby, InteractionHand.MAIN_HAND);
        h.assertFalse(baby.isSheared(), "baby not sheared");
        h.assertTrue(TestSupport.itemsAround(h, new BlockPos(2, 1, 2), 2).isEmpty(), "nothing dropped");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void dispenserUsesTheNativePathAndConvertsToo(GameTestHelper h) {
        BlockPos dispenser = new BlockPos(2, 1, 3);
        h.setBlock(dispenser, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        DispenserBlockEntity be = (DispenserBlockEntity) h.getBlockEntity(dispenser);
        be.setItem(0, new ItemStack(Items.SHEARS));
        Sheep sheep = sheep(h, new BlockPos(3, 1, 3), DyeColor.RED);
        h.setBlock(dispenser.above(), Blocks.REDSTONE_BLOCK);
        h.succeedWhen(() -> {
            h.assertTrue(sheep.isSheared(), "dispenser sheared the sheep");
            List<ItemEntity> drops = TestSupport.itemsAround(h, new BlockPos(3, 1, 3), 2);
            int fleece = TestSupport.count(drops, ModItems.material(Stage.RAW, DyeColor.RED));
            h.assertTrue(fleece >= 1 && fleece <= 3, "red raw fleece from the native path: " + fleece);
            h.assertTrue(TestSupport.count(drops, Items.RED_WOOL) == 0, "no red wool");
            h.assertTrue(be.getItem(0).getDamageValue() == 1, "dispenser shears worn once");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void deathLootConvertsOnlyExistingWool(GameTestHelper h) {
        Sheep woolly = sheep(h, new BlockPos(1, 1, 1), DyeColor.PURPLE);
        Sheep sheared = sheep(h, new BlockPos(5, 1, 1), DyeColor.PURPLE);
        sheared.setSheared(true);
        Sheep baby = sheep(h, new BlockPos(1, 1, 5), DyeColor.PURPLE);
        baby.setAge(-24000);
        woolly.kill();
        sheared.kill();
        baby.kill();
        h.runAfterDelay(2, () -> {
            List<ItemEntity> first = TestSupport.itemsAround(h, new BlockPos(1, 1, 1), 1.5);
            h.assertTrue(TestSupport.count(first, ModItems.material(Stage.RAW, DyeColor.PURPLE)) == 1, "one purple raw fleece from the woolly sheep");
            h.assertTrue(TestSupport.count(first, Items.PURPLE_WOOL) == 0, "no wool");
            h.assertTrue(TestSupport.count(first, Items.MUTTON) + TestSupport.count(first, Items.COOKED_MUTTON) >= 1, "mutton preserved");
            List<ItemEntity> second = TestSupport.itemsAround(h, new BlockPos(5, 1, 1), 1.5);
            h.assertTrue(TestSupport.count(second, ModItems.material(Stage.RAW, DyeColor.PURPLE)) == 0, "sheared sheep: no fleece");
            h.assertTrue(TestSupport.count(second, Items.PURPLE_WOOL) == 0, "sheared sheep: no wool");
            List<ItemEntity> third = TestSupport.itemsAround(h, new BlockPos(1, 1, 5), 1.5);
            h.assertTrue(third.isEmpty(), "baby drops nothing");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void conversionPreservesUnrelatedStacksAndIsIdempotent(GameTestHelper h) {
        Sheep sheep = sheep(h, new BlockPos(2, 1, 2), DyeColor.GREEN);
        ItemStack named = new ItemStack(Items.GREEN_WOOL, 2);
        named.setHoverName(net.minecraft.network.chat.Component.literal("Keep me"));
        List<ItemStack> drops = List.of(new ItemStack(Items.GREEN_WOOL, 3), new ItemStack(Items.MUTTON, 2), named,
                new ItemStack(ModItems.material(Stage.RAW, DyeColor.GREEN), 1));
        HarvestConversion.Result result = HarvestConversion.convert(new HarvestContext(sheep, HarvestPath.FORGE_SHEAR, null), drops);
        h.assertTrue(result.converted() == 3, "only the plain wool converts");
        h.assertTrue(result.drops().get(0).is(ModItems.material(Stage.RAW, DyeColor.GREEN)) && result.drops().get(0).getCount() == 3, "count preserved");
        h.assertTrue(result.drops().get(1) == drops.get(1), "mutton untouched");
        h.assertTrue(result.drops().get(2) == named, "wool with metadata untouched");
        h.assertTrue(result.drops().get(3) == drops.get(3), "own fleece is never converted again");
        HarvestConversion.Result again = HarvestConversion.convert(new HarvestContext(sheep, HarvestPath.FORGE_SHEAR, null), result.drops());
        h.assertFalse(again.changed(), "idempotent");
        h.assertTrue(drops.get(0).is(Items.GREEN_WOOL), "input list never mutated");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "coexist")
    public static void coexistModeLeavesVanillaDrops(GameTestHelper h) {
        ServerConfig.ACQUISITION_MODE.set(ServerConfig.AcquisitionMode.COEXIST);
        TestSupport.refreshSettings();
        try {
            FakePlayer player = TestSupport.fakePlayer(h);
            Sheep sheep = sheep(h, new BlockPos(2, 1, 2), DyeColor.ORANGE);
            ItemStack shears = new ItemStack(Items.SHEARS);
            shears.getItem().interactLivingEntity(shears, player, sheep, InteractionHand.MAIN_HAND);
            List<ItemEntity> drops = TestSupport.itemsAround(h, new BlockPos(2, 1, 2), 1.5);
            h.assertTrue(TestSupport.count(drops, Items.ORANGE_WOOL) >= 1, "vanilla wool in COEXIST");
            h.assertTrue(TestSupport.count(drops, ModItems.material(Stage.RAW, DyeColor.ORANGE)) == 0, "no fleece in COEXIST");
        } finally {
            ServerConfig.ACQUISITION_MODE.set(ServerConfig.AcquisitionMode.REPLACE_SUPPORTED);
            TestSupport.refreshSettings();
        }
        h.succeed();
    }
}
