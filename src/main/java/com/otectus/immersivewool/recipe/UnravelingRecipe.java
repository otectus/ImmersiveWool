package com.otectus.immersivewool.recipe;

import com.google.gson.JsonObject;
import com.otectus.immersivewool.registry.ModRecipeSerializers;
import com.otectus.immersivewool.registry.ModRecipeTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * {@code immersive_wool:unraveling}: the unscored, deliberately lossy Unravel operation at the Spinning Wheel. It awards
 * no craftsmanship, experience, progression or bonus. Built-in inputs are the sixteen vanilla wool and carpet items.
 */
public class UnravelingRecipe extends TextileRecipe {
    private final Ingredient tool;
    private final int durationTicks;

    public UnravelingRecipe(ResourceLocation id, Common common, Ingredient tool, int durationTicks) {
        super(id, common.ingredient(), common.inputCount(), common.result(), common.maxBatchUnits());
        this.tool = tool;
        this.durationTicks = durationTicks;
    }

    public Ingredient tool() {
        return tool;
    }

    /** JavaBean-style alias for reflection-based recipe readers. */
    public Ingredient getTool() {
        return tool;
    }

    public int durationTicks() {
        return durationTicks;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.UNRAVELING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.UNRAVELING.get();
    }

    public static class Serializer implements RecipeSerializer<UnravelingRecipe> {
        @Override
        public UnravelingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new UnravelingRecipe(id, Common.fromJson(json), Ingredient.fromJson(GsonHelper.getNonNull(json, "tool"), false),
                    requiredInt(json, "duration_ticks", 1, MAX_TICKS));
        }

        @Override
        public UnravelingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new UnravelingRecipe(id, Common.fromNetwork(buf), Ingredient.fromNetwork(buf), buf.readVarInt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, UnravelingRecipe recipe) {
            recipe.common().toNetwork(buf);
            recipe.tool.toNetwork(buf);
            buf.writeVarInt(recipe.durationTicks);
        }
    }
}
