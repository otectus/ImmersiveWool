package com.otectus.immersivewool.recipe;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.item.YarnItem;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.VanillaColors;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.registry.ModRecipeTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Station recipes indexed by input identity (spec 14, "Index recipes by operation/input identity after reload"). Built
 * lazily once per recipe manager, data generation and tag generation, on whichever logical side asks; stations never
 * scan the recipe manager per tick. Invalid recipes (unknown profiles, artisan yield on non-yarn inputs, empty
 * ingredients, ambiguous dyes) are left out and reported, so what stations run, JEI shows and the guide lists agree.
 */
public final class RecipeIndex {
    private static volatile int tagGeneration;
    private static RecipeIndex serverIndex;
    private static RecipeIndex clientIndex;

    private final RecipeManager manager;
    private final int dataGeneration;
    private final int tags;

    private final Map<Item, WashingRecipe> washing = new IdentityHashMap<>();
    private final Map<Item, DryingRecipe> drying = new IdentityHashMap<>();
    private final Map<Item, SpinningRecipe> spinning = new IdentityHashMap<>();
    private final Map<Item, WeavingRecipe> weaving = new IdentityHashMap<>();
    private final Map<Item, UnravelingRecipe> unraveling = new IdentityHashMap<>();
    /** (material item, dye item) -> recipe. */
    private final Map<Item, Map<Item, DyeingRecipe>> dyeing = new IdentityHashMap<>();
    private final Map<Item, DyeColor> dyeColors = new IdentityHashMap<>();
    private final List<String> problems = new ArrayList<>();
    private final List<ResourceLocation> accepted = new ArrayList<>();

    /** Call when tags change (TagsUpdatedEvent on either side). */
    public static void invalidateTags() {
        tagGeneration++;
    }

    public static RecipeIndex get(Level level) {
        return get(level.getRecipeManager(), level.isClientSide());
    }

    public static synchronized RecipeIndex get(RecipeManager manager, boolean clientSide) {
        RecipeIndex current = clientSide ? clientIndex : serverIndex;
        int generation = WoolData.of(clientSide).generation();
        if (current != null && current.manager == manager && current.dataGeneration == generation && current.tags == tagGeneration) {
            return current;
        }
        RecipeIndex built = new RecipeIndex(manager, WoolData.of(clientSide), tagGeneration);
        if (clientSide) clientIndex = built;
        else serverIndex = built;
        if (!clientSide && !built.problems.isEmpty()) {
            built.problems.forEach(p -> ImmersiveWool.LOGGER.warn("Immersive Wool recipes: {}", p));
        }
        return built;
    }

    /** Drops cached indexes (server stop, client logout). */
    public static synchronized void clear(boolean clientSide) {
        if (clientSide) clientIndex = null;
        else serverIndex = null;
    }

    private RecipeIndex(RecipeManager manager, WoolData data, int tags) {
        this.manager = manager;
        this.dataGeneration = data.generation();
        this.tags = tags;
        index(manager.getAllRecipesFor(ModRecipeTypes.WASHING.get()), washing, r -> null);
        index(manager.getAllRecipesFor(ModRecipeTypes.DRYING.get()), drying, r -> null);
        index(manager.getAllRecipesFor(ModRecipeTypes.SPINNING.get()), spinning, r -> validateSpinning(r, data));
        index(manager.getAllRecipesFor(ModRecipeTypes.WEAVING.get()), weaving, r -> validateWeaving(r, data));
        index(manager.getAllRecipesFor(ModRecipeTypes.UNRAVELING.get()), unraveling, r -> validateTool(r.tool()));
        indexDyeing(manager.getAllRecipesFor(ModRecipeTypes.DYEING.get()));
    }

    private <R extends TextileRecipe> void index(List<R> recipes, Map<Item, R> into, Function<R, String> validator) {
        List<R> sorted = new ArrayList<>(recipes);
        sorted.sort(Comparator.comparing(TextileRecipe::getId));
        for (R recipe : sorted) {
            String problem = commonProblem(recipe);
            if (problem == null) problem = validator.apply(recipe);
            if (problem != null) {
                problems.add(recipe.getId() + ": " + problem);
                continue;
            }
            accepted.add(recipe.getId());
            for (ItemStack stack : recipe.ingredient().getItems()) {
                R previous = into.putIfAbsent(stack.getItem(), recipe);
                if (previous != null && previous != recipe) {
                    problems.add(recipe.getId() + ": input " + key(stack.getItem()) + " is already handled by " + previous.getId() + " (lower id wins)");
                }
            }
        }
    }

