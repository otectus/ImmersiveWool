package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.menu.DryingRackMenu;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.Planners;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Four lanes, each with its own progress, plain-language state and a Package button for partial work. */
public class DryingRackScreen extends StationScreen<DryingRackMenu> {
    private static final int BAR_X = 42;
    private static final int BAR_W = 166;

    public DryingRackScreen(DryingRackMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected boolean separateInformationPanel() {
        return false;
    }

    @Override
    protected int infoX() {
        return 214;
    }

    @Override
    protected String helpPage() {
        return "drying";
    }

    @Override
    protected void addStationButtons() {
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            int l = lane;
            addSpec(Component.translatable("button.immersive_wool.package_lane"), 216, DryingRackMenu.LANE_Y + lane * DryingRackMenu.LANE_STEP,
                    76, () -> send(StationAction.values()[StationAction.PACKAGE_LANE_0.ordinal() + l]),
                    () -> menu.laneState(l) == DryingRackBlockEntity.LANE_DRYING || menu.laneState(l) == DryingRackBlockEntity.LANE_HELD, null);
        }
        signalButton(232, BUTTON_Y, 62);
    }

    @Override
    protected JobPlan plan() {
        return new JobPlan(com.otectus.immersivewool.job.Operation.DRYING);
    }

    @Override
    protected void renderStationBackground(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, Component.translatable("label.immersive_wool.rack_hint"), leftPos + 8, topPos + BUTTON_Y + 5, Panels.dim(), false);
        int rate = menu.value(5);
        int reason = menu.value(6);
        String key = switch (reason) {
            case DryingRackBlockEntity.REASON_RAIN -> "rack.rain";
            case DryingRackBlockEntity.REASON_SUNLIT -> "rack.sunlit";
            case DryingRackBlockEntity.REASON_COLD -> "rack.cold";
            case DryingRackBlockEntity.REASON_SUNLIT_COLD -> "rack.sunlit_cold";
            default -> "rack.sheltered";
        };
        Component env = Component.translatable("notice.immersive_wool." + key, String.format("%.2f", rate / 1000.0));
        Panels.wrapped(g, font, env, leftPos + 8, topPos + 28, W - 16, reason == DryingRackBlockEntity.REASON_RAIN ? Panels.warn() : Panels.text());
        for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
            int y = topPos + DryingRackMenu.LANE_Y + lane * DryingRackMenu.LANE_STEP;
            int x = leftPos + BAR_X;
            int state = menu.laneState(lane);
            int progress = menu.value(7 + lane);
            ItemStack contents = menu.getSlot(lane).getItem();
            var view = menu.rack().view(lane);
            if (contents.isEmpty() && view != null && view.color() != null && state != DryingRackBlockEntity.LANE_HELD) {
                // The lane's fleece belongs to its job: show it in the slot, untouchable.
                ItemStack ghost = new ItemStack(com.otectus.immersivewool.registry.ModItems.material(com.otectus.immersivewool.material.Stage.WET, view.color()), Math.max(1, view.units()));
                g.renderItem(ghost, leftPos + DryingRackMenu.LANE_X, y);
                g.renderItemDecorations(font, ghost, leftPos + DryingRackMenu.LANE_X, y);
                g.fill(leftPos + DryingRackMenu.LANE_X, y, leftPos + DryingRackMenu.LANE_X + 16, y + 16, 0x60404040);
            }
            Component text = switch (state) {
                case DryingRackBlockEntity.LANE_EMPTY -> Component.translatable("lane.immersive_wool.empty");
                case DryingRackBlockEntity.LANE_LOADING -> Component.translatable("lane.immersive_wool.loading", contents.getCount(),
                        Planners.seconds(menu.value(11 + lane)));
                case DryingRackBlockEntity.LANE_DRYING -> Component.translatable(rate == 0 ? "lane.immersive_wool.paused" : "lane.immersive_wool.drying",
                        progress / 10);
                case DryingRackBlockEntity.LANE_DONE -> Component.translatable("lane.immersive_wool.done", contents.getCount());
                case DryingRackBlockEntity.LANE_HELD -> Component.translatable("lane.immersive_wool.held");
                case DryingRackBlockEntity.LANE_READY -> Component.translatable("lane.immersive_wool.ready");
                default -> Component.empty();
            };
            float fraction = state == DryingRackBlockEntity.LANE_DONE ? 1F : state == DryingRackBlockEntity.LANE_DRYING ? progress / 1000F : 0F;
            Panels.bar(g, x, y + 1, BAR_W, 7, visualValue("lane" + lane, fraction, .025F), rate == 0 && state == DryingRackBlockEntity.LANE_DRYING ? 0x7080A0 : 0xD8C890);
            Panels.bounded(g, font, text, x, y + 9, BAR_W, 1, state == DryingRackBlockEntity.LANE_HELD ? Panels.warn() : Panels.text());
            g.drawString(font, Integer.toString(lane + 1), leftPos + 7, y + 4, Panels.dim(), false);
            if (font.width(text) > BAR_W && inBounds(mouseX, mouseY, x, y, BAR_W, 19)) setTooltipForNextRenderPass(text);
        }
    }

    @Override
    protected void renderPlan(GuiGraphics g, JobPlan plan, int x, int y, int w) {
    }

    @Override
    protected int renderJobState(GuiGraphics g, int x, int y, int w) {
        return y;
    }

    @Override
    protected boolean hasJob() {
        return false;
    }
}
