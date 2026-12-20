package com.otectus.immersivewool.recipe;

import com.google.gson.JsonObject;
import com.otectus.immersivewool.registry.ModRecipeSerializers;
import com.otectus.immersivewool.registry.ModRecipeTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/** {@code immersive_wool:washing}: Wash Tub, water cost per unit, one duration for the whole batch. */
public class WashingRecipe extends TextileRecipe {
    private final int waterPerUnit;
    private final int durationTicks;

    public WashingRecipe(ResourceLocation id, Common common, int waterPerUnit, int durationTicks) {
        super(id, common.ingredient(), common.inputCount(), common.result(), common.maxBatchUnits());
        this.waterPerUnit = waterPerUnit;
        this.durationTicks = durationTicks;
    }

    public int waterPerUnit() {
        return waterPerUnit;
    }

    public int durationTicks() {
        return durationTicks;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.WASHING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.WASHING.get();
    }

    public static class Serializer implements RecipeSerializer<WashingRecipe> {
        @Override
        public WashingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new WashingRecipe(id, Common.fromJson(json), requiredInt(json, "water_mb_per_unit", 0, 4000),
                    requiredInt(json, "duration_ticks", 1, MAX_TICKS));
        }

        @Override
        public WashingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new WashingRecipe(id, Common.fromNetwork(buf), buf.readVarInt(), buf.readVarInt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, WashingRecipe recipe) {
            recipe.common().toNetwork(buf);
            buf.writeVarInt(recipe.waterPerUnit);
            buf.writeVarInt(recipe.durationTicks);
        }
    }
}
