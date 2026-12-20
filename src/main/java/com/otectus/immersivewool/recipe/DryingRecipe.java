package com.otectus.immersivewool.recipe;

import com.google.gson.JsonObject;
import com.otectus.immersivewool.registry.ModRecipeSerializers;
import com.otectus.immersivewool.registry.ModRecipeTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/** {@code immersive_wool:drying}: one Fleece Drying Rack lane; every unit in a lane dries together. */
public class DryingRecipe extends TextileRecipe {
    private final int workTicks;

    public DryingRecipe(ResourceLocation id, Common common, int workTicks) {
        super(id, common.ingredient(), common.inputCount(), common.result(), common.maxBatchUnits());
        this.workTicks = workTicks;
    }

    /** Drying work at rate 1.0; the environment scales how fast it accumulates. */
    public int workTicks() {
        return workTicks;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.DRYING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.DRYING.get();
    }

    public static class Serializer implements RecipeSerializer<DryingRecipe> {
        @Override
        public DryingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new DryingRecipe(id, Common.fromJson(json), requiredInt(json, "work_ticks", 1, MAX_TICKS));
        }

        @Override
        public DryingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new DryingRecipe(id, Common.fromNetwork(buf), buf.readVarInt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, DryingRecipe recipe) {
            recipe.common().toNetwork(buf);
            buf.writeVarInt(recipe.workTicks);
        }
    }
}
