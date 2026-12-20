package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.menu.WashTubMenu;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.Planners;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class WashTubScreen extends StationScreen<WashTubMenu> {
    private static final int GAUGE_X = 42;
    private static final int GAUGE_Y = 40;

    public WashTubScreen(WashTubMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected int infoX() {
        return 110;
    }

    @Override
    protected String helpPage() {
        return "washing";
    }

    @Override
    protected boolean canStageWhileBusy() {
        return false;
    }

    private boolean wash() {
        return menu.mode() == WashTubBlockEntity.MODE_WASH;
    }

    @Override
    protected void addStationButtons() {
        actionButton(() -> Component.translatable(wash() ? "button.immersive_wool.start_wash" : "button.immersive_wool.start_dye"),
                6, 88, StationAction.START, () -> !hasJob());
        actionButton(() -> Component.translatable(wash() ? "button.immersive_wool.mode_wash" : "button.immersive_wool.mode_dye"),
                98, 64, StationAction.TOGGLE_MODE, () -> !hasJob());
        actionButton(() -> Component.translatable("button.immersive_wool.package"), 6, 88, StationAction.PACKAGE,
                () -> jobIs(JobState.RUNNING) || jobIs(JobState.HELD));
        actionButton(() -> Component.translatable("button.immersive_wool.take"), 98, 64, StationAction.TAKE_OUTPUT, () -> jobIs(JobState.READY));
        actionButton(() -> Component.translatable((menu.value(4) & StationBlockEntity.FLAG_AUTO) != 0
                ? "button.immersive_wool.auto_on" : "button.immersive_wool.auto_off"), 166, 62, StationAction.TOGGLE_AUTO, () -> true);
        signalButton(232, BUTTON_Y, 62);
        actionButton(() -> Component.translatable("button.immersive_wool.recover"), 98, 64, StationAction.RECOVER_HELD, () -> jobIs(JobState.HELD));
    }

    @Override
    protected JobPlan plan() {
        List<net.minecraft.world.item.ItemStack> outputs = List.of(menu.getSlot(Slots.TUB_OUT_A).getItem(), menu.getSlot(Slots.TUB_OUT_B).getItem());
        net.minecraft.world.item.ItemStack input = menu.getSlot(Slots.TUB_INPUT).getItem();
        return wash() ? Planners.wash(minecraft.level, input, menu.water(), outputs)
                : Planners.dye(minecraft.level, input, menu.getSlot(Slots.TUB_DYE).getItem(), menu.water(), outputs);
    }

    @Override
    protected net.minecraft.world.item.ItemStack slotGhost(int index) {
        var slot = menu.stationSlot(index);
        if (slot != null && slot.output()) return net.minecraft.world.item.ItemStack.EMPTY;
        if (index == Slots.TUB_DYE) return new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BLUE_DYE);
        return new net.minecraft.world.item.ItemStack(com.otectus.immersivewool.registry.ModItems.material(com.otectus.immersivewool.material.Stage.RAW, net.minecraft.world.item.DyeColor.WHITE));
    }

    @Override
    protected Component slotHint(int index) {
        if (index == Slots.TUB_DYE) return Component.translatable("tooltip.immersive_wool.slot_dye");
        return super.slotHint(index);
    }

    @Override
    protected void renderStationBackground(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, Component.translatable("label.immersive_wool.output"), leftPos + 70, topPos + 29, Panels.dim(), false);
        GuiArt.icon(g, "arrow", leftPos + 59, topPos + 42);
        int x = leftPos + GAUGE_X;
        int y = topPos + GAUGE_Y;
        float fraction = visualValue("water", menu.water() / (float) Slots.TUB_CAPACITY_MB, .10F);
        GuiArt.vessel(g, x, y, fraction, jobIs(JobState.RUNNING) ? minecraft.level.getGameTime() + minecraft.getFrameTime() : 0);
        Component mb = Component.literal(menu.water() + "");
        g.drawString(font, mb, x + 7 - font.width(mb) / 2, y + 48, Panels.text(), false);
        g.drawString(font, "mB", x + 7 - font.width("mB") / 2, y + 57, Panels.dim(), false);
        g.drawString(font, Component.translatable(wash() ? "label.immersive_wool.fleece" : "label.immersive_wool.material"), leftPos + 10, topPos + 29, Panels.dim(), false);
        g.drawString(font, Component.translatable("label.immersive_wool.dye"), leftPos + 7, topPos + 61, Panels.dim(), false);
        if (inBounds(mouseX, mouseY, x, y, 12, 46)) {
            setTooltipForNextRenderPass(Component.translatable("tooltip.immersive_wool.water", menu.water(), Slots.TUB_CAPACITY_MB));
        }
    }

    @Override
    protected int renderJobState(GuiGraphics g, int x, int y, int w) {
        if (!hasJob()) return y;
        int op = menu.value(1) - 1;
        Component name = op >= 0 && op < Operation.values().length ? Component.translatable(Operation.values()[op].translationKey()) : Component.empty();
        if (jobIs(JobState.RUNNING)) {
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.running", name, menu.value(2) / 10), x, y, w, Panels.accent());
            Panels.bar(g, x, y, w, 7, visualValue("progress", menu.value(2) / 1000F, .04F), 0x6FA0E0);
            y += 10;
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.remaining", Planners.seconds(menu.value(6))), x, y, w, Panels.text());
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.package_hint"), x, y, w, Panels.dim());
        } else if (jobIs(JobState.READY)) {
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.ready", menu.value(7)), x, y, w, Panels.good());
        } else if (jobIs(JobState.HELD)) {
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.held"), x, y, w, Panels.warn());
        }
        return y + 2;
    }
}
