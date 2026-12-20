package com.otectus.immersivewool.client.compat.jei;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.data.ImportMapping;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.minigame.Craftsmanship;
import com.otectus.immersivewool.minigame.DryingMath;
import com.otectus.immersivewool.recipe.DryingRecipe;
import com.otectus.immersivewool.recipe.DyeingRecipe;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.recipe.SpinningRecipe;
import com.otectus.immersivewool.recipe.UnravelingRecipe;
import com.otectus.immersivewool.recipe.WashingRecipe;
import com.otectus.immersivewool.recipe.WeavingRecipe;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.station.Planners;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI support: washing, drying, spinning, weaving, dyeing and unravelling categories built from the client's recipe
 * index (the same validated set the server runs; a vanilla recipe the server routed away is absent), plus information
 * pages for direct washing, the tools, string and imports. No recipe-transfer handler is registered: a transfer could
 * not respect grades and reservations, so stations are always filled by hand or by hoppers.
 */
@JeiPlugin
public class ImmersiveWoolJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = ImmersiveWool.id("jei_plugin");
    public static final RecipeType<WashingRecipe> WASHING = RecipeType.create(ImmersiveWool.MOD_ID, "washing", WashingRecipe.class);
    public static final RecipeType<DryingRecipe> DRYING = RecipeType.create(ImmersiveWool.MOD_ID, "drying", DryingRecipe.class);
    public static final RecipeType<SpinningRecipe> SPINNING = RecipeType.create(ImmersiveWool.MOD_ID, "spinning", SpinningRecipe.class);
    public static final RecipeType<WeavingRecipe> WEAVING = RecipeType.create(ImmersiveWool.MOD_ID, "weaving", WeavingRecipe.class);
    public static final RecipeType<DyeingRecipe> DYEING = RecipeType.create(ImmersiveWool.MOD_ID, "dyeing", DyeingRecipe.class);
    public static final RecipeType<UnravelingRecipe> UNRAVELING = RecipeType.create(ImmersiveWool.MOD_ID, "unraveling", UnravelingRecipe.class);

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("jei.immersive_wool." + key, args);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new TextileCategory<>(gui, WASHING, "jei.immersive_wool.washing", new ItemStack(ModItems.WASH_TUB.get()),
                r -> Ingredient.of(Items.WATER_BUCKET), RecipeIngredientRole.CATALYST, r -> List.of(
                t("water", r.waterPerUnit(), r.waterPerUnit() * r.maxBatchUnits()),
                t("batch_time", Planners.seconds(DryingMath.effectiveTicks(r.durationTicks(), EffectiveSettings.client().washTimeMultiplier())), r.maxBatchUnits()),
                t("guaranteed"))));
        registration.addRecipeCategories(new TextileCategory<>(gui, DRYING, "jei.immersive_wool.drying", new ItemStack(ModItems.DRYING_RACK.get()),
                r -> null, RecipeIngredientRole.CATALYST, r -> List.of(
                t("drying_work", Planners.seconds(DryingMath.effectiveTicks(r.workTicks(), EffectiveSettings.client().dryTimeMultiplier()))),
                t("drying_lanes", r.maxBatchUnits()), t("rain"))));
        registration.addRecipeCategories(new TextileCategory<>(gui, SPINNING, "jei.immersive_wool.spinning", new ItemStack(ModItems.SPINNING_WHEEL.get()),
                SpinningRecipe::tool, RecipeIngredientRole.CATALYST, r -> List.of(
                t("spin_batch", r.result().getCount(), r.maxBatchUnits()), t("wear", Craftsmanship.UNITS_PER_WEAR_POINT),
                t(r.gradePolicy() == SpinningRecipe.GradePolicy.SPINNING_GRADE ? "graded" : "ungraded"))));
        registration.addRecipeCategories(new TextileCategory<>(gui, WEAVING, "jei.immersive_wool.weaving", new ItemStack(ModItems.WEAVERS_LOOM.get()),
                WeavingRecipe::tool, RecipeIngredientRole.CATALYST, ImmersiveWoolJeiPlugin::weavingLines));
        registration.addRecipeCategories(new TextileCategory<>(gui, DYEING, "jei.immersive_wool.dyeing", new ItemStack(ModItems.WASH_TUB.get()),
                DyeingRecipe::dye, RecipeIngredientRole.INPUT, r -> List.of(
                t("dye_cost", r.unitsPerDye(), r.waterPerUnit()),
                t("batch_time", Planners.seconds(DryingMath.effectiveTicks(r.durationTicks(), EffectiveSettings.client().dyeTimeMultiplier())), r.maxBatchUnits()),
                t(r.preserveGrade() ? "grade_kept" : "no_score"))));
        registration.addRecipeCategories(new TextileCategory<>(gui, UNRAVELING, "jei.immersive_wool.unraveling", new ItemStack(ModItems.SPINNING_WHEEL.get()),
                UnravelingRecipe::tool, RecipeIngredientRole.CATALYST, r -> List.of(
                t("unravel", Planners.seconds(r.durationTicks()), r.maxBatchUnits()), t("lossy"))));
    }

    private static List<Component> weavingLines(WeavingRecipe recipe) {
        int cap = EffectiveSettings.client().maxBonusPercent();
        if (recipe.yieldPolicy() == WeavingRecipe.YieldPolicy.FIXED) {
            return List.of(t("weave_fixed", Planners.seconds(recipe.durationTicks())), t("no_bonus"), t("wear", Craftsmanship.UNITS_PER_WEAR_POINT));
        }
        int base = recipe.maxBatchUnits() * recipe.result().getCount();
        return List.of(t("weave_guaranteed", recipe.inputCount(), recipe.result().getCount()),
                t("weave_bonus", base, Craftsmanship.maxBonusWool(base, cap), cap),
                t("wear", Craftsmanship.UNITS_PER_WEAR_POINT));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (Minecraft.getInstance().level == null) return;
        RecipeIndex index = RecipeIndex.get(Minecraft.getInstance().level);
        registration.addRecipes(WASHING, index.allWashing());
        registration.addRecipes(DRYING, index.allDrying());
        registration.addRecipes(SPINNING, index.allSpinning());
        registration.addRecipes(WEAVING, index.allWeaving());
        registration.addRecipes(DYEING, index.allDyeing());
        registration.addRecipes(UNRAVELING, index.allUnraveling());
        List<ItemStack> raw = new ArrayList<>();
        ModItems.ALL_MATERIALS.stream().map(r -> new ItemStack(r.get()))
                .filter(s -> s.getItem() instanceof com.otectus.immersivewool.item.MaterialItem m && m.stage() == com.otectus.immersivewool.material.Stage.RAW)
                .forEach(raw::add);
        registration.addItemStackInfo(raw, t("info.direct_wash"));
        registration.addItemStackInfo(new ItemStack(ModItems.HAND_CARDERS.get()), t("info.carders"));
        registration.addItemStackInfo(new ItemStack(ModItems.WEAVERS_SHUTTLE.get()), t("info.shuttle"));
        registration.addItemStackInfo(new ItemStack(ModItems.UNFINISHED_TEXTILE_BATCH.get()), t("info.batch"));
        registration.addItemStackInfo(new ItemStack(Items.STRING), t("info.string"));
        for (ImportMapping mapping : WoolData.client().importMappings()) {
            for (ImportMapping.Entry entry : mapping.entries()) {
                registration.addItemStackInfo(new ItemStack(entry.item()), t("info.import", Component.translatable(entry.stage().translationKey()),
                        Component.translatable(entry.operation() == ImportMapping.Operation.SORTING ? "jei.immersive_wool.info.import_sort" : "jei.immersive_wool.info.import_direct")));
            }
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModItems.WASH_TUB.get()), WASHING, DYEING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.DRYING_RACK.get()), DRYING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.SPINNING_WHEEL.get()), SPINNING, UNRAVELING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.HAND_CARDERS.get()), SPINNING, UNRAVELING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.WEAVERS_LOOM.get()), WEAVING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.WEAVERS_SHUTTLE.get()), WEAVING);
    }
}