    @Nullable
    private static String commonProblem(TextileRecipe recipe) {
        if (recipe.ingredient().getItems().length == 0) return "ingredient resolves to no items";
        if (recipe.result().isEmpty()) return "missing result";
        return null;
    }

    @Nullable
    private static String validateTool(Ingredient tool) {
        if (tool.getItems().length == 0) return "tool resolves to no items";
        return null;
    }

    @Nullable
    private static String validateSpinning(SpinningRecipe recipe, WoolData data) {
        String tool = validateTool(recipe.tool());
        if (tool != null) return tool;
        if (data.spinningProfile(recipe.profile()) == null) return "unknown spinning profile " + recipe.profile();
        if (recipe.gradePolicy() == SpinningRecipe.GradePolicy.SPINNING_GRADE && !(recipe.result().getItem() instanceof YarnItem)) {
            return "result_grade_policy spinning_grade requires an own yarn result";
        }
        return null;
    }

    @Nullable
    private static String validateWeaving(WeavingRecipe recipe, WoolData data) {
        String tool = validateTool(recipe.tool());
        if (tool != null) return tool;
        if (recipe.yieldPolicy() == WeavingRecipe.YieldPolicy.ARTISAN_WOOL) {
            if (data.weavingProfile(recipe.profile()) == null) return "unknown weaving profile " + recipe.profile();
            for (ItemStack stack : recipe.ingredient().getItems()) {
                if (!(stack.getItem() instanceof YarnItem)) {
                    return "yield_policy artisan_wool is only valid for own graded yarn inputs, but " + key(stack.getItem()) + " is not";
                }
            }
        }
        return null;
    }

    private void indexDyeing(List<DyeingRecipe> recipes) {
        List<DyeingRecipe> sorted = new ArrayList<>(recipes);
        sorted.sort(Comparator.comparing(DyeingRecipe::getId));
        // Pass 1: which target item does each dye item select, per material, and is it ambiguous?
        Map<Item, Map<Item, List<DyeingRecipe>>> tagged = new IdentityHashMap<>();
        Map<Item, Map<Item, DyeingRecipe>> explicit = new IdentityHashMap<>();
        for (DyeingRecipe recipe : sorted) {
            String problem = commonProblem(recipe);
            if (problem == null && recipe.dye().getItems().length == 0) problem = "dye resolves to no items";
            if (problem != null) {
                problems.add(recipe.getId() + ": " + problem);
                continue;
            }
            accepted.add(recipe.getId());
            for (ItemStack material : recipe.ingredient().getItems()) {
                for (ItemStack dye : recipe.dye().getItems()) {
                    if (recipe.explicitDye()) {
                        explicit.computeIfAbsent(material.getItem(), k -> new IdentityHashMap<>()).putIfAbsent(dye.getItem(), recipe);
                    } else {
                        tagged.computeIfAbsent(material.getItem(), k -> new IdentityHashMap<>())
                                .computeIfAbsent(dye.getItem(), k -> new ArrayList<>()).add(recipe);
                    }
                }
            }
        }
        Map<Item, String> ambiguous = new LinkedHashMap<>();
        for (Map.Entry<Item, Map<Item, List<DyeingRecipe>>> byMaterial : tagged.entrySet()) {
            for (Map.Entry<Item, List<DyeingRecipe>> byDye : byMaterial.getValue().entrySet()) {
                Map<Item, DyeingRecipe> exp = explicit.get(byMaterial.getKey());
                if (exp != null && exp.containsKey(byDye.getKey())) continue;
                List<DyeingRecipe> candidates = byDye.getValue();
                Item target = candidates.get(0).result().getItem();
                boolean conflict = candidates.stream().anyMatch(r -> r.result().getItem() != target);
                if (conflict) {
                    ambiguous.putIfAbsent(byDye.getKey(), candidates.stream().map(r -> r.getId().toString()).distinct().reduce((a, b) -> a + ", " + b).orElse(""));
                    continue;
                }
                dyeing.computeIfAbsent(byMaterial.getKey(), k -> new IdentityHashMap<>()).put(byDye.getKey(), candidates.get(0));
            }
        }
        for (Map.Entry<Item, Map<Item, DyeingRecipe>> byMaterial : explicit.entrySet()) {
            dyeing.computeIfAbsent(byMaterial.getKey(), k -> new IdentityHashMap<>()).putAll(byMaterial.getValue());
        }
        ambiguous.forEach((dye, recipesNamed) -> problems.add("dye " + key(dye)
                + " selects different colours through tags (" + recipesNamed + "); it needs an explicit dye recipe and is ignored"));
        // The colour each usable dye stands for, for previews and JEI.
        for (Map<Item, DyeingRecipe> byDye : dyeing.values()) {
            for (Map.Entry<Item, DyeingRecipe> entry : byDye.entrySet()) {
                DyeColor color = colorOfResult(entry.getValue().result().getItem());
                if (color != null) dyeColors.putIfAbsent(entry.getKey(), color);
            }
        }
    }

