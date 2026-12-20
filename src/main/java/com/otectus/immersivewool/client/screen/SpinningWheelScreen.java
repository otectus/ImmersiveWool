package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.menu.SpinningWheelMenu;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.Planners;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class SpinningWheelScreen extends ActiveStationScreen<SpinningWheelMenu> {
    private final SpinningView view = new SpinningView();

    public SpinningWheelScreen(SpinningWheelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected int infoX() {
        return 110;
    }

    @Override
    protected String helpPage() {
        return "spinning";
    }

    private Component modeLabel() {
        return Component.translatable(switch (menu.mode()) {
            case SpinningWheelBlockEntity.MODE_UNRAVEL -> "button.immersive_wool.mode_unravel";
            case SpinningWheelBlockEntity.MODE_SORT -> "button.immersive_wool.mode_sort";
            default -> "button.immersive_wool.mode_spin";
        });
    }

    private StationAction nextMode() {
        boolean sortAvailable = !com.otectus.immersivewool.data.WoolData.client().importMappings().isEmpty();
        return switch (menu.mode()) {
            case SpinningWheelBlockEntity.MODE_SPIN -> StationAction.MODE_UNRAVEL;
            case SpinningWheelBlockEntity.MODE_UNRAVEL -> sortAvailable ? StationAction.MODE_SORT : StationAction.MODE_SPIN;
            default -> StationAction.MODE_SPIN;
        };
    }

    @Override
    protected void addStationButtons() {
        addCommonButtons(6);
        addSpec(modeLabel(), 98, BUTTON_Y, 64, () -> send(nextMode()), () -> !hasJob(), this::modeLabel);
        actionButton(() -> Component.translatable((menu.value(4) & StationBlockEntity.FLAG_AUTO) != 0
                ? "button.immersive_wool.auto_on" : "button.immersive_wool.auto_off"), 166, 62, StationAction.TOGGLE_AUTO,
                () -> !hasJob() && menu.mode() == SpinningWheelBlockEntity.MODE_UNRAVEL);
    }

    @Override
    protected JobPlan plan() {
        List<ItemStack> outputs = List.of(menu.getSlot(Slots.WHEEL_OUT_A).getItem(), menu.getSlot(Slots.WHEEL_OUT_B).getItem());
        ItemStack input = menu.getSlot(Slots.WHEEL_INPUT).getItem();
        ItemStack tool = menu.getSlot(Slots.WHEEL_TOOL).getItem();
        return switch (menu.mode()) {
            case SpinningWheelBlockEntity.MODE_UNRAVEL -> Planners.unravel(minecraft.level, input, tool, outputs);
            case SpinningWheelBlockEntity.MODE_SORT -> Planners.sort(minecraft.level, input, tool, outputs);
            default -> Planners.spin(minecraft.level, input, tool, outputs);
        };
    }

    @Override
    protected int materialRgb() {
        ItemStack input = menu.getSlot(Slots.WHEEL_INPUT).getItem();
        if (session != null && menu.wheel().view() != null && menu.wheel().view().color() != null) return Panels.dyeRgb(menu.wheel().view().color());
        return input.getItem() instanceof MaterialItem material ? Panels.dyeRgb(material.color()) : 0xF0F0F0;
    }

    @Override
    protected net.minecraft.world.item.ItemStack slotGhost(int index) {
        var slot = menu.stationSlot(index);
        if (slot != null && slot.output()) return net.minecraft.world.item.ItemStack.EMPTY;
        if (index == Slots.WHEEL_TOOL) return new net.minecraft.world.item.ItemStack(com.otectus.immersivewool.registry.ModItems.HAND_CARDERS.get());
        if (menu.mode() != SpinningWheelBlockEntity.MODE_SPIN) return new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WHITE_WOOL);
        return new net.minecraft.world.item.ItemStack(com.otectus.immersivewool.registry.ModItems.material(com.otectus.immersivewool.material.Stage.CLEAN, net.minecraft.world.item.DyeColor.WHITE));
    }

    @Override
    protected Component slotHint(int index) {
        if (index == Slots.WHEEL_TOOL) return Component.translatable("tooltip.immersive_wool.slot_tool").append("\n").append(new net.minecraft.world.item.ItemStack(com.otectus.immersivewool.registry.ModItems.HAND_CARDERS.get()).getHoverName());
        return super.slotHint(index);
    }

    @Override
    protected void renderStationBackground(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, Component.translatable("label.immersive_wool.output"), leftPos + 70, topPos + 29, Panels.dim(), false);
        GuiArt.icon(g, "arrow", leftPos + 56, topPos + 42);
        g.drawString(font, Component.translatable(menu.mode() == SpinningWheelBlockEntity.MODE_SPIN ? "label.immersive_wool.fleece" : "label.immersive_wool.material"), leftPos + 10, topPos + 29, Panels.dim(), false);
        g.drawString(font, Component.translatable("label.immersive_wool.carders"), leftPos + 6, topPos + 61, Panels.dim(), false);
    }

    @Override
    protected void tickSessionView() {
        if (session != null) view.tick(session);
    }

    @Override
    protected void renderSession(GuiGraphics g, int x, int y, int mouseX, int mouseY, float partialTick) {
        if (session != null) view.render(g, font, session, x, y, materialRgb(), partialTick);
        Component legend = Component.translatable("session.immersive_wool.legend", com.otectus.immersivewool.client.KeyBindings.HELP.getTranslatedKeyMessage());
        Panels.bounded(g, font, legend, leftPos + 8, topPos + 158, 52, 6, Panels.dim());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (session != null && !session.ended() && menu.sessionView() && ClientConfig.MOUSE_CONTROLS.get() && button == 0
                && view.contains(mx, my, leftPos + 6, topPos + TOP_Y)) {
            session.input.togglePointerMain(true);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (session != null && button == 0) session.input.togglePointerMain(false);
        return super.mouseReleased(mx, my, button);
    }
}
