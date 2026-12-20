package com.otectus.immersivewool.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.crafting.CraftingHelper;

/**
 * Shared shape of the six station recipe types: one ingredient consumed {@code input_count} at a time per batch unit,
 * one result per unit, and a bounded batch size. Stations never use vanilla container matching; they resolve recipes
 * through {@link RecipeIndex}. The recipe book ignores these ({@link #isSpecial()}).
 */
public abstract class TextileRecipe implements Recipe<Container> {
    public static final int MAX_BATCH_UNITS = 16;
    public static final int MAX_TICKS = 72_000;

    protected final ResourceLocation id;
    protected final Ingredient ingredient;
    protected final int inputCount;
    protected final ItemStack result;
    protected final int maxBatchUnits;

    protected TextileRecipe(ResourceLocation id, Ingredient ingredient, int inputCount, ItemStack result, int maxBatchUnits) {
        this.id = id;
        this.ingredient = ingredient;
        this.inputCount = inputCount;
        this.result = result;
        this.maxBatchUnits = maxBatchUnits;
    }

    public Ingredient ingredient() {
        return ingredient;
    }

    /** Items consumed per batch unit. */
    public int inputCount() {
        return inputCount;
    }

    /** JavaBean-style alias for reflection-based recipe readers (e.g. Townstead). */
    public int getIngredientCount() {
        return inputCount;
    }

    /** Output per batch unit (a copy is never needed by callers that only read it). */
    public ItemStack result() {
        return result;
    }

    public int maxBatchUnits() {
        return maxBatchUnits;
    }

    @Override
    public boolean matches(Container container, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess access) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access) {
        return result;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.createWithCapacity(inputCount);
        for (int i = 0; i < inputCount; i++) {
            list.add(ingredient);
        }
        return list;
    }

    // ------------------------------------------------------------------------------------------- shared serialisation

    /** The fields every station recipe has, parsed and bounds-checked. */
    public record Common(Ingredient ingredient, int inputCount, ItemStack result, int maxBatchUnits) {
        public static Common fromJson(JsonObject json) {
            Ingredient ingredient = Ingredient.fromJson(GsonHelper.getNonNull(json, "ingredient"));
            if (ingredient.isEmpty()) throw new JsonSyntaxException("ingredient matches no item");
            int inputCount = boundedInt(json, "input_count", 1, 1, 64);
            ItemStack result = CraftingHelper.getItemStack(GsonHelper.getAsJsonObject(json, "result"), true);
            if (result.isEmpty()) throw new JsonSyntaxException("result is empty");
            int maxBatch = boundedInt(json, "max_batch_units", MAX_BATCH_UNITS, 1, MAX_BATCH_UNITS);
            if ((long) result.getCount() * maxBatch > 128) throw new JsonSyntaxException("result count x max_batch_units must not exceed 128");
            return new Common(ingredient, inputCount, result, maxBatch);
        }

        public static Common fromNetwork(FriendlyByteBuf buf) {
            return new Common(Ingredient.fromNetwork(buf), buf.readVarInt(), buf.readItem(), buf.readVarInt());
        }

        public void toNetwork(FriendlyByteBuf buf) {
            ingredient.toNetwork(buf);
            buf.writeVarInt(inputCount);
            buf.writeItem(result);
            buf.writeVarInt(maxBatchUnits);
        }
    }

    protected Common common() {
        return new Common(ingredient, inputCount, result, maxBatchUnits);
    }

    public static int boundedInt(JsonObject json, String key, int fallback, int min, int max) {
        if (!json.has(key)) return fallback;
        double raw = GsonHelper.getAsDouble(json, key);
        if (!Double.isFinite(raw) || raw != Math.rint(raw)) throw new JsonSyntaxException(key + " must be a whole number");
        if (raw < min || raw > max) throw new JsonSyntaxException(key + " must be in " + min + ".." + max + ", got " + (long) raw);
        return (int) raw;
    }

    public static int requiredInt(JsonObject json, String key, int min, int max) {
        if (!json.has(key)) throw new JsonSyntaxException("missing " + key);
        return boundedInt(json, key, min, min, max);
    }
}
