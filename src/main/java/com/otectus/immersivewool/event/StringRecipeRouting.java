package com.otectus.immersivewool.event;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.recipe.RecipeIndex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * {@code recipes.replaceStringToWool}: removes exactly one vanilla recipe, {@code minecraft:white_wool_from_string},
 * from the live recipe manager while a valid fixed-yield string-weaving recipe is loaded, and puts it back when the
 * option is off or no valid replacement exists. Applied after the server config has loaded (never as a load-time
 * condition) and again after every data reload, before recipes are sent to clients.
 */
public final class StringRecipeRouting {
    public static final ResourceLocation VANILLA = new ResourceLocation("minecraft", "white_wool_from_string");
    @Nullable private static Recipe<?> removed;
    private static String status = "vanilla recipe active";

    public static String status() {
        return status;
    }

    /** Returns true if the manager's recipe set changed. */
    public static boolean apply(MinecraftServer server) {
        RecipeManager manager = server.getRecipeManager();
        boolean wanted = EffectiveSettings.server().replaceStringToWool();
        boolean replacement = RecipeIndex.get(manager, false).stringWeaving() != null;
        Optional<? extends Recipe<?>> present = manager.byKey(VANILLA);
        if (wanted && replacement && present.isPresent()) {
            removed = present.get();
            List<Recipe<?>> kept = new ArrayList<>(manager.getRecipes());
            kept.removeIf(r -> r.getId().equals(VANILLA));
            manager.replaceRecipes(kept);
            status = "vanilla recipe routed through string weaving";
            ImmersiveWool.LOGGER.info("Immersive Wool: {} removed; string weaving at the Weaver's Loom replaces it", VANILLA);
            return true;
        }
        if (wanted && !replacement) {
            status = "replacement requested but no valid string-weaving recipe is loaded; vanilla recipe kept";
            ImmersiveWool.LOGGER.warn("Immersive Wool: recipes.replaceStringToWool is on but no valid string-weaving recipe is loaded; keeping {}", VANILLA);
        }
        if ((!wanted || !replacement) && present.isEmpty() && removed != null) {
            List<Recipe<?>> restored = new ArrayList<>(manager.getRecipes());
            restored.add(removed);
            manager.replaceRecipes(restored);
            removed = null;
            if (!wanted) status = "vanilla recipe active";
            return true;
        }
        if (!wanted) status = "vanilla recipe active";
        else if (present.isEmpty() && replacement) status = "vanilla recipe routed through string weaving";
        return false;
    }

    private StringRecipeRouting() {}
}
