package com.otectus.immersivewool;

import com.google.gson.JsonParser;
import com.otectus.immersivewool.recipe.SpinningRecipe;
import com.otectus.immersivewool.recipe.TextileRecipe;
import com.otectus.immersivewool.recipe.UnravelingRecipe;
import com.otectus.immersivewool.recipe.WeavingRecipe;
import com.otectus.immersivewool.registry.ModTags;
import net.minecraft.SharedConstants;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextileRecipeInteropTest {

    @BeforeAll
    static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        try {
            Bootstrap.bootStrap();
        } catch (Throwable ignored) {
            // Built-in registries are populated before Forge's FML post-bootstrap hook.
        }
    }

    @Test
    void getIngredientsRepeatsIngredientByInputCount() {
        Ingredient stringIng = Ingredient.of(Items.STRING);
        Ingredient shuttle = Ingredient.of(Items.STICK);
        WeavingRecipe weaving = new WeavingRecipe(
                ImmersiveWool.id("test_weave"),
                new TextileRecipe.Common(stringIng, 4, new ItemStack(Items.WHITE_WOOL), 16),
                shuttle,
                ImmersiveWool.id("default_weaving"),
                WeavingRecipe.YieldPolicy.FIXED,
                120);

        NonNullList<Ingredient> ingredients = weaving.getIngredients();
        assertEquals(4, ingredients.size());
        assertEquals(4, weaving.getIngredientCount());
        assertSame(shuttle, weaving.getTool());
        for (Ingredient entry : ingredients) {
            assertSame(stringIng, entry);
        }

        SpinningRecipe spinning = new SpinningRecipe(
                ImmersiveWool.id("test_spin"),
                new TextileRecipe.Common(Ingredient.of(Items.WHITE_WOOL), 1, new ItemStack(Items.STRING), 16),
                shuttle,
                ImmersiveWool.id("default_spinning"),
                SpinningRecipe.GradePolicy.NONE);
        assertEquals(1, spinning.getIngredients().size());
        assertSame(shuttle, spinning.getTool());

        UnravelingRecipe unravel = new UnravelingRecipe(
                ImmersiveWool.id("test_unravel"),
                new TextileRecipe.Common(Ingredient.of(Items.WHITE_CARPET), 3, new ItemStack(Items.STRING, 2), 16),
                shuttle,
                80);
        assertEquals(3, unravel.getIngredients().size());
        assertEquals(3, unravel.getIngredientCount());
        assertSame(shuttle, unravel.getTool());
    }

    @Test
    void workstationBlockTagsArePresentAndMatchModTags() throws Exception {
        assertEquals(new ResourceLocation("immersive_wool", "workstations"), ModTags.WORKSTATIONS.location());
        assertEquals(new ResourceLocation("immersive_wool", "shepherd_workstations"), ModTags.SHEPHERD_WORKSTATIONS.location());

        Path tagsDir = Path.of("src/main/resources/data/immersive_wool/tags/blocks");
        var all = JsonParser.parseString(Files.readString(tagsDir.resolve("workstations.json"))).getAsJsonObject();
        assertEquals(4, all.getAsJsonArray("values").size());

        var shepherd = JsonParser.parseString(Files.readString(tagsDir.resolve("shepherd_workstations.json"))).getAsJsonObject();
        assertEquals(2, shepherd.getAsJsonArray("values").size());
        assertTrue(shepherd.getAsJsonArray("values").toString().contains("immersive_wool:weavers_loom"));
        assertTrue(shepherd.getAsJsonArray("values").toString().contains("immersive_wool:spinning_wheel"));
    }
}
