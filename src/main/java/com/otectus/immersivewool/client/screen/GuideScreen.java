package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.client.ClientHistory;
import com.otectus.immersivewool.client.ClientHooks;
import com.otectus.immersivewool.client.KeyBindings;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.harvest.HarvestOwnership;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.minigame.Craftsmanship;
import com.otectus.immersivewool.registry.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Woolworker's Notes. Short pages with item icons and live data: station recipes are read from the current recipe
 * manager (so a datapack that changes them changes this page), controls show the player's bindings, yield examples
 * use the server's synced bonus cap, and the compatibility page shows the effective source owner.
 */
public class GuideScreen extends Screen {
    private static final String[] PAGES = {"first_bed", "materials", "washing", "drying", "spinning", "weaving", "yield",
            "workshop", "automation", "compatibility", "history"};
    private static final int W = 320;
    private static final int H = 236;

    @Nullable private final Screen previous;
    private int page;
    private int left;
    private int top;
    private int scroll;
    private int maxScroll;
    private final List<Button> pageButtons = new ArrayList<>();

    public GuideScreen(@Nullable Screen previous, @Nullable String page) {
        super(Component.translatable("item.immersive_wool.woolworkers_notes"));
        this.previous = previous;
        for (int i = 0; i < PAGES.length; i++) {
            if (PAGES[i].equals(page)) this.page = i;
        }
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        pageButtons.clear();
        for (int i = 0; i < PAGES.length; i++) {
            int index = i;
            Button button = addRenderableWidget(Button.builder(Component.translatable("guide.immersive_wool." + PAGES[i] + ".title"), b -> {
                page = index;
                scroll = 0;
            }).bounds(left + 6, top + 27 + i * 15, 82, 14).build(ArtButton::new));
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(button.getMessage()));
            pageButtons.add(button);
        }
        addRenderableWidget(Button.builder(Component.translatable("accessibility.immersive_wool.title"),
                b -> minecraft.setScreen(new AccessibilityScreen(this))).bounds(left + W - 106, top + 5, 100, 17).build(ArtButton::new));
        addRenderableWidget(Button.builder(Component.translatable("button.immersive_wool.practice_spinning"),
                b -> ClientHooks.openPractice(Operation.SPINNING)).bounds(left + 96, top + H - 22, 104, 16).build(ArtButton::new));
        addRenderableWidget(Button.builder(Component.translatable("button.immersive_wool.practice_weaving"),
                b -> ClientHooks.openPractice(Operation.WEAVING)).bounds(left + 204, top + H - 22, 104, 16).build(ArtButton::new));
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose()).bounds(left + 6, top + H - 22, 82, 16).build(ArtButton::new));
        addRenderableWidget(Button.builder(Component.translatable("tooltip.immersive_wool.scroll_up"), b -> scroll = Math.max(0, scroll - 40)).bounds(left + W - 19, top + 28, 12, 16).build(ArtButton::new))
                .setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("tooltip.immersive_wool.scroll_up")));
        addRenderableWidget(Button.builder(Component.translatable("tooltip.immersive_wool.scroll_down"), b -> scroll = Math.min(maxScroll, scroll + 40)).bounds(left + W - 19, top + H - 42, 12, 16).build(ArtButton::new))
                .setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("tooltip.immersive_wool.scroll_down")));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        Panels.panel(g, left, top, W, H);
        Panels.header(g, left, top, W);
        g.drawString(font, title, left + 8, top + 9, 0xFFF1D8, false);
        for (int i = 0; i < pageButtons.size(); i++) pageButtons.get(i).active = i != page;
        Panels.inset(g, left + 92, top + 26, W - 98, H - 52);
        int x = left + 98;
        int y = top + 32 - scroll;
        int w = W - 126;
        g.enableScissor(left + 94, top + 28, left + W - 22, top + H - 30);
        String key = PAGES[page];
        g.drawString(font, Component.translatable("guide.immersive_wool." + key + ".title"), x, y, 0xFFE0A0, false);
        y += 12;
        switch (key) {
            case "first_bed" -> y = firstBed(g, x, y, w, mouseX, mouseY);
            case "spinning" -> y = paragraph(g, Component.translatable(
                    "guide.immersive_wool.spinning.controls",
                    com.otectus.immersivewool.client.station.FocusKeys.PRIMARY.getTranslatedKeyMessage(),
                    com.otectus.immersivewool.client.station.FocusKeys.SECONDARY.getTranslatedKeyMessage(),
                    com.otectus.immersivewool.client.station.FocusKeys.OUT.getTranslatedKeyMessage(),
                    com.otectus.immersivewool.client.station.FocusKeys.IN.getTranslatedKeyMessage()), x, y, w);
            case "weaving" -> y = paragraph(g, Component.translatable("guide.immersive_wool.weaving.controls",
                    com.otectus.immersivewool.client.station.FocusKeys.BOOK.getTranslatedKeyMessage(),
                    com.otectus.immersivewool.client.station.FocusKeys.OUT.getTranslatedKeyMessage(),
                    com.otectus.immersivewool.client.station.FocusKeys.PRIMARY.getTranslatedKeyMessage(),
                    com.otectus.immersivewool.client.station.FocusKeys.IN.getTranslatedKeyMessage()), x, y, w);
            case "yield" -> y = yieldTable(g, x, y, w);
            case "compatibility" -> y = compatibility(g, x, y, w);
            case "history" -> y = history(g, x, y, w);
            default -> {
            }
        }
        for (int i = 0; i < 6; i++) {
            String lang = "guide.immersive_wool." + key + "." + i;
            if (!net.minecraft.client.resources.language.I18n.exists(lang)) break;
            y = paragraph(g, Component.translatable(lang), x, y, w);
        }
        g.disableScissor();
        maxScroll = Math.max(0, y + scroll - (top + H - 32));
        scroll = Math.min(scroll, maxScroll);
        if (maxScroll > 0) {
            int track = H - 104;
            int sy = top + 48 + (int) ((long) scroll * (track - 12) / maxScroll);
            GuiArt.frame(g, "track", left + W - 16, top + 48, 6, track);
            GuiArt.frame(g, "button", left + W - 16, sy, 6, 12);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private int paragraph(GuiGraphics g, Component text, int x, int y, int w) {
        return Panels.wrapped(g, font, text, x, y, w, 0xE8E8E8) + 3;
    }

    private int firstBed(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY) {
        Item[] stations = {ModItems.WASH_TUB.get(), ModItems.DRYING_RACK.get(), ModItems.SPINNING_WHEEL.get(),
                ModItems.WEAVERS_LOOM.get(), ModItems.HAND_CARDERS.get(), ModItems.WEAVERS_SHUTTLE.get()};
        int col = 0;
        int rowY = y;
        for (Item item : stations) {
            int gx = x + col * 104;
            recipeGrid(g, gx, rowY, item, mouseX, mouseY);
            col++;
            if (col == 2) {
                col = 0;
                rowY += 33;
            }
        }
        return rowY + 2;
    }

    /** Draws the current crafting recipe of an item as a 3x3 grid of icons, an arrow and the result. */
    private void recipeGrid(GuiGraphics g, int x, int y, Item result, int mouseX, int mouseY) {
        if (minecraft == null || minecraft.level == null) return;
        CraftingRecipe found = null;
        for (CraftingRecipe recipe : minecraft.level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (recipe.getResultItem(minecraft.level.registryAccess()).is(result)) {
                found = recipe;
                break;
            }
        }
        int cell = 10;
        long cycle = com.otectus.immersivewool.config.ClientConfig.REDUCED_MOTION.get() ? 0 : System.currentTimeMillis() / 2000;
        List<Ingredient> ingredients = found == null ? List.of() : found.getIngredients();
        int width = found instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        for (int i = 0; i < 9; i++) GuiArt.sprite(g, Panels.highContrast() ? "slot_hc" : "slot", x + (i % 3) * cell, y + (i / 3) * cell, cell, cell, 18, 18);
        List<ItemStack> shown = new ArrayList<>();
        for (int i = 0; i < ingredients.size(); i++) {
            ItemStack[] options = ingredients.get(i).getItems();
            if (options.length == 0) continue;
            ItemStack stack = options[(int) (cycle % options.length)];
            int cx = x + (i % width) * cell;
            int cy = y + (i / width) * cell;
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0);
            g.pose().scale(0.6F, 0.6F, 1);
            g.renderItem(stack, 0, 0);
            g.pose().popPose();
            shown.add(stack);
            if (mouseY >= top + 28 && mouseY < top + H - 30 && mouseX >= cx && mouseX < cx + cell && mouseY >= cy && mouseY < cy + cell) setTooltipForNextRenderPass(stack.getHoverName());
        }
        GuiArt.icon(g, "arrow", x + 3 * cell + 1, y + cell - 1);
        g.renderItem(new ItemStack(result), x + 3 * cell + 14, y + cell - 4);
        if (found == null) g.drawString(font, Component.translatable("guide.immersive_wool.no_recipe"), x, y + 31, 0xFF8080, false);
        if (mouseY >= top + 28 && mouseY < top + H - 30 && mouseX >= x + 3 * cell + 14 && mouseX < x + 3 * cell + 30 && mouseY >= y + cell - 4 && mouseY < y + cell + 12) {
            setTooltipForNextRenderPass(new ItemStack(result).getHoverName());
        }
    }

    private int yieldTable(GuiGraphics g, int x, int y, int w) {
        int cap = EffectiveSettings.client().maxBonusPercent();
        y = paragraph(g, Component.translatable("guide.immersive_wool.yield.cap", cap), x, y, w);
        int[] qualities = {0, 50, 70, 85, 100};
        for (int q : qualities) {
            int bonus = Craftsmanship.bonusWool(16, q, cap);
            y = Panels.wrapped(g, font, Component.translatable("guide.immersive_wool.yield.row", q, 16, bonus, 16 + bonus), x, y, w, 0xE8E8E8);
        }
        y += 2;
        StringBuilder grades = new StringBuilder();
        for (YarnGrade grade : YarnGrade.values()) grades.append(Component.translatable(grade.translationKey()).getString())
                .append(' ').append(grade.minScore()).append("+ (").append(grade.representativeScore()).append(")  ");
        return paragraph(g, Component.literal(grades.toString().trim()), x, y, w);
    }

    private int compatibility(GuiGraphics g, int x, int y, int w) {
        EffectiveSettings settings = EffectiveSettings.client();
        HarvestOwnership.Status status = settings.ownerStatus();
        y = paragraph(g, Component.translatable(status.translationKey()), x, y, w);
        if (!settings.ownerDetail().isEmpty()) y = paragraph(g, Component.literal(settings.ownerDetail()), x, y, w);
        y = paragraph(g, Component.translatable("guide.immersive_wool.compatibility.mode", settings.acquisitionMode(), settings.harvestOwnerSetting()), x, y, w);
        return paragraph(g, Component.translatable(settings.replaceStringToWool() ? "guide.immersive_wool.compatibility.string_routed"
                : "guide.immersive_wool.compatibility.string_vanilla"), x, y, w);
    }

    private int history(GuiGraphics g, int x, int y, int w) {
        List<ClientHistory.Entry> entries = ClientHistory.entries();
        if (entries.isEmpty()) return paragraph(g, Component.translatable("guide.immersive_wool.history.empty"), x, y, w);
        for (ClientHistory.Entry entry : entries) {
            boolean spin = entry.operation().equals(Operation.SPINNING.name());
            Component line = spin
                    ? Component.translatable("guide.immersive_wool.history.spin", entry.score(), entry.base())
                    : Component.translatable("guide.immersive_wool.history.weave", entry.score(), entry.craftsmanship(), entry.base(), entry.bonus());
            y = Panels.wrapped(g, font, line, x, y, w, 0xE8E8E8);
        }
        return y;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        scroll = net.minecraft.util.Mth.clamp(scroll - (int) (amount * 20), 0, maxScroll);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        switch (key) {
            case org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN -> scroll = Math.min(maxScroll, scroll + 100);
            case org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP -> scroll = Math.max(0, scroll - 100);
            case org.lwjgl.glfw.GLFW.GLFW_KEY_HOME -> scroll = 0;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_END -> scroll = maxScroll;
            default -> { return super.keyPressed(key, scan, modifiers); }
        }
        return true;
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(previous);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
