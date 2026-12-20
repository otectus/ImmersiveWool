package com.otectus.immersivewool.registry;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.recipe.DryingRecipe;
import com.otectus.immersivewool.recipe.DyeingRecipe;
import com.otectus.immersivewool.recipe.SpinningRecipe;
import com.otectus.immersivewool.recipe.UnravelingRecipe;
import com.otectus.immersivewool.recipe.WashingRecipe;
import com.otectus.immersivewool.recipe.WeavingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipeTypes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, ImmersiveWool.MOD_ID);

    public static final RegistryObject<RecipeType<WashingRecipe>> WASHING = register("washing");
    public static final RegistryObject<RecipeType<DryingRecipe>> DRYING = register("drying");
    public static final RegistryObject<RecipeType<SpinningRecipe>> SPINNING = register("spinning");
    public static final RegistryObject<RecipeType<WeavingRecipe>> WEAVING = register("weaving");
    public static final RegistryObject<RecipeType<DyeingRecipe>> DYEING = register("dyeing");
    public static final RegistryObject<RecipeType<UnravelingRecipe>> UNRAVELING = register("unraveling");

    private static <T extends Recipe<?>> RegistryObject<RecipeType<T>> register(String name) {
        return RECIPE_TYPES.register(name, () -> RecipeType.simple(ImmersiveWool.id(name)));
    }

    private ModRecipeTypes() {}
}
