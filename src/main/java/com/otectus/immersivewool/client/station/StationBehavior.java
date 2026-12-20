package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Per-station interactive controller inside StationFocus. */
public interface StationBehavior {
    default String shotKey(StationBlockEntity station) {
        return station.defaultShotHint();
    }

    default void onEnter(StationBlockEntity station) {}

    default void onExit(@Nullable StationBlockEntity station) {}

    void tick(StationBlockEntity station, PointerRay.Ray pointerRay, FocusCursor cursor);

    void onPointerMove(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mouseX, double mouseY);

    boolean onMouseDown(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mouseX, double mouseY, int button);

    boolean onMouseDrag(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mouseX, double mouseY, int button, double dragX, double dragY);

    boolean onMouseUp(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mouseX, double mouseY, int button);

    default boolean onMouseScroll(StationBlockEntity station, PointerRay.Ray ray, double delta) {
        return false;
    }

    boolean onKeyPress(StationBlockEntity station, int keyCode, int scanCode);

    default boolean onKeyRelease(StationBlockEntity station, int keyCode, int scanCode) {
        return false;
    }

    default void renderOverlay(StationBlockEntity station, GuiGraphics gfx, int screenW, int screenH, float partialTick) {}

    @Nullable
    default Component activeHint(StationBlockEntity station) {
        return null;
    }

    default WorkArmPose.PoseSpec currentHandPose(StationBlockEntity station) {
        return WorkArmPose.PoseSpec.IDLE;
    }
}
