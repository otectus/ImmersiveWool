package com.otectus.immersivewool.recipe;

import com.google.gson.JsonElement;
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
 * {@code immersive_wool:dyeing} in the Wash Tub's Dye mode. The target colour is the recipe's explicit result; the dye
 * ingredient selects it. A dye matched through a tag by recipes of two different targets is ambiguous and ignored
 * unless a recipe names that dye item explicitly ({@code explicit_dye}, derived from the JSON shape).
 */
public class DyeingRecipe extends TextileRecipe {
    private final Ingredient dye;
    private final boolean explicitDye;
    private final int waterPerUnit;
    private final int durationTicks;
    private final int unitsPerDye;
    private final boolean preserveGrade;

    public DyeingRecipe(ResourceLocation id, Common common, Ingredient dye, boolean explicitDye, int waterPerUnit,
                        int durationTicks, int unitsPerDye, boolean preserveGrade) {
        super(id, common.ingredient(), common.inputCount(), common.result(), common.maxBatchUnits());
        this.dye = dye;
        this.explicitDye = explicitDye;
        this.waterPerUnit = waterPerUnit;
        this.durationTicks = durationTicks;
        this.unitsPerDye = unitsPerDye;
        this.preserveGrade = preserveGrade;
    }

    public Ingredient dye() {
        return dye;
    }

    public boolean explicitDye() {
        return explicitDye;
    }

    public int waterPerUnit() {
        return waterPerUnit;
    }

    public int durationTicks() {
        return durationTicks;
    }

    /** Units one dye item colours (8 by default): dye cost is {@code ceil(units / unitsPerDye)}. */
    public int unitsPerDye() {
        return unitsPerDye;
    }

    /** Copy the yarn grade from input to output (yarn dyeing). */
    public boolean preserveGrade() {
        return preserveGrade;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.DYEING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.DYEING.get();
    }

    public static class Serializer implements RecipeSerializer<DyeingRecipe> {
        @Override
        public DyeingRecipe fromJson(ResourceLocation id, JsonObject json) {
            JsonElement dyeJson = GsonHelper.getNonNull(json, "dye");
            boolean explicit = dyeJson.isJsonObject() && dyeJson.getAsJsonObject().has("item");
            return new DyeingRecipe(id, Common.fromJson(json), Ingredient.fromJson(dyeJson, false), explicit,
                    requiredInt(json, "water_mb_per_unit", 0, 4000), requiredInt(json, "duration_ticks", 1, MAX_TICKS),
                    boundedInt(json, "units_per_dye", 8, 1, 64), GsonHelper.getAsBoolean(json, "preserve_grade", false));
        }

        @Override
        public DyeingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new DyeingRecipe(id, Common.fromNetwork(buf), Ingredient.fromNetwork(buf), buf.readBoolean(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, DyeingRecipe recipe) {
            recipe.common().toNetwork(buf);
            recipe.dye.toNetwork(buf);
            buf.writeBoolean(recipe.explicitDye);
            buf.writeVarInt(recipe.waterPerUnit);
            buf.writeVarInt(recipe.durationTicks);
            buf.writeVarInt(recipe.unitsPerDye);
            buf.writeBoolean(recipe.preserveGrade);
        }
    }
}
