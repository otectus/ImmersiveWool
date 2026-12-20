package com.otectus.immersivewool.client.compat.jei;

import com.otectus.immersivewool.recipe.TextileRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * One JEI category per station operation, drawn with JEI's own slot and arrow drawables. Each recipe shows its inputs
 * (with per-unit counts), an optional tool or dye, the output per unit and the lines that matter: batch scaling, water,
 * tool wear, guaranteed output and the bonus ceiling, all from the synced recipe and settings.
 */
public class TextileCategory<R extends TextileRecipe> implements IRecipeCategory<R> {
    private static final int WIDTH = 160;
    private static final int HEIGHT = 112;

    private final RecipeType<R> type;
    private final Component title;
    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;
    private final IDrawable arrow;
    private final Function<R, Ingredient> extra;
    private final RecipeIngredientRole extraRole;
    private final Function<R, List<Component>> lines;

    public TextileCategory(IGuiHelper helper, RecipeType<R> type, String titleKey, ItemStack icon,
                           Function<R, Ingredient> extra, RecipeIngredientRole extraRole, Function<R, List<Component>> lines) {
        this.type = type;
        this.title = Component.translatable(titleKey);
        this.background = helper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = helper.createDrawableItemStack(icon);
        this.slot = helper.getSlotDrawable();
        this.arrow = helper.getRecipeArrow();
        this.extra = extra;
        this.extraRole = extraRole;
        this.lines = lines;
    }

    @Override
    public RecipeType<R> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, R recipe, IFocusGroup focuses) {
        List<ItemStack> inputs = new ArrayList<>();
        for (ItemStack stack : recipe.ingredient().getItems()) inputs.add(stack.copyWithCount(recipe.inputCount()));
        builder.addSlot(RecipeIngredientRole.INPUT, 5, 5).addItemStacks(inputs).setBackground(slot, -1, -1);
        Ingredient other = extra.apply(recipe);
        if (other != null && !other.isEmpty()) {
            builder.addSlot(extraRole, 25, 5).addItemStacks(Arrays.asList(other.getItems())).setBackground(slot, -1, -1);
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 75, 5).addItemStack(recipe.result().copy()).setBackground(slot, -1, -1);
    }

    @Override
    public void draw(R recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        arrow.draw(g, 47, 5);
        int y = 26;
        for (Component line : lines.apply(recipe)) {
            for (var part : Minecraft.getInstance().font.split(line, WIDTH - 4)) {
                g.drawString(Minecraft.getInstance().font, part, 2, y, 0x404040, false);
                y += 9;
            }
        }
    }
}
