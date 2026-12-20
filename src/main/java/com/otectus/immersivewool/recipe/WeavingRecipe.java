package com.otectus.immersivewool.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.otectus.immersivewool.registry.ModRecipeSerializers;
import com.otectus.immersivewool.registry.ModRecipeTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * {@code immersive_wool:weaving} at the Weaver's Loom. {@code artisan_wool} runs the scored weave-and-pack session and
 * may earn the craftsmanship bonus; it is only accepted for recipes whose every input is own graded yarn (checked when
 * the index is built, after tags are bound). {@code fixed} is an unscored passive job that never earns a bonus.
 */
public class WeavingRecipe extends TextileRecipe {
    public enum YieldPolicy {
        ARTISAN_WOOL("artisan_wool"),
        FIXED("fixed");

        private final String serializedName;

        YieldPolicy(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        static YieldPolicy byName(String name) {
            for (YieldPolicy policy : values()) {
                if (policy.serializedName.equals(name)) return policy;
            }
            throw new JsonSyntaxException("unknown yield_policy '" + name + "'");
        }
    }

    private final Ingredient tool;
    private final ResourceLocation profile;
    private final YieldPolicy yieldPolicy;
    private final int durationTicks;

    public WeavingRecipe(ResourceLocation id, Common common, Ingredient tool, ResourceLocation profile, YieldPolicy yieldPolicy, int durationTicks) {
        super(id, common.ingredient(), common.inputCount(), common.result(), common.maxBatchUnits());
        this.tool = tool;
        this.profile = profile;
        this.yieldPolicy = yieldPolicy;
        this.durationTicks = durationTicks;
    }

    public Ingredient tool() {
        return tool;
    }

    /** JavaBean-style alias for reflection-based recipe readers. */
    public Ingredient getTool() {
        return tool;
    }

    public ResourceLocation profile() {
        return profile;
    }

    public YieldPolicy yieldPolicy() {
        return yieldPolicy;
    }

    /** Duration of a fixed (unscored) weaving job. */
    public int durationTicks() {
        return durationTicks;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.WEAVING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.WEAVING.get();
    }

    public static class Serializer implements RecipeSerializer<WeavingRecipe> {
        @Override
        public WeavingRecipe fromJson(ResourceLocation id, JsonObject json) {
            Ingredient tool = Ingredient.fromJson(GsonHelper.getNonNull(json, "tool"), false);
            YieldPolicy policy = YieldPolicy.byName(GsonHelper.getAsString(json, "yield_policy"));
            ResourceLocation profile = new ResourceLocation(GsonHelper.getAsString(json, "profile", "immersive_wool:default_weaving"));
            return new WeavingRecipe(id, Common.fromJson(json), tool, profile, policy,
                    boundedInt(json, "duration_ticks", 120, 1, MAX_TICKS));
        }

        @Override
        public WeavingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new WeavingRecipe(id, Common.fromNetwork(buf), Ingredient.fromNetwork(buf), buf.readResourceLocation(),
                    buf.readEnum(YieldPolicy.class), buf.readVarInt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, WeavingRecipe recipe) {
            recipe.common().toNetwork(buf);
            recipe.tool.toNetwork(buf);
            buf.writeResourceLocation(recipe.profile);
            buf.writeEnum(recipe.yieldPolicy);
            buf.writeVarInt(recipe.durationTicks);
        }
    }
}
