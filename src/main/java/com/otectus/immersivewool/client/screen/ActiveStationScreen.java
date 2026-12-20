package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.menu.StationMenu;
import com.otectus.immersivewool.station.Planners;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Shared buttons and job states of the two skill stations (Start, Resume, Cancel before work, Package, Take). */
public abstract class ActiveStationScreen<M extends StationMenu> extends StationScreen<M> {
    protected ActiveStationScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    protected boolean workStarted() {
        return menu.value(5) != 0;
    }

    protected boolean sessionRunningElsewhere() {
        return (menu.value(4) & StationBlockEntity.FLAG_SESSION) != 0 && session == null;
    }

    protected void addCommonButtons(int startX) {
        actionButton(() -> Component.translatable("button.immersive_wool.start"), 6, 88, StationAction.START, () -> !hasJob());
        actionButton(() -> Component.translatable("button.immersive_wool.resume"), 6, 88, StationAction.RESUME,
                () -> (jobIs(JobState.SEALED) || jobIs(JobState.COUNT_IN)) && !sessionRunningElsewhere());
        actionButton(() -> Component.translatable("button.immersive_wool.cancel"), 98, 64, StationAction.CANCEL,
                () -> (jobIs(JobState.SEALED) || jobIs(JobState.COUNT_IN)) && !workStarted() && !sessionRunningElsewhere());
        actionButton(() -> Component.translatable("button.immersive_wool.package"), 166, 62, StationAction.PACKAGE,
                () -> (jobIs(JobState.SEALED) || jobIs(JobState.HELD) || (jobIs(JobState.RUNNING) && !activeOperation())) && !sessionRunningElsewhere());
        actionButton(() -> Component.translatable("button.immersive_wool.take"), 6, 88, StationAction.TAKE_OUTPUT, () -> jobIs(JobState.READY));
        actionButton(() -> Component.translatable("button.immersive_wool.recover"), 98, 64, StationAction.RECOVER_HELD, () -> jobIs(JobState.HELD));
        signalButton(232, BUTTON_Y, 62);
    }

    protected boolean activeOperation() {
        int op = menu.value(1) - 1;
        return op >= 0 && op < Operation.values().length && Operation.values()[op].active();
    }

    @Override
    protected int renderJobState(GuiGraphics g, int x, int y, int w) {
        if (!hasJob()) return y;
        int op = menu.value(1) - 1;
        Component name = op >= 0 && op < Operation.values().length ? Component.translatable(Operation.values()[op].translationKey()) : Component.empty();
        if (jobIs(JobState.SEALED) || jobIs(JobState.COUNT_IN) && !sessionRunningElsewhere()) {
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.sealed", name), x, y, w, Panels.accent());
            y = Panels.wrapped(g, font, Component.translatable(workStarted() ? "state.immersive_wool.sealed_started" : "state.immersive_wool.sealed_unstarted"),
                    x, y, w, Panels.text());
        } else if (jobIs(JobState.RUNNING) && !activeOperation()) {
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.running", name, menu.value(2) / 10), x, y, w, Panels.accent());
            Panels.bar(g, x, y, w, 7, visualValue("progress", menu.value(2) / 1000F, .04F), 0xC0A060);
            y += 10;
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.remaining", Planners.seconds(menu.value(6))), x, y, w, Panels.text());
        } else if (jobIs(JobState.READY)) {
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.ready", menu.value(7)), x, y, w, Panels.good());
        } else if (jobIs(JobState.HELD)) {
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.held"), x, y, w, Panels.warn());
        }
        if ((menu.value(4) & StationBlockEntity.FLAG_SHARED) != 0) {
            y = Panels.wrapped(g, font, Component.translatable("state.immersive_wool.shared"), x, y, w, Panels.dim());
        }
        return y + 2;
    }
}
