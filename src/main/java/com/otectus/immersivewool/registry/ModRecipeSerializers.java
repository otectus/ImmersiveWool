package com.otectus.immersivewool.registry;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.recipe.DryingRecipe;
import com.otectus.immersivewool.recipe.DyeingRecipe;
import com.otectus.immersivewool.recipe.SpinningRecipe;
import com.otectus.immersivewool.recipe.UnravelingRecipe;
import com.otectus.immersivewool.recipe.WashingRecipe;
import com.otectus.immersivewool.recipe.WeavingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipeSerializers {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, ImmersiveWool.MOD_ID);

    public static final RegistryObject<RecipeSerializer<WashingRecipe>> WASHING = RECIPE_SERIALIZERS.register("washing", WashingRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<DryingRecipe>> DRYING = RECIPE_SERIALIZERS.register("drying", DryingRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<SpinningRecipe>> SPINNING = RECIPE_SERIALIZERS.register("spinning", SpinningRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<WeavingRecipe>> WEAVING = RECIPE_SERIALIZERS.register("weaving", WeavingRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<DyeingRecipe>> DYEING = RECIPE_SERIALIZERS.register("dyeing", DyeingRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<UnravelingRecipe>> UNRAVELING = RECIPE_SERIALIZERS.register("unraveling", UnravelingRecipe.Serializer::new);

    private ModRecipeSerializers() {}
}
