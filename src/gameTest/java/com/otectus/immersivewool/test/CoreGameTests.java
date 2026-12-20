package com.otectus.immersivewool.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.command.WoolCommands;
import com.otectus.immersivewool.compat.extrasteps.ExternalColors;
import com.otectus.immersivewool.config.ServerConfig;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.data.WoolDataReader;
import com.otectus.immersivewool.event.StringRecipeRouting;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.VanillaColors;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.recipe.UnravelingRecipe;
import com.otectus.immersivewool.recipe.WeavingRecipe;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.registry.ModRecipeSerializers;
import com.otectus.immersivewool.registry.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** Registry, data, recipe economy and persistence invariants against the real loaded data. */
@GameTestHolder(ImmersiveWool.MOD_ID)
@PrefixGameTestTemplate(false)
public class CoreGameTests {
    @GameTest(template = "empty")
    public static void sixtyFourMaterialItemsWithExplicitColours(GameTestHelper h) {
        int count = 0;
        for (Stage stage : Stage.values()) {
            for (DyeColor color : DyeColor.values()) {
                var item = ModItems.material(stage, color);
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                h.assertTrue(id.equals(ImmersiveWool.id(color.getName() + "_" + stage.suffix())), "id " + id);
                h.assertTrue(item instanceof MaterialItem m && m.stage() == stage && m.color() == color, "stage/colour " + id);
                h.assertTrue(new ItemStack(item).getMaxStackSize() == 64, "stacks to 64");
                h.assertTrue(new ItemStack(item).is(switch (stage) {
                    case RAW -> ModTags.RAW_FLEECE;
                    case WET -> ModTags.WET_FLEECE;
                    case CLEAN -> ModTags.CLEAN_FLEECE;
                    case YARN -> ModTags.YARN;
                }), "stage tag " + id);
                h.assertFalse(new ItemStack(item).is(net.minecraft.tags.ItemTags.WOOL), "never minecraft:wool " + id);
                count++;
            }
        }
        h.assertTrue(count == 64, "64 materials");
        h.assertTrue(new ItemStack(ModItems.UNFINISHED_TEXTILE_BATCH.get()).getMaxStackSize() == 1, "batch unstackable");
        h.assertTrue(new ItemStack(ModItems.HAND_CARDERS.get()).getMaxDamage() == 192, "carders durability");
        h.assertTrue(new ItemStack(ModItems.WEAVERS_SHUTTLE.get()).getMaxDamage() == 192, "shuttle durability");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyColourHasTheCompleteChain(GameTestHelper h) {
        RecipeIndex index = RecipeIndex.get(h.getLevel());
        h.assertTrue(index.coverageGaps().isEmpty(), "coverage gaps: " + index.coverageGaps());
        h.assertTrue(index.problems().isEmpty(), "built-in recipe problems: " + index.problems());
        for (DyeColor color : DyeColor.values()) {
            h.assertTrue(index.washing(ModItems.material(Stage.RAW, color)).waterPerUnit() == 250, "250 mB");
            h.assertTrue(index.washing(ModItems.material(Stage.RAW, color)).durationTicks() == 160, "160 ticks");
            h.assertTrue(index.drying(ModItems.material(Stage.WET, color)).workTicks() == 600, "600 work");
            h.assertTrue(index.spinning(ModItems.material(Stage.CLEAN, color)).result().getCount() == 4, "4 yarn");
            WeavingRecipe weave = index.weaving(ModItems.material(Stage.YARN, color));
            h.assertTrue(weave.inputCount() == 4 && weave.result().is(VanillaColors.wool(color)), "4 yarn -> 1 wool");
            h.assertTrue(weave.yieldPolicy() == WeavingRecipe.YieldPolicy.ARTISAN_WOOL, "artisan");
            for (DyeColor target : DyeColor.values()) {
                var dyed = index.dyeing(ModItems.material(Stage.YARN, color), VanillaColors.dye(target));
                h.assertTrue(dyed != null && dyed.result().is(ModItems.material(Stage.YARN, target)), "dye yarn " + color + "->" + target);
                h.assertTrue(index.dyeColor(VanillaColors.dye(target)) == target, "dye colour " + target);
            }
        }
        h.assertTrue(WoolData.server().spinningProfile(WoolData.DEFAULT_SPINNING) != null, "default spinning profile");
        h.assertTrue(WoolData.server().fiberSources().stream().anyMatch(s -> s.entityIds().contains(new ResourceLocation("minecraft:sheep"))), "sheep source");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void recycledRoutesAreLossyAndStringNeverBecomesYarn(GameTestHelper h) {
        RecipeIndex index = RecipeIndex.get(h.getLevel());
        RecipeManager manager = h.getLevel().getRecipeManager();
        // Yarn -> string is 1:1 (crafting, shapeless).
        for (DyeColor color : DyeColor.values()) {
            boolean found = false;
            for (CraftingRecipe recipe : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
                ItemStack result = recipe.getResultItem(h.getLevel().registryAccess());
                if (result.is(Items.STRING) && recipe.getIngredients().size() == 1 && recipe.getIngredients().get(0).test(TestSupport.material(Stage.YARN, color, 1))) {
                    h.assertTrue(result.getCount() == 1, "yarn -> 1 string");
                    found = true;
                }
            }
            h.assertTrue(found, "yarn to string for " + color);
        }
        // 4 string -> 1 wool -> 2 string; 2 wool -> 3 carpet -> 1 string.
        UnravelingRecipe wool = index.unraveling(Items.WHITE_WOOL);
        h.assertTrue(wool != null && wool.inputCount() == 1 && wool.result().getCount() == 2, "wool -> 2 string");
        UnravelingRecipe carpet = index.unraveling(Items.RED_CARPET);
        h.assertTrue(carpet != null && carpet.inputCount() == 3 && carpet.result().getCount() == 1, "3 carpet -> 1 string");
        h.assertTrue(4 > wool.result().getCount(), "4 string -> 1 wool -> 2 string is lossy");
        h.assertTrue(index.unraveling(Items.STRING) == null && index.unraveling(ModItems.UNFINISHED_TEXTILE_BATCH.get()) == null, "no other unravelling");
        WeavingRecipe string = index.stringWeaving();
        h.assertTrue(string != null && string.yieldPolicy() == WeavingRecipe.YieldPolicy.FIXED, "string weaving is fixed yield");
        // Nothing in the loaded data makes own fleece or yarn from wool, carpet or string.
        List<String> loops = WoolCommands.loopWarnings(h.getLevel().getServer());
        h.assertTrue(loops.isEmpty(), "reverse recipes: " + loops);
        // Washing, drying and dyeing preserve quantity exactly.
        for (DyeColor color : DyeColor.values()) {
            h.assertTrue(index.washing(ModItems.material(Stage.RAW, color)).result().getCount() == 1, "wash 1:1");
            h.assertTrue(index.drying(ModItems.material(Stage.WET, color)).result().getCount() == 1, "dry 1:1");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void artisanYieldIsRejectedOnNonYarnInputs(GameTestHelper h) {
        JsonObject json = JsonParser.parseString("""
                {"type":"immersive_wool:weaving","ingredient":{"item":"minecraft:white_wool"},"input_count":1,
                 "result":{"item":"minecraft:white_wool","count":1},"tool":{"item":"immersive_wool:weavers_shuttle"},
                 "profile":"immersive_wool:default_weaving","yield_policy":"artisan_wool"}""").getAsJsonObject();
        WeavingRecipe recipe = ModRecipeSerializers.WEAVING.get().fromJson(ImmersiveWool.id("test/bad_artisan"), json);
        RecipeManager manager = new RecipeManager(net.minecraftforge.common.crafting.conditions.ICondition.IContext.EMPTY);
        manager.replaceRecipes(List.of(recipe));
        RecipeIndex index = RecipeIndex.get(manager, false);
        h.assertTrue(index.weaving(Items.WHITE_WOOL) == null, "wool-to-wool artisan recipe must be refused");
        h.assertTrue(index.problems().stream().anyMatch(p -> p.contains("artisan_wool")), "reported: " + index.problems());
        RecipeIndex.clear(false);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void ledgersRoundTripAndUnknownDataIsHeldVerbatim(GameTestHelper h) {
        TextileJob job = new TextileJob();
        job.operation = Operation.WEAVING;
        job.state = JobState.SEALED;
        job.reserved.add(TestSupport.yarn(DyeColor.BLUE, YarnGrade.FINE, 16));
        job.tool = new ItemStack(ModItems.WEAVERS_SHUTTLE.get());
        job.resultTemplate = new ItemStack(Items.BLUE_WOOL);
        job.resultCount = 4;
        job.params = com.otectus.immersivewool.minigame.WeavingParams.DEFAULT.toArray();
        job.simState = new int[]{3, 0};
        CompoundTag saved = job.save();
        TextileJob loaded = TextileJob.load(saved);
        h.assertTrue(loaded.save().equals(saved), "round trip");
        h.assertTrue(YarnData.read(loaded.reserved.get(0)).gradeOrStandard() == YarnGrade.FINE, "grade kept");
        // Future schema: held, payload kept byte-for-byte, and saved again unchanged.
        CompoundTag future = saved.copy();
        future.putInt("Schema", 99);
        TextileJob held = TextileJob.load(future);
        h.assertTrue(held.isHeld() && held.heldPayload.equals(future), "future schema held verbatim");
        h.assertTrue(TextileJob.load(held.save()).heldPayload.equals(future), "held payload survives a save");
        // Missing item: held instead of loaded as air.
        CompoundTag missing = saved.copy();
        missing.getList("Reserved", 10).getCompound(0).putString("id", "missing_mod:thread");
        TextileJob missingJob = TextileJob.load(missing);
        h.assertTrue(missingJob.isHeld() && missingJob.heldReason.contains("missing_mod:thread"), "missing item held: " + missingJob.heldReason);
        // A newer yarn grade schema is unsupported, never downgraded.
        ItemStack newer = TestSupport.material(Stage.YARN, DyeColor.RED, 1);
        newer.getOrCreateTagElement(YarnData.ROOT).putInt(YarnData.SCHEMA, 2);
        h.assertFalse(YarnData.read(newer).supported(), "schema 2 yarn unsupported");
        h.assertTrue(YarnData.read(TestSupport.material(Stage.YARN, DyeColor.RED, 1)).gradeOrStandard() == YarnGrade.STANDARD, "missing grade reads Standard");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void externalColourTablesHaveNoCollisions(GameTestHelper h) {
        h.assertTrue(ExternalColors.collisions().isEmpty(), "collisions: " + ExternalColors.collisions());
        for (DyeColor color : DyeColor.values()) {
            h.assertTrue(ExternalColors.exact(color.getFireworkColor()) == color, "firework " + color);
            h.assertTrue(ExternalColors.exact(ExternalColors.paletteColor(color)) == color, "palette " + color);
        }
        h.assertTrue(ExternalColors.exact(0x123456) == null, "custom RGB is not silently mapped");
        h.succeed();
    }

    /** The shipped example datapack parses with the same readers and serializers the game uses. */
    @GameTest(template = "empty")
    public static void exampleDatapackParses(GameTestHelper h) throws Exception {
        String dir = System.getProperty("immersive_wool.examplesDir");
        h.assertTrue(dir != null, "examples dir property");
        Path root = Path.of(dir);
        int parsed = 0;
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String path = root.relativize(file).toString().replace('\\', '/');
                if (!path.contains("/data/")) continue;
                JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                ResourceLocation id = ImmersiveWool.id("example/" + file.getFileName().toString().replace(".json", ""));
                if (path.contains("/immersive_wool/spinning_profiles/")) WoolDataReader.spinningProfile(json);
                else if (path.contains("/immersive_wool/weaving_profiles/")) WoolDataReader.weavingProfile(json);
                else if (path.contains("/immersive_wool/fiber_sources/")) WoolDataReader.fiberSource(id, json);
                else if (path.contains("/immersive_wool/import_mappings/")) continue; // needs its mod's items
                else if (path.contains("/recipes/")) {
                    String type = json.get("type").getAsString();
                    var serializer = BuiltInRegistries.RECIPE_SERIALIZER.get(new ResourceLocation(type));
                    h.assertTrue(serializer != null, "serializer " + type);
                    serializer.fromJson(id, json);
                } else continue;
                parsed++;
            }
        }
        h.assertTrue(parsed >= 4, "parsed " + parsed + " example files");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "string_routing")
    public static void stringRoutingRemovesAndRestoresOnlyTheVanillaRecipe(GameTestHelper h) {
        var server = h.getLevel().getServer();
        RecipeManager manager = server.getRecipeManager();
        h.assertTrue(manager.byKey(StringRecipeRouting.VANILLA).isPresent(), "vanilla string recipe present by default");
        int before = manager.getRecipes().size();
        ServerConfig.REPLACE_STRING_TO_WOOL.set(true);
        TestSupport.refreshSettings();
        StringRecipeRouting.apply(server);
        h.assertTrue(manager.byKey(StringRecipeRouting.VANILLA).isEmpty(), "routed");
        h.assertTrue(manager.getRecipes().size() == before - 1, "exactly one recipe removed");
        ServerConfig.REPLACE_STRING_TO_WOOL.set(false);
        TestSupport.refreshSettings();
        StringRecipeRouting.apply(server);
        h.assertTrue(manager.byKey(StringRecipeRouting.VANILLA).isPresent(), "restored");
        h.assertTrue(manager.getRecipes().size() == before, "nothing else changed");
        h.succeed();
    }
}
