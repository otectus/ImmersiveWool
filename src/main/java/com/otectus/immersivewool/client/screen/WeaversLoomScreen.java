package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.menu.WeaversLoomMenu;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.Planners;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class WeaversLoomScreen extends ActiveStationScreen<WeaversLoomMenu> {
    private final WeavingView view = new WeavingView();

    public WeaversLoomScreen(WeaversLoomMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected int infoX() {
        return 110;
    }

    @Override
    protected String helpPage() {
        return "weaving";
    }

    @Override
    protected void addStationButtons() {
        addCommonButtons(6);
        actionButton(() -> Component.translatable(menu.mixGrades() ? "button.immersive_wool.mix_on" : "button.immersive_wool.mix_off"),
                98, 130, StationAction.TOGGLE_MIX_GRADES, () -> !hasJob());
    }

    @Override
    protected JobPlan plan() {
        List<ItemStack> inputs = new ArrayList<>();
        for (int i = 0; i < Slots.LOOM_INPUTS; i++) inputs.add(menu.getSlot(Slots.LOOM_INPUT_FIRST + i).getItem());
        List<ItemStack> outputs = List.of(menu.getSlot(Slots.LOOM_OUT_A).getItem(), menu.getSlot(Slots.LOOM_OUT_B).getItem());
        return Planners.weave(minecraft.level, inputs, menu.getSlot(Slots.LOOM_TOOL).getItem(), outputs, menu.mixGrades());
    }

    @Override
    protected int materialRgb() {
        ItemStack yarn = menu.loom().clientYarn();
        if (yarn.isEmpty()) yarn = menu.getSlot(0).getItem();
        if (menu.loom().view() != null && menu.loom().view().color() != null) return Panels.dyeRgb(menu.loom().view().color());
        return yarn.getItem() instanceof MaterialItem material ? Panels.dyeRgb(material.color()) : 0xF0F0F0;
    }

    @Override
    protected net.minecraft.world.item.ItemStack slotGhost(int index) {
        var slot = menu.stationSlot(index);
        if (slot != null && slot.output()) return net.minecraft.world.item.ItemStack.EMPTY;
        if (index == Slots.LOOM_TOOL) return new net.minecraft.world.item.ItemStack(com.otectus.immersivewool.registry.ModItems.WEAVERS_SHUTTLE.get());
        return new net.minecraft.world.item.ItemStack(com.otectus.immersivewool.registry.ModItems.material(com.otectus.immersivewool.material.Stage.YARN, net.minecraft.world.item.DyeColor.WHITE));
    }

    @Override
    protected Component slotHint(int index) {
        if (index == Slots.LOOM_TOOL) return Component.translatable("tooltip.immersive_wool.slot_tool").append("\n").append(new net.minecraft.world.item.ItemStack(com.otectus.immersivewool.registry.ModItems.WEAVERS_SHUTTLE.get()).getHoverName());
        return super.slotHint(index);
    }

    @Override
    protected void renderStationBackground(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, Component.translatable("label.immersive_wool.output"), leftPos + 70, topPos + 29, Panels.dim(), false);
        GuiArt.icon(g, "arrow", leftPos + 56, topPos + 42);
        g.drawString(font, Component.translatable("label.immersive_wool.yarn"), leftPos + 8, topPos + 29, Panels.dim(), false);
        g.drawString(font, Component.translatable("label.immersive_wool.shuttle"), leftPos + 6, topPos + 83, Panels.dim(), false);
    }

    @Override
    protected void tickSessionView() {
        if (session != null) view.tick(session);
    }

    @Override
    protected void renderSession(GuiGraphics g, int x, int y, int mouseX, int mouseY, float partialTick) {
        if (session != null) view.render(g, font, session, x, y, materialRgb(), mouseX, mouseY, partialTick);
        Component legend = Component.translatable("session.immersive_wool.legend", com.otectus.immersivewool.client.KeyBindings.HELP.getTranslatedKeyMessage());
        Panels.bounded(g, font, legend, leftPos + 8, topPos + 158, 52, 6, Panels.dim());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (session != null && !session.ended() && menu.sessionView()) {
            if (button == 0 && ClientConfig.MOUSE_CONTROLS.get() && view.pointer(session, mx, my, leftPos + 6, topPos + TOP_Y, true)) return true;
            if (button == 1 && ClientConfig.MOUSE_CONTROLS.get() && inBounds(mx, my, leftPos + 6, topPos + TOP_Y, WeavingView.WIDTH, WeavingView.HEIGHT)) {
                session.input.pointerPack = true;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (session != null) view.pointer(session, mx, my, leftPos + 6, topPos + TOP_Y, false);
        return super.mouseReleased(mx, my, button);
    }
}
