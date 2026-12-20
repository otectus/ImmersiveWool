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

/** {@code immersive_wool:spinning}: the scored carding-and-spinning session at the Spinning Wheel. */
public class SpinningRecipe extends TextileRecipe {
    public enum GradePolicy {
        /** The result receives the session's yarn grade. Requires own yarn results. */
        SPINNING_GRADE("spinning_grade"),
        /** The result is ungraded (for third-party threads); never declared Masterwork. */
        NONE("none");

        private final String serializedName;

        GradePolicy(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        static GradePolicy byName(String name) {
            for (GradePolicy policy : values()) {
                if (policy.serializedName.equals(name)) return policy;
            }
            throw new JsonSyntaxException("unknown result_grade_policy '" + name + "'");
        }
    }

    private final Ingredient tool;
    private final ResourceLocation profile;
    private final GradePolicy gradePolicy;

    public SpinningRecipe(ResourceLocation id, Common common, Ingredient tool, ResourceLocation profile, GradePolicy gradePolicy) {
        super(id, common.ingredient(), common.inputCount(), common.result(), common.maxBatchUnits());
        this.tool = tool;
        this.profile = profile;
        this.gradePolicy = gradePolicy;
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

    public GradePolicy gradePolicy() {
        return gradePolicy;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.SPINNING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.SPINNING.get();
    }

    public static class Serializer implements RecipeSerializer<SpinningRecipe> {
        @Override
        public SpinningRecipe fromJson(ResourceLocation id, JsonObject json) {
            Ingredient tool = Ingredient.fromJson(GsonHelper.getNonNull(json, "tool"), false);
            ResourceLocation profile = new ResourceLocation(GsonHelper.getAsString(json, "profile"));
            return new SpinningRecipe(id, Common.fromJson(json), tool, profile,
                    GradePolicy.byName(GsonHelper.getAsString(json, "result_grade_policy", "spinning_grade")));
        }

        @Override
        public SpinningRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new SpinningRecipe(id, Common.fromNetwork(buf), Ingredient.fromNetwork(buf), buf.readResourceLocation(),
                    buf.readEnum(GradePolicy.class));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, SpinningRecipe recipe) {
            recipe.common().toNetwork(buf);
            recipe.tool.toNetwork(buf);
            buf.writeResourceLocation(recipe.profile);
            buf.writeEnum(recipe.gradePolicy);
        }
    }
}