    /** Colour of an own material or vanilla wool result. */
    @Nullable
    public static DyeColor colorOfResult(Item item) {
        if (item instanceof com.otectus.immersivewool.item.MaterialItem material) return material.color();
        return VanillaColors.woolColor(item);
    }

    private static String key(Item item) {
        return String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item));
    }

    // ------------------------------------------------------------------------------------------------------ lookups

    @Nullable
    public WashingRecipe washing(Item input) {
        return washing.get(input);
    }

    @Nullable
    public DryingRecipe drying(Item input) {
        return drying.get(input);
    }

    @Nullable
    public SpinningRecipe spinning(Item input) {
        return spinning.get(input);
    }

    @Nullable
    public WeavingRecipe weaving(Item input) {
        return weaving.get(input);
    }

    @Nullable
    public UnravelingRecipe unraveling(Item input) {
        return unraveling.get(input);
    }

    @Nullable
    public DyeingRecipe dyeing(Item material, Item dye) {
        Map<Item, DyeingRecipe> byDye = dyeing.get(material);
        return byDye == null ? null : byDye.get(dye);
    }

    /** True if the item is a dyeable material for at least one usable dye. */
    public boolean isDyeable(Item material) {
        return dyeing.containsKey(material);
    }

    /** The colour a dye item selects in the tub, or null if it is not a usable (unambiguous) dye. */
    @Nullable
    public DyeColor dyeColor(Item dye) {
        return dyeColors.get(dye);
    }

    public List<WashingRecipe> allWashing() {
        return distinct(washing.values());
    }

    public List<DryingRecipe> allDrying() {
        return distinct(drying.values());
    }

    public List<SpinningRecipe> allSpinning() {
        return distinct(spinning.values());
    }

    public List<WeavingRecipe> allWeaving() {
        return distinct(weaving.values());
    }

    public List<UnravelingRecipe> allUnraveling() {
        return distinct(unraveling.values());
    }

    public List<DyeingRecipe> allDyeing() {
        List<DyeingRecipe> all = new ArrayList<>();
        dyeing.values().forEach(m -> all.addAll(m.values()));
        return distinct(all);
    }

    private static <R extends TextileRecipe> List<R> distinct(java.util.Collection<R> recipes) {
        Map<ResourceLocation, R> byId = new HashMap<>();
        recipes.forEach(r -> byId.put(r.getId(), r));
        List<R> list = new ArrayList<>(byId.values());
        list.sort(Comparator.comparing(TextileRecipe::getId));
        return list;
    }

    public List<String> problems() {
        return List.copyOf(problems);
    }

    public int acceptedCount() {
        return accepted.size();
    }

    /** Per-colour coverage of the core chain: raw -> wet -> clean -> yarn -> vanilla wool. Empty list = complete. */
    public List<String> coverageGaps() {
        List<String> gaps = new ArrayList<>();
        for (DyeColor color : DyeColor.values()) {
            WashingRecipe wash = washing(ModItems.material(Stage.RAW, color));
            if (wash == null || wash.result().getItem() != ModItems.material(Stage.WET, color)) gaps.add(color.getName() + ": washing");
            DryingRecipe dry = drying(ModItems.material(Stage.WET, color));
            if (dry == null || dry.result().getItem() != ModItems.material(Stage.CLEAN, color)) gaps.add(color.getName() + ": drying");
            SpinningRecipe spin = spinning(ModItems.material(Stage.CLEAN, color));
            if (spin == null || spin.result().getItem() != ModItems.material(Stage.YARN, color)) gaps.add(color.getName() + ": spinning");
            WeavingRecipe weave = weaving(ModItems.material(Stage.YARN, color));
            if (weave == null || weave.result().getItem() != VanillaColors.wool(color)) gaps.add(color.getName() + ": weaving");
        }
        return gaps;
    }

    /** The fixed-yield weaving recipe that turns string into white wool, if one is loaded and valid. */
    @Nullable
    public WeavingRecipe stringWeaving() {
        WeavingRecipe recipe = weaving(net.minecraft.world.item.Items.STRING);
        if (recipe == null || recipe.yieldPolicy() != WeavingRecipe.YieldPolicy.FIXED) return null;
        if (recipe.result().getItem() != net.minecraft.world.item.Items.WHITE_WOOL || recipe.inputCount() != 4) return null;
        return recipe;
    }
}
