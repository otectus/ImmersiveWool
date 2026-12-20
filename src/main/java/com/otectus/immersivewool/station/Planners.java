package com.otectus.immersivewool.station;

import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.data.ImportMapping;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.item.YarnItem;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.minigame.Craftsmanship;
import com.otectus.immersivewool.minigame.DryingMath;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.WeavingParams;
import com.otectus.immersivewool.recipe.DryingRecipe;
import com.otectus.immersivewool.recipe.DyeingRecipe;
import com.otectus.immersivewool.recipe.ImportResolver;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.recipe.SpinningRecipe;
import com.otectus.immersivewool.recipe.UnravelingRecipe;
import com.otectus.immersivewool.recipe.WashingRecipe;
import com.otectus.immersivewool.recipe.WeavingRecipe;
import com.otectus.immersivewool.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Pure planning for every station operation. Nothing here mutates a stack or a station. The same code runs on the
 * client (from the menu's synced slots, synced recipes and synced settings) and on the server (from the station), so
 * the preview a player reads is the reservation the server makes.
 */
public final class Planners {
    /** What an input stack stands for: an own material, or an import of one. */
    record Material(@Nullable Item ownItem, @Nullable ImportResolver.Resolved imported, @Nullable Stage stage, @Nullable DyeColor color) {
        static Material of(ItemStack stack, boolean client) {
            if (stack.getItem() instanceof MaterialItem material) {
                return new Material(stack.getItem(), null, material.stage(), material.color());
            }
            ImportResolver.Resolved resolved = ImportResolver.resolve(stack, client);
            if (resolved == null) return new Material(null, null, null, null);
            return new Material(resolved.usable() ? resolved.ownItem() : null, resolved, resolved.entry().stage(), resolved.color());
        }

        /** A refusal for an import that can not be used, or for own items carrying foreign data. */
        @Nullable
        Notice refusal(ItemStack stack) {
            if (imported != null) {
                return switch (imported.status()) {
                    case OK, APPROXIMATE -> null;
                    case CUSTOM_COLOR -> Notice.of("import.custom_color", String.format("%06X", imported.rgb()));
                    case UNKNOWN_METADATA -> Notice.of("import.unknown_metadata", stack.getHoverName());
                    case DISABLED -> Notice.of("import.disabled");
                };
            }
            if (ownItem instanceof YarnItem) {
                if (YarnData.hasForeignData(stack)) return Notice.of("foreign_data", stack.getHoverName());
                if (!YarnData.read(stack).supported()) return Notice.of("unsupported_grade");
                return null;
            }
            if (ownItem != null && stack.hasTag()) return Notice.of("foreign_data", stack.getHoverName());
            return null;
        }
    }

    // ------------------------------------------------------------------------------------------------- Wash Tub

    public static JobPlan wash(Level level, ItemStack input, int water, List<ItemStack> outputs) {
        boolean client = level.isClientSide();
        JobPlan plan = new JobPlan(Operation.WASHING);
        plan.takes = new int[Slots.TUB_SIZE];
        if (input.isEmpty()) return plan.block("tub.add_fleece");
        Material material = Material.of(input, client);
        if (material.stage() == null) return plan.block("no_recipe", input.getHoverName(), Component.translatable("operation.immersive_wool.washing"));
        if (material.stage() != Stage.RAW) {
            return plan.block("tub.only_raw", input.getHoverName(), Component.translatable(nextStation(material.stage())));
        }
        if (material.imported() != null && material.imported().entry().operation() == ImportMapping.Operation.SORTING) {
            return plan.block("import.sort_first", input.getHoverName());
        }
        Notice refusal = material.refusal(input);
        if (refusal != null) return block(plan, refusal);
        RecipeIndex index = RecipeIndex.get(level);
        WashingRecipe recipe = index.washing(material.ownItem());
        if (recipe == null) return plan.block("no_recipe", input.getHoverName(), Component.translatable("operation.immersive_wool.washing"));
        EffectiveSettings settings = EffectiveSettings.of(client);
        int units = Math.min(Math.min(input.getCount() / recipe.inputCount(), recipe.maxBatchUnits()), settings.activeBatchUnits());
        if (units <= 0) return plan.block("not_enough_input", recipe.inputCount(), input.getHoverName());
        plan.recipe = recipe;
        plan.units = units;
        plan.color = material.color();
        plan.approximate = material.imported() != null && material.imported().status() == ImportResolver.Status.APPROXIMATE;
        plan.takes[Slots.TUB_INPUT] = units * recipe.inputCount();
        plan.water = units * recipe.waterPerUnit();
        plan.duration = DryingMath.effectiveTicks(recipe.durationTicks(), settings.washTimeMultiplier());
        plan.resultTemplate = one(recipe.result());
        plan.resultCount = units * recipe.result().getCount();
        plan.headline = Component.translatable("headline.immersive_wool.wash", plan.takes[Slots.TUB_INPUT], input.getHoverName(),
                plan.resultCount, plan.resultTemplate.getHoverName());
        plan.costs.add(Component.translatable("cost.immersive_wool.water", plan.water, water));
        plan.costs.add(Component.translatable("cost.immersive_wool.time", seconds(plan.duration)));
        approximateNote(plan, material);
        if (water < plan.water) {
            return plan.block("tub.needs_water", plan.water - water, units);
        }
        int space = OutputSpace.capacity(outputs, plan.resultTemplate, 64);
        if (space < plan.resultCount) return plan.block("output_full", plan.resultCount - space);
        plan.hint = Notice.of("hint.start_wash");
        return plan;
    }

    public static JobPlan dye(Level level, ItemStack input, ItemStack dye, int water, List<ItemStack> outputs) {
        boolean client = level.isClientSide();
        JobPlan plan = new JobPlan(Operation.DYEING);
        plan.takes = new int[Slots.TUB_SIZE];
        if (input.isEmpty()) return plan.block("tub.add_dye_material");
        if (input.getItem() instanceof MaterialItem material && material.stage() != Stage.CLEAN && material.stage() != Stage.YARN) {
            return plan.block("tub.prepare_first", input.getHoverName());
        }
        if (input.getItem() instanceof YarnItem) {
            if (YarnData.hasForeignData(input)) return plan.block("foreign_data", input.getHoverName());
            if (!YarnData.read(input).supported()) return plan.block("unsupported_grade");
        } else if (input.hasTag()) {
            return plan.block("foreign_data", input.getHoverName());
        }
        RecipeIndex index = RecipeIndex.get(level);
        if (!index.isDyeable(input.getItem())) return plan.block("tub.cannot_dye", input.getHoverName());
        if (dye.isEmpty()) return plan.block("tub.add_dye");
        if (dye.hasTag()) return plan.block("foreign_data", dye.getHoverName());
        DyeingRecipe recipe = index.dyeing(input.getItem(), dye.getItem());
        if (recipe == null) return plan.block("tub.dye_unknown", dye.getHoverName());
        if (recipe.result().getItem() == input.getItem()) {
            return plan.block("tub.same_color", input.getHoverName());
        }
        EffectiveSettings settings = EffectiveSettings.of(client);
        int units = Math.min(Math.min(input.getCount() / recipe.inputCount(), recipe.maxBatchUnits()), settings.activeBatchUnits());
        if (units <= 0) return plan.block("not_enough_input", recipe.inputCount(), input.getHoverName());
        units = Math.min(units, dye.getCount() * recipe.unitsPerDye());
        plan.recipe = recipe;
        plan.units = units;
        plan.color = RecipeIndex.colorOfResult(recipe.result().getItem());
        plan.dye = (units + recipe.unitsPerDye() - 1) / recipe.unitsPerDye();
        plan.takes[Slots.TUB_INPUT] = units * recipe.inputCount();
        plan.takes[Slots.TUB_DYE] = plan.dye;
        plan.water = units * recipe.waterPerUnit();
        plan.duration = DryingMath.effectiveTicks(recipe.durationTicks(), settings.dyeTimeMultiplier());
        ItemStack template = one(recipe.result());
        if (recipe.preserveGrade() && input.getItem() instanceof YarnItem) {
            YarnData.withGrade(template, YarnData.read(input).gradeOrStandard());
            plan.notes.add(Component.translatable("note.immersive_wool.grade_kept"));
        }
        plan.resultTemplate = template;
        plan.resultCount = units * recipe.result().getCount();
        plan.headline = Component.translatable("headline.immersive_wool.dye", plan.takes[Slots.TUB_INPUT], input.getHoverName(),
                plan.resultCount, template.getHoverName());
        plan.costs.add(Component.translatable("cost.immersive_wool.dye", plan.dye, dye.getHoverName(), recipe.unitsPerDye()));
        plan.costs.add(Component.translatable("cost.immersive_wool.water", plan.water, water));
        plan.costs.add(Component.translatable("cost.immersive_wool.time", seconds(plan.duration)));
        if (water < plan.water) return plan.block("tub.needs_water_dye", plan.water - water, units);
        int space = OutputSpace.capacity(outputs, template, 64);
        if (space < plan.resultCount) return plan.block("output_full", plan.resultCount - space);
        plan.hint = Notice.of("hint.start_dye");
        return plan;
    }

    // ------------------------------------------------------------------------------------------------ Drying Rack

    /** Starting a rack lane: the whole lane dries as one batch. */
    public static JobPlan dry(Level level, ItemStack contents) {
        boolean client = level.isClientSide();
        JobPlan plan = new JobPlan(Operation.DRYING);
        if (contents.isEmpty()) return plan.block("rack.add_wet");
        Material material = Material.of(contents, client);
        if (material.stage() != Stage.WET) return plan.block("rack.only_wet", contents.getHoverName());
        Notice refusal = material.refusal(contents);
        if (refusal != null) return block(plan, refusal);
        DryingRecipe recipe = RecipeIndex.get(level).drying(material.ownItem());
        if (recipe == null) return plan.block("no_recipe", contents.getHoverName(), Component.translatable("operation.immersive_wool.drying"));
        if (contents.getCount() % recipe.inputCount() != 0) return plan.block("rack.multiple_of", recipe.inputCount());
        int units = contents.getCount() / recipe.inputCount();
        if (units > recipe.maxBatchUnits()) return plan.block("rack.too_many", recipe.maxBatchUnits());
        plan.recipe = recipe;
        plan.units = units;
        plan.color = material.color();
        plan.approximate = material.imported() != null && material.imported().status() == ImportResolver.Status.APPROXIMATE;
        int work = DryingMath.effectiveTicks(recipe.workTicks(), EffectiveSettings.of(client).dryTimeMultiplier());
        plan.duration = work;
        plan.requiredWork = DryingMath.requiredMilliWork(work);
        plan.resultTemplate = one(recipe.result());
        plan.resultCount = units * recipe.result().getCount();
        return plan;
    }

    /** Whether a stack may enter a rack lane at all (wet own fleece or a usable wet import with a drying recipe). */
    public static boolean dryable(Level level, ItemStack stack) {
        if (stack.isEmpty()) return false;
        Material material = Material.of(stack, level.isClientSide());
        if (material.stage() != Stage.WET || material.ownItem() == null || material.refusal(stack) != null) return false;
        if (material.imported() != null && material.imported().status() == ImportResolver.Status.APPROXIMATE) return false;
        return RecipeIndex.get(level).drying(material.ownItem()) != null;
    }

    // ---------------------------------------------------------------------------------------------- Spinning Wheel

    public static JobPlan spin(Level level, ItemStack input, ItemStack tool, List<ItemStack> outputs) {
        boolean client = level.isClientSide();
        JobPlan plan = new JobPlan(Operation.SPINNING);
        plan.takes = new int[Slots.WHEEL_SIZE];
        if (input.isEmpty()) return plan.block("wheel.add_fleece");
        Material material = Material.of(input, client);
        if (material.stage() == null) return plan.block("no_recipe", input.getHoverName(), Component.translatable("operation.immersive_wool.spinning"));
        if (material.stage() == Stage.YARN) return plan.block("wheel.already_yarn");
        if (material.stage() != Stage.CLEAN) return plan.block("wheel.prepare_first", input.getHoverName());
        Notice refusal = material.refusal(input);
        if (refusal != null) return block(plan, refusal);
        SpinningRecipe recipe = RecipeIndex.get(level).spinning(material.ownItem());
        if (recipe == null) return plan.block("no_recipe", input.getHoverName(), Component.translatable("operation.immersive_wool.spinning"));
        SpinningParams params = WoolData.of(client).spinningProfile(recipe.profile());
        if (params == null) return plan.block("no_profile");
        EffectiveSettings settings = EffectiveSettings.of(client);
        int units = Math.min(Math.min(input.getCount() / recipe.inputCount(), recipe.maxBatchUnits()), settings.activeBatchUnits());
        if (units <= 0) return plan.block("not_enough_input", recipe.inputCount(), input.getHoverName());
        plan.recipe = recipe;
        plan.units = units;
        plan.color = material.color();
        plan.spinning = params;
        plan.approximate = material.imported() != null && material.imported().status() == ImportResolver.Status.APPROXIMATE;
        plan.takes[Slots.WHEEL_INPUT] = units * recipe.inputCount();
        plan.resultTemplate = one(recipe.result());
        plan.resultCount = units * recipe.result().getCount();
        plan.wear = Craftsmanship.nominalWear(units);
        plan.duration = params.countInTicks() + params.cardingWork() + params.spinTicks();
        plan.headline = Component.translatable("headline.immersive_wool.spin", plan.takes[Slots.WHEEL_INPUT], input.getHoverName(),
                plan.resultCount, plan.resultTemplate.getHoverName());
        plan.costs.add(Component.translatable("cost.immersive_wool.session", params.nominalSeconds()));
        approximateNote(plan, material);
        if (!toolCheck(plan, recipe.tool(), tool, Slots.WHEEL_TOOL, "wheel.add_carders", units)) return plan;
        int space = recipe.gradePolicy() == SpinningRecipe.GradePolicy.SPINNING_GRADE
                ? OutputSpace.capacityAnyGrade(outputs, plan.resultTemplate, 64)
                : OutputSpace.capacity(outputs, plan.resultTemplate, 64);
        if (space < plan.resultCount) return plan.block("output_full", plan.resultCount - space);
        plan.hint = Notice.of("hint.start_spin");
        return plan;
    }

    public static JobPlan unravel(Level level, ItemStack input, ItemStack tool, List<ItemStack> outputs) {
        JobPlan plan = new JobPlan(Operation.UNRAVELING);
        plan.takes = new int[Slots.WHEEL_SIZE];
        if (input.isEmpty()) return plan.block("wheel.add_unravel");
        UnravelingRecipe recipe = RecipeIndex.get(level).unraveling(input.getItem());
        if (recipe == null) return plan.block("wheel.cannot_unravel", input.getHoverName());
        if (input.hasTag()) return plan.block("foreign_data", input.getHoverName());
        EffectiveSettings settings = EffectiveSettings.of(level.isClientSide());
        int units = Math.min(Math.min(input.getCount() / recipe.inputCount(), recipe.maxBatchUnits()), settings.activeBatchUnits());
        if (units <= 0) return plan.block("not_enough_input", recipe.inputCount(), input.getHoverName());
        plan.recipe = recipe;
        plan.units = units;
        plan.takes[Slots.WHEEL_INPUT] = units * recipe.inputCount();
        plan.resultTemplate = one(recipe.result());
        plan.resultCount = units * recipe.result().getCount();
        plan.wear = Craftsmanship.nominalWear(units);
        plan.duration = recipe.durationTicks();
        plan.headline = Component.translatable("headline.immersive_wool.unravel", plan.takes[Slots.WHEEL_INPUT], input.getHoverName(),
                plan.resultCount, plan.resultTemplate.getHoverName());
        plan.costs.add(Component.translatable("cost.immersive_wool.time", seconds(plan.duration)));
        plan.notes.add(Component.translatable("note.immersive_wool.lossy"));
        if (!toolCheck(plan, recipe.tool(), tool, Slots.WHEEL_TOOL, "wheel.add_carders", units)) return plan;
        int space = OutputSpace.capacity(outputs, plan.resultTemplate, 64);
        if (space < plan.resultCount) return plan.block("output_full", plan.resultCount - space);
        plan.hint = Notice.of("hint.start_unravel");
        return plan;
    }

    /** Sorting imported crumbled wool into Raw Fleece with Hand Carders: count preserved, nothing extra. */
    public static JobPlan sort(Level level, ItemStack input, ItemStack tool, List<ItemStack> outputs) {
        JobPlan plan = new JobPlan(Operation.SORTING);
        plan.takes = new int[Slots.WHEEL_SIZE];
        if (input.isEmpty()) return plan.block("wheel.add_sort");
        Material material = Material.of(input, level.isClientSide());
        if (material.imported() == null || material.imported().entry().operation() != ImportMapping.Operation.SORTING) {
            return plan.block("wheel.cannot_sort", input.getHoverName());
        }
        Notice refusal = material.refusal(input);
        if (refusal != null) return block(plan, refusal);
        EffectiveSettings settings = EffectiveSettings.of(level.isClientSide());
        int units = Math.min(input.getCount(), settings.activeBatchUnits());
        plan.units = units;
        plan.color = material.color();
        plan.approximate = material.imported().status() == ImportResolver.Status.APPROXIMATE;
        plan.takes[Slots.WHEEL_INPUT] = units;
        plan.resultTemplate = new ItemStack(ModItems.material(Stage.RAW, material.color()));
        plan.resultCount = units;
        plan.wear = Craftsmanship.nominalWear(units);
        plan.duration = Slots.SORTING_TICKS;
        plan.headline = Component.translatable("headline.immersive_wool.sort", units, input.getHoverName(), units, plan.resultTemplate.getHoverName());
        plan.costs.add(Component.translatable("cost.immersive_wool.time", seconds(plan.duration)));
        approximateNote(plan, material);
        Ingredient carders = Ingredient.of(com.otectus.immersivewool.registry.ModTags.CARDING_TOOLS);
        if (!toolCheck(plan, carders, tool, Slots.WHEEL_TOOL, "wheel.add_carders", units)) return plan;
        int space = OutputSpace.capacity(outputs, plan.resultTemplate, 64);
        if (space < plan.resultCount) return plan.block("output_full", plan.resultCount - space);
        plan.hint = Notice.of("hint.start_sort");
        return plan;
    }

    // ----------------------------------------------------------------------------------------------- Weaver's Loom

    public static JobPlan weave(Level level, List<ItemStack> inputs, ItemStack tool, List<ItemStack> outputs, boolean mixGrades) {
        boolean client = level.isClientSide();
        ItemStack first = ItemStack.EMPTY;
        for (ItemStack stack : inputs) {
            if (!stack.isEmpty()) {
                first = stack;
                break;
            }
        }
        RecipeIndex index = RecipeIndex.get(level);
        WeavingRecipe recipe = first.isEmpty() ? null : index.weaving(first.getItem());
        boolean artisan = recipe != null && recipe.yieldPolicy() == WeavingRecipe.YieldPolicy.ARTISAN_WOOL;
        JobPlan plan = new JobPlan(artisan ? Operation.WEAVING : Operation.FIXED_WEAVING);
        plan.takes = new int[Slots.LOOM_SIZE];
        if (first.isEmpty()) return plan.block("loom.add_yarn");
        if (recipe == null) {
            if (first.getItem() instanceof MaterialItem material && material.stage() != Stage.YARN) {
                return plan.block("loom.spin_first", first.getHoverName());
            }
            return plan.block("loom.cannot_weave", first.getHoverName());
        }
        // Eligible stacks: the first stack's item; one grade unless Mix grades is on. Colours never mix.
        YarnGrade firstGrade = null;
        if (artisan) {
            if (YarnData.hasForeignData(first)) return plan.block("foreign_data", first.getHoverName());
            YarnData.Read read = YarnData.read(first);
            if (!read.supported()) return plan.block("unsupported_grade");
            firstGrade = read.gradeOrStandard();
        } else if (first.hasTag()) {
            return plan.block("foreign_data", first.getHoverName());
        }
        int[] eligible = new int[Slots.LOOM_INPUTS];
        int total = 0;
        boolean otherStacks = false;
        Map<YarnGrade, Integer> grades = new EnumMap<>(YarnGrade.class);
        for (int i = 0; i < Slots.LOOM_INPUTS; i++) {
            ItemStack stack = inputs.get(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() != first.getItem()) {
                otherStacks = true;
                continue;
            }
            if (artisan) {
                if (YarnData.hasForeignData(stack) || !YarnData.read(stack).supported()) {
                    otherStacks = true;
                    continue;
                }
                YarnGrade grade = YarnData.read(stack).gradeOrStandard();
                if (!mixGrades && grade != firstGrade) {
                    otherStacks = true;
                    continue;
                }
            } else if (stack.hasTag()) {
                otherStacks = true;
                continue;
            }
            eligible[i] = stack.getCount();
            total += stack.getCount();
        }
        EffectiveSettings settings = EffectiveSettings.of(client);
        int units = Math.min(Math.min(total / recipe.inputCount(), recipe.maxBatchUnits()), settings.activeBatchUnits());
        if (units <= 0) return plan.block("not_enough_input", recipe.inputCount(), first.getHoverName());
        int toTake = units * recipe.inputCount();
        long weighted = 0;
        for (int i = 0; i < Slots.LOOM_INPUTS && toTake > 0; i++) {
            int take = Math.min(eligible[i], toTake);
            if (take <= 0) continue;
            plan.takes[Slots.LOOM_INPUT_FIRST + i] = take;
            toTake -= take;
            if (artisan) {
                YarnGrade grade = YarnData.read(inputs.get(i)).gradeOrStandard();
                weighted += (long) take * grade.representativeScore();
                grades.merge(grade, take, Integer::sum);
            }
        }
        plan.recipe = recipe;
        plan.units = units;
        plan.color = RecipeIndex.colorOfResult(recipe.result().getItem());
        plan.resultTemplate = one(recipe.result());
        plan.resultCount = units * recipe.result().getCount();
        plan.wear = Craftsmanship.nominalWear(plan.resultCount);
        int taken = units * recipe.inputCount();
        if (artisan) {
            WeavingParams params = WoolData.of(client).weavingProfile(recipe.profile());
            if (params == null) return plan.block("no_profile");
            plan.weaving = params;
            plan.yarnWeighted = weighted;
            plan.yarnTotal = taken;
            plan.bonusPercent = settings.maxBonusPercent();
            plan.maxBonus = Craftsmanship.maxBonusWool(plan.resultCount, plan.bonusPercent);
            plan.duration = params.countInTicks() + params.scoredTicks() + params.finishTicks();
            plan.headline = Component.translatable("headline.immersive_wool.weave", taken, first.getHoverName(),
                    plan.resultCount, plan.resultTemplate.getHoverName());
            plan.notes.add(plan.maxBonus > 0
                    ? Component.translatable("note.immersive_wool.bonus", plan.maxBonus)
                    : Component.translatable("note.immersive_wool.bonus_none"));
            if (grades.size() > 1) {
                plan.notes.add(Component.translatable("note.immersive_wool.mixed_score", Craftsmanship.representativeYarnScore(weighted, taken)));
            }
            plan.costs.add(Component.translatable("cost.immersive_wool.session", params.nominalSeconds()));
        } else {
            plan.duration = recipe.durationTicks();
            plan.headline = Component.translatable("headline.immersive_wool.weave_fixed", taken, first.getHoverName(),
                    plan.resultCount, plan.resultTemplate.getHoverName());
            plan.notes.add(Component.translatable("note.immersive_wool.no_bonus"));
            plan.costs.add(Component.translatable("cost.immersive_wool.time", seconds(plan.duration)));
        }
        if (otherStacks) plan.notes.add(Component.translatable("note.immersive_wool.other_stacks"));
        if (!toolCheck(plan, recipe.tool(), tool, Slots.LOOM_TOOL, "loom.add_shuttle", plan.resultCount)) return plan;
        int space = OutputSpace.capacity(outputs, plan.resultTemplate, 64);
        int needed = plan.resultCount + plan.maxBonus;
        if (space < needed) return plan.block("output_full", needed - space);
        plan.hint = Notice.of(artisan ? "hint.start_weave" : "hint.start_weave_fixed");
        return plan;
    }

    // ------------------------------------------------------------------------------------------------------ shared

    /** Tool presence, match and durability (spec 5: nominal charge must fit before reservation). */
    private static boolean toolCheck(JobPlan plan, Ingredient required, ItemStack tool, int toolSlot, String missingKey, int units) {
        plan.toolSlot = toolSlot;
        plan.costs.add(Component.translatable("cost.immersive_wool.wear", requiredName(required), plan.wear,
                tool.isEmpty() || !tool.isDamageableItem() ? "-" : String.valueOf(tool.getMaxDamage() - tool.getDamageValue())));
        if (tool.isEmpty()) {
            plan.block(missingKey);
            return false;
        }
        if (!required.test(tool)) {
            plan.block("wrong_tool", tool.getHoverName(), requiredName(required));
            return false;
        }
        if (tool.isDamageableItem()) {
            int remaining = tool.getMaxDamage() - tool.getDamageValue();
            if (remaining < plan.wear) {
                plan.block("tool_worn", remaining, remaining * Craftsmanship.UNITS_PER_WEAR_POINT);
                return false;
            }
        }
        return true;
    }

    private static Component requiredName(Ingredient required) {
        ItemStack[] items = required.getItems();
        return items.length == 0 ? Component.literal("?") : items[0].getHoverName();
    }

    private static void approximateNote(JobPlan plan, Material material) {
        if (material.imported() != null && material.imported().status() == ImportResolver.Status.APPROXIMATE) {
            plan.notes.add(Component.translatable("note.immersive_wool.approximate", String.format("%06X", material.imported().rgb()),
                    Component.translatable("color.minecraft." + material.color().getName())));
        }
    }

    private static JobPlan block(JobPlan plan, Notice notice) {
        if (plan.blocker == null) plan.blocker = notice;
        return plan;
    }

    private static String nextStation(Stage stage) {
        return switch (stage) {
            case RAW -> "block.immersive_wool.wash_tub";
            case WET -> "block.immersive_wool.drying_rack";
            case CLEAN, YARN -> stage == Stage.CLEAN ? "block.immersive_wool.spinning_wheel" : "block.immersive_wool.weavers_loom";
        };
    }

    private static ItemStack one(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setCount(1);
        return copy;
    }

    public static String seconds(int ticks) {
        int tenths = Math.round(ticks / 2F);
        return tenths % 10 == 0 ? String.valueOf(tenths / 10) : (tenths / 10) + "." + (tenths % 10);
    }

    private Planners() {}
}
